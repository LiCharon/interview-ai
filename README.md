# InterviewAI 面试训练平台

InterviewAI 帮助学生围绕目标岗位练习面试。填写岗位、简历和 JD 后，可以进入模拟面试，回答问题并接受追问，再从报告中回顾表现和薄弱点。

| 我想做什么 | 从哪里开始 |
|---|---|
| 准备一场面试 | 登录后打开「创建面试」，填写岗位、简历和 JD，也可按页面提示生成 JD |
| 参加模拟面试 | 从创建页进入面试。系统支持预生成题目和 Agent 对话两种模式 |
| 查看反馈 | 从练习记录打开报告，查看原答、逐题评分与资料依据。选择薄弱点后可查找笔记或发起同岗位练习 |
| 查阅学习资料 | 进入面经库搜索面经，或在个人知识库整理笔记 |

创建页可以选择 Java 后端、Web 前端或 AI 应用开发。固定流程的场景题按岗位使用不同评分维度。训练工作台按岗位、练习模式和难度展示已完成且有评分的练习记录。

前端使用 Vue 3 和 Element Plus，后端使用 Java 11、Spring Boot 和 MyBatis-Plus。MySQL 保存用户、面试和笔记，Redis 用于缓存。模型服务负责出题、追问和评价。

| 目录 | 内容 |
|---|---|
| `frontend/` | 前端页面与接口调用 |
| `src/main/` | 后端业务与应用配置 |
| `src/test/` | 后端测试 |
| `sql/` | 建表、增量和索引脚本 |

## 本地运行

### 环境要求

- JDK 11+ / Maven 3.6+
- MySQL 8.0 / Redis 7
- Node.js 16+（前端）
- Tesseract OCR（可选，用于扫描件简历解析）
- DeepSeek API Key + 硅基流动 API Key（Embedding / Reranker）

### 1. 数据库初始化

```bash
mysql -u root -p < sql/schema.sql
mysql -u root -p < sql/V2__knowledge_entry.sql
mysql -u root -p < sql/V3__search_eval.sql
mysql -u root -p < sql/V14__fix_search_eval.sql
mysql -u root -p < sql/V4__api_usage_log.sql
mysql -u root -p < sql/V5__follow_up_support.sql
mysql -u root -p < sql/V6__knowledge_chunk.sql
mysql -u root -p < sql/V7__agent_mode.sql
mysql -u root -p < sql/V8__ragas_eval_data.sql
mysql -u root -p < sql/V9__parent_child_chunk.sql
mysql -u root -p < sql/V10__index_optimization.sql
mysql -u root -p < sql/V11__api_usage_log_duration.sql
mysql -u root -p < sql/V12__agent_state_machine.sql
mysql -u root -p < sql/V13__follow_up_chain.sql
mysql -u root -p < sql/V15__user_role.sql
mysql -u root -p < sql/V16__question_bank.sql
mysql -u root -p < sql/V17__public_content_status.sql
mysql -u root -p --default-character-set=utf8mb4 < sql/V18__question_bank_content.sql
mysql -u root -p < sql/V19__rename_total_score.sql
mysql -u root -p --default-character-set=utf8mb4 < sql/V20__question_bank_expand.sql
mysql -u root -p --default-character-set=utf8mb4 < sql/V21__question_bank_expand_llm.sql
```

> V14 必须在 V3 之后、V8 之前：它给 `search_eval` 补齐实体所需的 `user_id/query/relevant_ids`，否则 V8 的评测数据导入会中断。
> V15 增加用户角色，V16 建岗位字典与公共题库（含三岗各 3 道场景题种子）。
> V18 扩充题库内容至 36 题（每岗 12 道以上、覆盖四类，来源公开面经高频题），按题目内容判重，可重复执行。
> V19 将 `interview_record.total_score` 改名为 `avg_score`（该列实际存各题平均分）。
> V20 扩充题库至 90 题（每岗 30 道以上，题面按面试官提问方式改写），按题目判重，可重复执行。
> V21 由脚本调 DeepSeek 按高频考点生成 72 题、另补 30 道行为题，题面为面试官口吻，总量到 192 题；同样按题目判重。

> V12/V13 含中文 COMMENT，Windows mysql 客户端执行需加 `--default-character-set=utf8mb4`（否则报 ERROR 1366）；两者均为幂等存储过程，可重复执行。

### 2. 配置文件

`application-dev.yml` 含本机密钥，不入库。先复制模板，再填写自己的值：

```bash
cp src/main/resources/application-dev.example.yml src/main/resources/application-dev.yml
```

编辑 `src/main/resources/application-dev.yml`：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/interview_ai?useUnicode=true&characterEncoding=utf-8
    username: root
    password: your_password
  redis:
    host: localhost
    port: 6379

interview:
  deepseek:
    api-key: your_deepseek_api_key
    base-url: https://api.deepseek.com
  embedding:
    api-key: your_siliconflow_api_key
    base-url: https://api.siliconflow.cn

# 资料维护者注册码；留空则关闭维护者注册（学生注册不受影响）
app:
  maintainer:
    code: your_maintainer_code
```

### 可选配置：豆包语音识别

在火山引擎豆包语音控制台开通流式语音识别 2.0 小时版资源 `volc.seedasr.sauc.duration`。在启动后端的进程环境中设置 `VOLCENGINE_ASR_API_KEY`，或在本机私有配置 `src/main/resources/application-dev.yml` 中设置 `voice.volcengine.api-key`。配置后重启后端。密钥仅供后端使用。

- 页面需通过 HTTPS 或 `localhost` 访问，麦克风权限由浏览器管理。
- 固定流程的主问题、追问和 Agent 对话均可单段录音，最长 90 秒。录音过程中按片段发送给豆包，页面显示实时识别文字。停止录音后，最终结果追加到回答框，可继续编辑并手动提交。
- 当前的语音观察包括录音时长和按转写文本估算的语速。时长包含停顿，语速只用于练习参考。应用不存录音或该语音统计。问题朗读由浏览器可用的本地语音提供。
- 未配置、拒绝权限、识别失败或超时，都可以继续打字。页面通过 `GET /api/voice/status` 查询配置，通过经登录验证的 `/api/voice/stream` WebSocket 发送 16 kHz 单声道 PCM。反向代理需要转发该路径的 WebSocket 升级请求。

[豆包流式语音识别官方文档](https://docs.volcengine.com/docs/doubao-voice/bidirectional-streaming-automatic-speech-recognition-websocket?lang=zh)

### 3. 启动

```bash
# 后端
mvn spring-boot:run
# 接口文档：http://localhost:8080/doc.html

# 前端
cd frontend
npm install
npm run dev
# 访问：http://localhost:3000
```

## 开发与验证

- 后端测试在仓库根目录执行 `mvn test`。
- 前端构建在 `frontend/` 执行 `npm run build`。
- 服务启动后，可从 `http://localhost:8080/doc.html` 查看接口文档。
- 功能入口、启动配置、数据库初始化或验证方式发生变化时，在同一次更新中同步 README。
