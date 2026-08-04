# CLAUDE.md — AI 面试模拟系统

## 本地运行
- 后端：`mvn spring-boot:run`（dev profile 连 dev 库）；凭据在 `src/main/resources/application-dev.yml`（gitignored，含密钥）或 IDEA 运行配置 envs（InterviewAiApplication），命令行跑需手动传环境变量
- 前端：`cd frontend && npm install && npm run dev` → http://localhost:3000
- DB 迁移：按 README「本地运行」执行 `sql/schema.sql + V2~V13`（V12/V13 幂等，Windows mysql 需 `--default-character-set=utf8mb4`）
- 离线评测：删 `AgentInterviewEvalTest` 的 @Disabled → `mvn test -Dtest=AgentInterviewEvalTest`（~1.5h，需 dev 库 + 真 API），跑完恢复注解

## 技术栈
后端：SpringBoot 2.7 + MyBatis-Plus 3.5 + MySQL 8.0 + Redis 7 + JWT + Knife4j + Hutool
AI：DeepSeek API (OpenAI 兼容)
前端：Vue3 + Element Plus + Axios + Vite

## 后端分层

**Controller** — 接参数、调 Service、返回 `Result<T>`。加 `@Validated` 校验，不写业务逻辑，不写 try-catch。

**Service** — 全部业务逻辑。抛 `BusinessException` 代替返回 null。接口 + impl 一一对应。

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
// 失败：抛 BusinessException(ResultCode.XXX, msg)
// 全局异常处理：GlobalExceptionHandler 统一包装为 Result
```

## 前端规范
- `<script setup>` + `reactive()` 绑表单 + `el-form rules` 校验
- API 模块按后端 Controller 一一对应，统一走 `api/index.js` 的 Axios 实例
- `Result<T>` 的 `code === 200` 算成功，401 清 token 跳登录
- 样式用 CSS 变量，`<style scoped>` 隔离，Element Plus 覆盖集中在 `variables.css`

## 当前状态（2026-08-04）
- Agent 面试 A~E 修复 + 评测闭环（①）完成：追问相关性均值 95.6、评分偏差 GOOD MAE 3.7/命中 98%（**中/差档评分偏宽**：MID 22%、POOR 32%）、题目-JD 匹配 91.5（基线）
- **JD 注入已落地**（b655649）：Interviewer 出题注入岗位 JD，JD_GAP 缺口题型基于 JD 与简历差异出题——效果待重跑评测验证（基线 91.5 对比）
- CI 已集成：3 个需外部环境的集成测试 @Disabled 不进 CI（c662c52），手动删注解运行
- 下一步候选：②记忆增强 / ③工具化 / ④规划层 / ⑥评分稳定性；生产化评测方案已设计未开工（一/二期，详见会话记录）
- 详细缺陷清单/评测设施/坑：见项目记忆 interview-agent-eval 与 codebase-map

## Git 提交
```
feat: 功能描述
fix: 修复描述
refactor: 重构
docs: 文档
chore: 构建/配置
```
- **每次功能完成或 bug 修复后立即提交**，不攒到一批再交
- 一个 commit 只做一件事，不混搭（修 bug 和加功能分开）

## 禁止事项
- ❌ Entity 暴露到 Controller（用 VO/DTO 转换）
- ❌ 循环中操作数据库（批量处理）
- ❌ `System.out.println`（用 Slf4j）
- ❌ 硬编码中文错误消息（用 ResultCode）
- ❌ 硬编码 API Key / 密码（放 `application-dev.yml`，已 gitignore）
- ❌ 提交 `.idea/` `target/` `node_modules/` `dist/` `*.log`
- ❌ 前端直接操作 DOM 或 localStorage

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
