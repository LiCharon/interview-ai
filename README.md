# AI 智能面试模拟系统

> 基于 SpringBoot + DeepSeek API 的智能面试模拟平台，根据你的简历和岗位 JD 生成个性化面试题，逐题评分并生成评估报告。

## 项目定位

传统模拟面试工具都是**随机抽题**，但真实面试官一定是**拿着你的简历 + 岗位 JD 针对性提问**。本项目模拟真实面试官行为：

1. 分析你的简历和 JD 的差异
2. 深挖简历中的项目经历（"你提到了秒杀项目，说说超卖怎么解决的？"）
3. 检测 JD 要求但简历未体现的技能缺口（"JD 要求 JVM 调优，你了解吗？"）
4. AI 逐题评分，从正确性、深度、表达三个维度评估
5. 生成完整面试报告 + 薄弱知识点分析

## 技术栈

| 层 | 技术 |
|------|------|
| 后端框架 | SpringBoot 2.7 + MyBatis-Plus 3.5 |
| 数据库 | MySQL 8.0 + Redis 7 |
| 认证 | JWT + 拦截器 |
| AI | DeepSeek API (OpenAI 兼容格式) |
| 接口文档 | Knife4j (Swagger 增强) |
| 工具库 | Hutool + PDFBox + Lombok |
| 前端 | Vue3 + Element Plus + Axios + Vite |

## 功能模块

```
┌──────────────────────────────────────────────┐
│ ① 用户系统                                    │
│    注册/登录（JWT）+ 个人信息管理               │
├──────────────────────────────────────────────┤
│ ② AI 模拟面试（核心）                         │
│    输入：岗位 JD + 简历 + 配置                  │
│    AI 出题 → 逐题作答 → AI 评分 → 面试报告     │
├──────────────────────────────────────────────┤
│ ③ 面经知识库（RAG）                           │
│    面经检索 + AI 总结高频题 + 面试风格分析      │
├──────────────────────────────────────────────┤
│ ④ 扩展功能                                    │
│    接口限流 + 操作日志 + PDF简历解析            │
└──────────────────────────────────────────────┘
```

## 项目结构

```
interview-ai/
├── pom.xml                          # Maven 依赖
├── CLAUDE.md                        # AI 协作规则
├── sql/schema.sql                   # 建表脚本
├── src/main/java/com/interviewai/
│   ├── config/                      # 配置（Knife4j/MyBatisPlus/Redis/Web）
│   ├── controller/                  # 控制器
│   │   ├── UserController           # 用户 API
│   │   ├── InterviewController      # 面试 API（核心）
│   │   ├── ExperienceController     # 面经 API
│   │   └── FileController           # 文件上传
│   ├── service/                     # 服务层
│   │   ├── AiService                # AI 调用封装
│   │   └── impl/
│   │       ├── InterviewServiceImpl # 面试核心逻辑
│   │       └── ExperienceServiceImpl# 面经 RAG
│   ├── interceptor/                 # JWT + 限流拦截器
│   ├── aop/                         # 操作日志切面
│   ├── annotation/                  # @RateLimit 注解
│   └── utils/                       # JWT/DeepSeek/Prompt模板/PDF
├── frontend/                        # 前端 Vue3 项目
│   ├── src/api/                     # API 封装
│   ├── src/views/                   # 7 个页面
│   ├── src/components/              # NavBar 等组件
│   └── src/styles/                  # 样式系统
└── README.md
```

## 本地运行

### 环境要求

- JDK 8+ / Maven 3.6+
- MySQL 8.0 / Redis 7
- Node.js 16+（前端）
- DeepSeek API Key（[获取地址](https://platform.deepseek.com)）

### 后端启动

```bash
# 1. 创建数据库
mysql -u root -p < sql/schema.sql

# 2. 修改配置
# 编辑 src/main/resources/application-dev.yml
#   填写 MySQL/Redis/DeepSeek 的配置

# 3. 启动
mvn spring-boot:run

# 4. 访问接口文档
# http://localhost:8080/doc.html
```

### 前端启动

```bash
cd frontend
npm install
npm run dev
# 访问 http://localhost:3000
# 会自动将 /api 请求代理到后端 8080 端口
```

## 核心 API

| 接口 | 说明 |
|------|------|
| `POST /api/user/register` | 注册 |
| `POST /api/user/login` | 登录，返回 JWT Token |
| `POST /api/interview/start` | 开始面试（提交 JD+简历+配置，AI 出题） |
| `POST /api/interview/{id}/questions/{qid}/answer` | 提交某题回答，AI 评分 |
| `POST /api/interview/{id}/finish` | 结束面试，AI 生成报告 |
| `GET /api/interview/{id}` | 查看面试详情 |
| `GET /api/experience/search?keyword=xxx` | RAG 智能搜索面经 |
| `GET /api/interview/jd-search` | AI 模拟生成岗位 JD |

## 设计亮点

- **JD + 简历驱动的个性化出题**：不是随机抽题，而是分析简历深挖 + JD 缺口检测
- **三维度评分**：正确性（0-40）+ 深度（0-30）+ 表达（0-30），给出具体改进建议
- **追问机制**：AI 发现回答中有值得深挖的点时，自动生成追问
- **RAG 面经检索**：全文搜索面经后，由 AI 总结高频题和面试风格
- **接口限流**：@RateLimit 注解 + Redis 滑动窗口，防止刷爆 API 余额
- **工程化规范**：统一响应格式 + 全局异常处理 + 参数校验 + CLAUDE.md 规则
