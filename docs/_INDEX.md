# _INDEX — 文档地图与职责矩阵（InterviewAI）

> 本文件是全仓文档的**唯一地图**：哪类信息去哪找、新文档往哪放。仅当新增/移动文档时才改它（收尾四件套之④）。

## 一、目录结构

```
docs/
├── _INDEX.md        ← 本文件：地图 + 职责矩阵
├── specs/           ← 流程规范（AI_CODING_SPEC.md，权威）
├── devdocs/         ← 项目自述五件套（立项/功能大纲/实施/整改日志/设计决策）
├── journal/         ← 开发日志 DEV_JOURNAL.md + 状态快照 STATUS.md
├── plans/           ← 里程碑计划（含 JavaEE 课设改造计划）
└── archive/         ← 过期归档（2026-08-10 审计报告——D/E/F/G 批依据，做完前是活文档）
```

> 2026-09-01 清理：旧版 SPEC / 流程手册 / 实操手册已删除——内容被 `specs/AI_CODING_SPEC.md`（新版）+ 宪法体系覆盖；独有资产"四条血泪教训"已并入 `devdocs/整改日志.md` 总结段。git 历史仍可找回原文。
> ⚠️ **公开仓纪律**：本仓推送 GitHub（公开）。一切个人材料（面试背诵/复盘/简历/录音）**不入仓**，存放于仓外 `project/docs/`（git 仓根是 interview-ai 文件夹，仓外物理推不出去）。

宪法入口在项目根 `CLAUDE.md`（动手前先读），README 管运行/API。

## 二、引用链

CLAUDE.md（宪法）→ `_INDEX`（地图）→ `devdocs/立项文档`（为什么做）→ `devdocs/功能大纲`（做什么/批次）→ `devdocs/实施文档`（本批任务卡）→ `journal/STATUS`（现在在哪）→ `journal/DEV_JOURNAL`（怎么走过来的）

## 三、职责矩阵（全仓唯一权威）

| 信息类型 | 权威落点 | 说明 |
|---|---|---|
| 硬规则（技术栈/分层/命名/禁改文件/测试命令） | `CLAUDE.md` | 违反即告警；体系化细节只引用不复制 |
| 完整开发流程/闸门/Git 纪律 | `docs/specs/AI_CODING_SPEC.md` | 6 步循环 + 收尾四件套 + skill 取舍 |
| 项目是什么/验收标准 | `docs/devdocs/立项文档.md` | 开发迷茫时回这找"为什么做" |
| 功能清单与批次进度 | `docs/devdocs/功能大纲.md` | 功能总账 |
| 当批任务卡 | `docs/devdocs/实施文档.md` | 每批开工先读 |
| 整改/优化过程记录 | `docs/devdocs/整改日志.md` | 半复盘性质 |
| 技术设计取舍/选型论证 | `docs/devdocs/设计决策.md` | ADR 风格（背景/选项/结论），README 设计亮点只写结论、论证看这里 |
| 当前状态/已知坑/下一步 | `docs/journal/STATUS.md` | 每次收尾同步 |
| 做了什么/坑/量化 | `docs/journal/DEV_JOURNAL.md` | 追加式，不删改 |
| 运行方式/API/设计亮点 | `README.md` | 面向使用者 |
| 过期文档 | `docs/archive/` | 只归档不删除 |

## 四、单源原则

一条规则只有一个权威定义处（上表"权威落点"），其余地方只引用不复制。发现同一条规则写了两处 → 收尾时合并回权威处。
