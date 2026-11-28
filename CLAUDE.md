# CLAUDE.md — InterviewAI（AI 面试模拟系统）

> 通用协作规则以当前 AGENTS.md 为准。本文件仅补充 InterviewAI 的技术约定、运行入口和验证方式。本文件与 docs/ 均由本地维护。
> 文档总地图：`docs/_INDEX.md`（职责矩阵，哪类信息去哪找）。流程规范：`docs/specs/AI_CODING_SPEC.md`（完整开发流程/闸门/Git 纪律，权威）。
> 核心引用：`docs/devdocs/立项文档.md`（项目是什么/验收标准）→ `docs/devdocs/功能大纲.md`（功能清单/整改批次）→ `docs/devdocs/实施文档.md`（当批任务卡）→ `docs/journal/STATUS.md`（当前状态快照）→ `README.md`（运行/API/设计亮点）。

## 项目入口（动手前先读）

- 文档地图与职责矩阵：`docs/_INDEX.md`
- 项目范围/验收标准：`docs/devdocs/立项文档.md`
- 功能清单与整改批次：`docs/devdocs/功能大纲.md`
- 当批任务：`docs/devdocs/实施文档.md`（每批开工先读对应任务卡）
- 当前状态/已知坑：`docs/journal/STATUS.md`

## 本地运行

- 后端：`mvn spring-boot:run`（dev profile 连 dev 库）；凭据在 `src/main/resources/application-dev.yml`（gitignored，含密钥）或 IDEA 运行配置 envs（InterviewAiApplication）
- 前端：`cd frontend && npm install && npm run dev` → http://localhost:3000
- DB 迁移：按 README「本地运行」执行 `sql/schema.sql + V2~V13`（V12/V13 幂等，Windows mysql 需 `--default-character-set=utf8mb4`）
- 离线评测：按本地实施方案执行。需要真实模型 API 时先确认使用范围和成本。

## 技术栈（禁止偏离）

后端：SpringBoot 2.7 + MyBatis-Plus 3.5 + MySQL 8.0 + Redis 7 + JWT + Knife4j + Hutool
AI：DeepSeek API (OpenAI 兼容) + 硅基流动（Embedding bge-m3 / Reranker bge-reranker-v2-m3）
前端：Vue3 + Element Plus + Axios + Vite + marked + DOMPurify
其余：无。**新增依赖必须先说明理由并经用户同意**（`pom.xml` / `package.json` 是受保护文件）。

## 后端分层

**Controller** — 接参数、调 Service、返回 `Result<T>`。加 `@Validated` 校验，不写业务逻辑，不写 try-catch，不直接注入 Mapper/Client。
**Service** — 全部业务逻辑。抛 `BusinessException` 代替返回 null。接口 + impl 一一对应（唯一例外：AiService 无接口）。
**Mapper** — 继承 `BaseMapper<T>`，复杂查询用 `LambdaQueryWrapper`，不写业务逻辑。

**AI 调用链路**：`PromptTemplate` 管 prompt 字符串 → `AiService` 编排解析 JSON → `DeepSeekClient` 纯 HTTP 通信。改 prompt 只动 PromptTemplate，加 AI 能力按此链路追加。**Agent 面试例外**：走 `AgentInterviewServiceImpl` 显式状态机（AWAITING_ANSWER→EVALUATING→AWAITING_DECISION→AWAITING_ANSWER|COMPLETED，白名单校验）编排三 Agent（Orchestrator/Interviewer/Evaluator），prompt 仍全在 PromptTemplate；`AWAITING_DECISION→EVALUATING` 被白名单禁止（AgentStateTest 锁定），改状态流前必看。

**拦截器顺序**：`JwtInterceptor` 在前设 userId → `RateLimitInterceptor` 在后消费 userId，顺序不能反。

## 命名与包结构

- 类名大驼峰 `InterviewRecord`，方法/变量小驼峰 `startInterview`
- 入参 `XxxRequest`，出参 `XxxResponse`，视图 `XxxVO`
- Entity 名 = 表名（下划线自动转驼峰）
- 不用拼音，不用缩写（DTO/VO/AI 等通用缩写除外）
- 错误码分段：1xxx 用户 / 2xxx 面试 / 3xxx 面经 / 4xxx AI / 5xxx 文件

## 统一响应

```java
Result<T> { code, message, data }
// 成功：Result.success(data) 或 Result.success(msg, data)
// 失败：抛 BusinessException(ResultCode.XXX, msg)；禁止硬编码中文消息
// 全局异常处理：GlobalExceptionHandler 统一包装为 Result
```

## 前端规范

