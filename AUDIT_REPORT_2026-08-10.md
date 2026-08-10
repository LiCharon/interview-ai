# 体检报告：interview-AI（2026-08-10）

> 只读审计结论（Explore agent 两路并行：后端健康度 / 前端+测试覆盖），行号基于审计当日代码，**随整改推进会漂移，引用以功能大纲批次为准**。
> 整改批次映射见 `devdocs/功能大纲.md` 与 `devdocs/实施文档.md`。

## 总体判断

结构清晰、AI/RAG 链路设计用心（状态机白名单、RAG 门控、熔断、降级都到位），但处于"功能优先、生产化未完成"：**2 个高危安全问题、1 处并发竞态、事务包 AI 调用占连接池**属上线前硬伤；分层违规与硬编码遍布各模块；测试严重偏科（知识库 CRUD 与混合检索核心链路零测试）。密码 BCrypt、限流 fail-open、AI 返回校验等基础扎实，健康度中偏上。

## 一、后端：🔴 严重（10 项）

| # | 问题 | 位置 | 修复批次 |
|---|---|---|---|
| 1 | JWT 密钥公开兜底值，Token 可伪造 | application.yml:67、application-dev.yml:22 | **A1** |
| 2 | Agent 状态机并发竞态：双请求同时通过白名单，状态/历史整行覆盖写 | AgentInterviewServiceImpl:723-737 + 120-135/341-377 | B |
| 3 | AI 调用包在 @Transactional 内，长持连接（30 并发 AI 请求占满 Hikari 池） | InterviewServiceImpl:68-360、AgentInterviewServiceImpl:74-135 | C |
| 4 | SSE 超时 120s < Agent 一轮最坏 3×120s，中途断流但后台继续落库 | AgentInterviewServiceImpl:342 | B |
| 5 | Agent 面试 AI 失败后状态永久卡 EVALUATING，无法恢复（__resume__ 不修复） | AgentInterviewServiceImpl:147/329-333/742-760 | B |
| 6 | Bm25Index 并发读写无锁，普通 HashMap 结构损坏风险 | Bm25Index.java:133-174 | F |
| 7 | /api/admin/usage/** 无管理员校验，任何登录用户可看全系统用量 | UsageController.java:21-97 | D |
| 8 | getHistory 返回 Entity，泄漏 JD/简历/对话记录（隐私+KB级膨胀） | InterviewServiceImpl:414-427 | D |
| 9 | /api/experience/search 免登录免限流，可无限刷 AI 花钱 | WebMvcConfig:47-76、ExperienceController:58-64 | **A2** |
| 10 | syncEmbed 调试接口生产暴露：Controller 直操作 Mapper + 异常详情外泄 | KnowledgeController:225-254 | **A3** |

## 二、后端：🟡 中等（14 项）

| # | 问题 | 批次 |
|---|---|---|
| 11 | 限流窗口 setIfAbsent+increment 非原子，过期间隙致永久锁定 | E |
| 12 | 限流信任 X-Forwarded-For，可伪造换 IP 绕过 | E |
| 13 | 限流错误码统一返回 2009"面试次数上限"，语义错乱 | E |
| 14 | Dashboard 全量加载所有面试记录进内存聚合 | D |
| 15 | Evaluator 缺 total_score 字段 → NPE → 500 | F |
| 16 | abort 与在途轮次并发，COMPLETED 状态被改回 | B |
| 17 | GlobalExceptionHandler 未分类 400 类异常，全落 500 | F |
| 18 | 用字符串 "null" 判断 JSON null，脆弱协议约定 | F |
| 19 | 上传/OCR 接口无限流，Tesseract 进程无超时可挂死 | F |
| 20 | 薄弱点匹配循环调 AI 检索，弱网下单请求数十秒 | F |
| 21 | startAgentInterview 初始化状态缺陷（崩溃窗口卡 AWAITING_DECISION） | B |
| 22 | SSE 错误透传 e.getMessage()（SQL/堆栈细节） | F |
| 23 | INTERNAL_ERROR 表达"状态异常"语义不精确 | F |
| 24 | 知识库/面经 LIKE '%kw%' 双字段 OR 无索引全表扫描 | F |
| 25 | RerankerClient 无熔断（EmbeddingClient/DeepSeekClient 都有） | F |
| 26 | 面经列表/详情返回 Entity 全文（Markdown 正文） | D |

## 三、后端：🟢 轻微（重点摘录）

- Controller 跨层直调 AiService（InterviewController:363/378）；KnowledgeController 注入 3 个依赖（:44-53）
- 硬编码中文错误消息（AgentInterviewController:55、KnowledgeController:232/235、InterviewServiceImpl:460/505/602 等）
- 硬编码 Prompt 绕过 PromptTemplate（AiService:224/458、HybridSearchServiceImpl:580/893）
- ApiUsageLog.userId 从未赋值，用量无法按用户归因（DeepSeekClient:386-396）
- 异步日志写库用 ForkJoinPool.commonPool，与 SSE 抢线程（DeepSeekClient:377-431）
- DeepSeekClient catch-all 一律转 AI_TIMEOUT，隐藏真实原因（:139-143 等）
- viewCount 并发递增丢失（KnowledgeServiceImpl:91/384、ExperienceServiceImpl:61）
- 魔法字符串状态比较 "COMPLETED"/"IN_PROGRESS"（InterviewServiceImpl 多处）
- OperationLogAspect 注释声称记参数实际没记（:31-33）
- logic-delete-field: deleted 配置了但实体无该字段，配置静默失效（application.yml:34-36）
- tesseract 路径硬编码 Windows 绝对路径（application.yml:79）
- CORS 全放开 + credentials 组合（WebMvcConfig:31-36）
- UsageController 参数无 @Min/@Max（:34/73-76）
- Bm25Index 写操作 O(n) 重算平均长度（:204-208）
- repairEmbeddings 请求线程内串行调外部 AI（KnowledgeServiceImpl:364-375）
- getRelated 循环 selectById N+1（:283-292）
- ExperienceController.create 用 Entity 作请求体，可伪造 viewCount（:53-56）
- startInterview 循环单条 insert 题目（InterviewServiceImpl:103-123）
- HybridSearchServiceImpl 候选构建 O(n²)（:179-194/349-363）
- startAgentInterview insert→AI→update 三次串行且 AI 在事务内（:92-110）

## 四、前端（13 项）

### 🔴 高
| 问题 | 位置 |
|---|---|
| 1. 全站 v-html 渲染 marked 输出无消毒，用户输入可注入脚本（面经 XSS 攻击他人 + 窃取 localStorage token） | ExperienceList:147/312、InterviewReport:34、InterviewAgentRoom:37、InterviewRoom:176、KnowledgeDetail:51、KnowledgeList:49 —— **A4** |
| 2. SSE 3 处 fetch 绕过 axios 拦截器，401 不跳登录不清 token，文案不统一 | interview.js:68-131/171-234/254-353 —— **A5** |
| 3. Agent 结束面试未用 abort 接口，发文本让 LLM 决定，AI 不结束只能强关页 | InterviewAgentRoom:270-283 —— B |
| 4. token 明文存 localStorage，无 HttpOnly cookie | Login.vue:55-57、api/index.js:13 —— 配合 XSS 风险 |

### 🟡 中
| 问题 | 位置 |
|---|---|
| 5. 10+ 处静默失败（接口挂了显示成"没有数据"） | Home:154、InterviewReport:143、InterviewHistory:77/85、ExperienceList:296/322/408、Profile:57、KnowledgeList:151 —— F |
| 6. 3 页面无 loading（弱网白屏） | InterviewHistory、InterviewReport:4、Profile —— F |
| 7. 删除成功无反馈 | InterviewHistory:80-86 —— F |
| 8. 401 硬跳转与 vue-router 混用，丢路由状态 | api/index.js:34/48 —— F |
| 9. Home resize 监听泄漏（SPA 切页回调叠加） | Home.vue:215-218 —— F |

### 🟢 低
- KnowledgeList 自写正则渲染与 marked 不一致（:174-187，A4 顺带统一）
- 无 404 兜底路由；NavBar 用户名读一次不刷新；sessionStorage 硬编码 key

## 五、测试覆盖矩阵（20 测试类）

| 覆盖度 | 类 |
|---|---|
| ✅ 高 | UserService / PdfService / EmbeddingService / JwtUtil / Bm25Index / AgentState / JwtInterceptor / RateLimitInterceptor / 追问链静态方法 |
| ⚠️ 中 | InterviewServiceTest（只测守卫不测成功评分路径）/ AiServiceTest（16 方法测 3 个）/ ExperienceServiceTest（list/getHot 未测）/ PromptTemplate（测 2 组） |
| ❌ 零 | **KnowledgeServiceImpl / HybridSearchServiceImpl（核心 RAG 管道）/ DashboardServiceImpl / 全部 8 个 Controller / GlobalExceptionHandler / OperationLogAspect / ContentCleaner / WebMvcConfig / 外部 Client 封装** —— G 批 |

> 3 个集成测试（AgentInterviewEval / RagasRetrievalComparison / HybridPipelineDiagnostic）@Disabled 需真 DB+API，不进 CI。
