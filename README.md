# InterviewAI — 智能面试训练平台

> 基于 Spring Boot + DeepSeek API 的全功能 AI 面试模拟平台。支持 Pipeline / Agent 双模式面试、混合知识库检索、简历 AI 分析、SSE 流式评分，帮助求职者进行系统化面试训练。

[![GitHub](https://img.shields.io/badge/github-LiCharon%2Finterview--ai-blue)](https://github.com/LiCharon/interview-ai)

## 核心功能

```
┌─────────────────────────────────────────────────────────────┐
│  ① AI 双模式面试                                            │
│     Pipeline 固定流程 → 逐题作答/评分/报告                   │
│     Agent Function Calling → AI 自主出题/追问/收尾           │
├─────────────────────────────────────────────────────────────┤
│  ② 混合知识库检索（RAG）                                    │
│     BM25 关键词 + bge-m3 向量 + bge-reranker-v2 精排三级召回 │
│     AI 语义分块 + 流式问答                                   │
├─────────────────────────────────────────────────────────────┤
│  ③ 简历 AI 分析                                             │
│     PDFBox 解析 + Tesseract OCR → 综合评分 / 岗位匹配 / 建议 │
├─────────────────────────────────────────────────────────────┤
│  ④ SSE 流式评分 + 报告                                      │
│     评分/追问/报告三路流式推送，Markdown 实时渲染             │
├─────────────────────────────────────────────────────────────┤
│  ⑤ 面试数据看板                                             │
│     ECharts 趋势图 + 薄弱点分布 + Top5 排名                   │
├─────────────────────────────────────────────────────────────┤
│  ⑥ 面经社区 + 用户系统                                      │
│     AI 搜索面经库 + JWT 认证 + 限流 + 操作日志               │
└─────────────────────────────────────────────────────────────┘
```

## 技术栈

| 层 | 技术 |
|------|------|
| 后端 | Spring Boot 2.7 + MyBatis-Plus 3.5 + Maven |
| 数据库 | MySQL 8.0 + Redis 7 |
| 认证/限流 | JWT 无状态认证 + 自定义 @RateLimit 注解 + AOP |
| AI 平台 | DeepSeek API（Chat / SSE 流式 / Function Calling） |
| Embedding | BAAI/bge-m3（1024 维，硅基流动） |
| Reranker | BAAI/bge-reranker-v2-m3（cross-encoder 精排） |
| OCR/PDF | Tesseract OCR（chi_sim+eng）+ Apache PDFBox |
| 接口文档 | Knife4j 4.1（Swagger 增强） |
| 前端 | Vue 3 + Element Plus + ECharts 6 + Axios + Vite |

## 项目结构

```
interview-ai/
├── sql/                              # Flyway 迁移脚本（V1~V7）
│   ├── schema.sql                    # 初始建表
│   ├── V2__knowledge.sql             # 知识库
│   ├── V3__search_eval.sql           # 搜索评测
│   ├── V5__follow_up.sql             # 追问机制
│   ├── V6__knowledge_chunk.sql       # 语义分块
│   └── V7__agent_mode.sql            # Agent 模式
├── src/main/java/com/interviewai/
│   ├── controller/
│   │   ├── UserController            # 用户（注册/登录）
│   │   ├── InterviewController       # Pipeline 面试 + 简历分析 + SSE
│   │   ├── AgentInterviewController  # Agent 面试（Function Calling）
│   │   ├── KnowledgeController       # 知识库 CRUD + 混合检索
│   │   ├── ExperienceController      # 面经库
│   │   ├── DashboardController       # 仪表盘统计
│   │   └── FileController            # 文件上传
│   ├── service/
│   │   ├── AiService                 # AI 出题/评分/报告
│   │   ├── AgentInterviewService     # Agent 对话引擎
│   │   ├── HybridSearchService       # BM25 + 向量 + Reranker 混合检索
│   │   └── EmbeddingService          # embedding 生成与相似度计算
│   ├── utils/
│   │   ├── DeepSeekClient            # DeepSeek HTTP 封装（chat/stream/tools）
│   │   ├── EmbeddingClient           # 硅基流动 Embedding API
│   │   ├── RerankerClient            # 硅基流动 Reranker API
│   │   ├── Bm25Index                 # 内存 BM25 索引（2-gram）
│   │   ├── PromptTemplate            # 所有 Prompt 模板 + Agent tools 定义
│   │   └── TesseractClient           # Tesseract OCR 调用
│   ├── interceptor/                  # JwtInterceptor + RateLimitInterceptor
│   ├── annotation/                   # @RateLimit 注解
│   ├── aop/                          # OperationLogAspect
│   └── common/                       # Result / ResultCode(36) / GlobalExceptionHandler
├── frontend/
│   ├── src/api/                      # 6 个 API 模块
│   ├── src/views/                    # 14 个页面
│   │   ├── InterviewCreate.vue       # 创建面试（模式选择 + 简历分析）
│   │   ├── InterviewRoom.vue         # Pipeline 答题（SSE 流式评分）
│   │   ├── InterviewAgentRoom.vue    # Agent 聊天面试（FC 驱动）
│   │   ├── InterviewReport.vue       # 面试报告
│   │   ├── InterviewHistory.vue      # 历史记录
│   │   ├── Home.vue                  # 仪表盘首页（ECharts）
│   │   ├── KnowledgeList.vue         # 知识库列表 + 搜索
│   │   ├── KnowledgeCreate.vue       # 创建/编辑笔记
│   │   ├── KnowledgeDetail.vue       # 笔记详情
│   │   ├── ExperienceList.vue        # 面经库
│   │   ├── Login.vue / Register.vue  # 登录/注册
│   │   └── Profile.vue               # 个人中心
│   ├── src/router/                   # 14 条路由 + 鉴权守卫
│   └── src/components/               # NavBar 等公共组件
└── CLAUDE.md                         # AI 协作规则
```

## 本地运行

### 环境要求

- JDK 11+ / Maven 3.6+
- MySQL 8.0 / Redis 7
- Node.js 16+（前端）
- Tesseract OCR（可选，用于扫描件简历解析）
- DeepSeek API Key

### 1. 数据库初始化

```bash
# 执行迁移脚本（按版本号递增顺序）
mysql -u root -p < sql/schema.sql
mysql -u root -p < sql/V2__knowledge.sql
mysql -u root -p < sql/V3__search_eval.sql
mysql -u root -p < sql/V5__follow_up.sql
mysql -u root -p < sql/V6__knowledge_chunk.sql
mysql -u root -p < sql/V7__agent_mode.sql
```

### 2. 配置文件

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
```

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

## 核心 API

| 接口 | 说明 |
|------|------|
| `POST /api/user/register` | 注册 |
| `POST /api/user/login` | 登录，返回 JWT |
| `POST /api/interview/start` | 创建 Pipeline 面试，AI 预出题 |
| `POST /api/interview/{id}/answer` | 提交答案，AI 评分 |
| `POST /api/interview/{id}/answer-stream` | SSE 流式评分 |
| `POST /api/interview/{id}/finish-stream` | SSE 流式报告生成 |
| `POST /api/interview/agent/start` | 创建 Agent 面试（FC） |
| `POST /api/interview/agent/{id}/chat` | Agent 对话，AI 自主决策 |
| `POST /api/interview/resume/analyze` | AI 简历分析 |
| `GET /api/knowledge/hybrid-search` | BM25 + 向量 + Reranker 混合检索 |
| `GET /api/knowledge/search/compare` | 三路检索对比 |
| `GET /api/knowledge/eval/recall` | 检索质量评估（Recall@K + MRR） |
| `GET /api/dashboard` | 面试数据看板 |
| `POST /api/file/resume/upload` | 简历上传（PDFBox + OCR） |
| `GET /api/experiences` | 面经库（分页 + AI 搜索） |

## 设计亮点

### Agent 模式 — 原生 Function Calling
定义 3 个 JSON Schema tools（ask_question / evaluate_answer / finish_interview），实现 AI 自主决策循环：动态出题 → 评分 → 可选追问 → 继续或结束，最多 10 轮安全阀。tool_call_id 精确匹配 DeepSeek API 报文格式，conversation_history JSON 持久化支持面试恢复。Agent 模块独立新建 Controller + Service，Pipeline 零改动。

### 混合检索 — BM25 + 向量 + Reranker 三级流水线
自研 BM25 内存索引（ConcurrentHashMap + 2-gram 中文分词，毫秒级响应，免 ES 依赖），与 bge-m3 向量语义召回双路各取 Top 20，合并去重后送入 bge-reranker-v2 cross-encoder 精排。采用 sigmoid(k=3) 归一化替代 min-max，避免分数集中时的断崖割裂。AI 语义分块替代固定字数切割，长文检索精度优于整篇 Embedding。内置 Recall@K + MRR 离线评估框架。

### SSE 流式评分
评分、追问评分、报告生成三个接口改造为 SseEmitter 流式推送，前端 EventSource 逐字渲染 Markdown，将 15-30 秒等待转化为实时反馈。保留非流式 Fallback，客户端不兼容时自动降级 JSON 响应。

### 工程化实践
- 36 个业务错误码覆盖 7 个领域，GlobalExceptionHandler 统一捕获 6 类异常
- @RateLimit 注解 + Redis 滑动窗口，fail-open 策略保证 Redis 故障时可用
- Flyway 幂等迁移，存储过程查 INFORMATION_SCHEMA 避免重复 DDL 报错
- 文件安全：类型白名单 + 大小校验 + Tesseract 子进程隔离
- 101 个测试用例，build 零告警