- `<script setup>` + `reactive()` 绑表单 + `el-form rules` 校验
- API 模块按后端 Controller 一一对应，统一走 `api/index.js` 的 Axios 实例
- `Result<T>` 的 `code === 200` 算成功，401 清 token 跳登录
- 样式用 CSS 变量，`<style scoped>` 隔离，Element Plus 覆盖集中在 `variables.css`
- **Markdown 渲染一律走 `utils/markdown.js` 的 `renderMarkdown()`（marked + DOMPurify 消毒），禁止裸 `v-html`**
- 页面强制覆盖 5 状态：正常/空数据/加载中/请求错误/操作成功反馈

## 当前开发入口

- 课设开发使用 course/javaee 分支，计划见本地 docs/plans/JavaEE课设改造计划.md。
- 需要核对当前能力时，以受影响入口的代码和实际运行结果为准。状态快照见 docs/journal/STATUS.md。

## 禁止修改文件（改前必须问用户）

- `CLAUDE.md` / `README.md` / `docs/devdocs/**` / `docs/_INDEX.md`
- `sql/**`（数据库迁移，改库必须新增 V 文件，禁改历史迁移）
- `src/main/resources/application*.yml`（含 gitignored 的 application-dev.yml）
- `.env.example` / `pom.xml` / `frontend/package.json` / `.github/workflows/*`

## 测试与验证命令（按改动风险选用）

- 后端：`mvn test`（全量）；快速定位：`mvn test -Dtest=KnowledgeServiceImplTest`（只跑目标类）
- 前端：`npm run build`（构建无报错即过；无前端测试基建）
- 浏览器验证：http://localhost:3000 —— 汇报时必须说明点哪个按钮能验证本次改动
- 汇报格式：做了什么 / 改了哪些文件（路径）/ 怎么验收（命令或页面操作 + 实际输出）

## 代码检查要求（改完自查，再汇报）

1. `/review` 自查：是否动了受保护文件、测试是否覆盖异常分支、有无隐藏边界 bug
2. commit 前自查 Diff 6 项：文件清单、改动原因、无关冗余改动、原有逻辑误删、硬编码、安全隐患
3. 改动 >3 文件或动核心链路（状态机/检索管道/鉴权）：先给方案等确认，再动手
4. 一次只做一件事，禁止顺手改无关文件；禁止重写整个文件，只改被要求的函数

## Git 提交

```
feat: 功能描述
fix: 修复描述
refactor: 重构
docs: 文档
chore: 构建/配置
```
- 按已授权的提交范围操作。一次提交只做一件事，推送按 AGENTS.md 的授权规则执行。
- 禁止 `git push --force` / `reset --hard`

## 禁止事项

- ❌ Entity 暴露到 Controller（用 VO/DTO 转换）
- ❌ 循环中操作数据库（批量处理）
- ❌ `System.out.println`（用 Slf4j）
- ❌ 硬编码中文错误消息（用 ResultCode）
- ❌ 硬编码 API Key / 密码 / 密钥（环境变量注入，dev 配置已 gitignore）
- ❌ 提交 `.idea/` `target/` `node_modules/` `dist/` `*.log`
- ❌ 前端直接操作 DOM、裸 `v-html`、localStorage 存敏感数据

## 收尾四件套（里程碑/实体改动必做；全仓唯一权威定义，他处只引用）

① `docs/journal/DEV_JOURNAL.md` 追加一条（做了什么/坑/量化） ② `docs/journal/STATUS.md` 同步现状 ③ 权威文档回填（功能大纲/立项文档，以代码为准） ④ `_INDEX.md` 与 STATUS 对齐（防悄悄过期）

## Token 预算控制

- **优先精准工具**：能用 `Read`/`Grep`/`Glob` 直接定位的，不用 Agent 或 Bash 绕路
- **Agent 用在小处**：仅跨多文件探索或需要结构化输出时使用，单文件读取直接用 Read
- **并行优于串行**：多个独立查询（读文件、搜索、API 测试）放在同一轮并行发出
- **单轮收束**：已知信息的确认/校验不要拆成多轮对话，一轮内完成
- **避免重复读取**：同一文件同一会话内不反复 Read，已读内容直接引用
- **Bash 克制**：`find`/`grep`/`cat` 用专用工具替代；仅构建/测试/启停服务用 Bash
- **Agent 探索深度标注**：Explore agent 默认 `medium`，除非明确要求才用 `very thorough`
- **Workflow 门槛**：单文件小改动不用 Workflow；多文件并行探索才考虑
- **上下文回收**：排查类对话，定位根因后直接动手，不复述完整推理链

## 文档同步

- 功能、页面入口、接口、配置、建库或验证方式发生变化时，同步核对 README。公开说明以代码与运行证据为准。
- README 中的运行说明对只克隆 Git 仓库的组员也应可用。内部计划、过程记录和 AI 协作指引留在本地。
- 开工前按 AGENTS.md 核对需求来源、改动范围和验收人。验收从实际入口开始，区分实测结果、静态核对与待验证内容。同一排查思路最多尝试两轮。

