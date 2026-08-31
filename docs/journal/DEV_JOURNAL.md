# DEV_JOURNAL — InterviewAI 开发日志

> 追加式日志：每次实体改动收尾时追加一条（做了什么 / 坑 / 量化）。当前状态快照看 `STATUS.md`。

## 2026-08-31 文档治理（规范对齐轮）

- **做了什么**：按 CampusDesk 演进出的单源规范治理本文档——① `devdocs/` 四件套迁入 `docs/devdocs/`；② 审计报告归档 `docs/archive/`；③ 外层面试材料（背诵版×7 + 复盘）收编 `docs/interview/`；④ `AI_CODING_SPEC.md` 从旧版"Vibe Coding"升级为单源化新版（含 6 步循环/收尾四件套/技术债治理/skill 取舍表），落 `docs/specs/`；⑤ 建 `docs/journal/`（DEV_JOURNAL + STATUS）与 `_INDEX.md` 职责矩阵；⑥ CLAUDE.md 引用全部对齐 + 补「收尾四件套」权威定义
- **坑**：旧 SPEC 一直 untracked 没入 git（差点丢）；`git mv` 对 untracked 文件报错需普通 mv
- **量化**：2 commit（结构迁移 + journal 补建）；文档 17 文件归位

## 2026-09-01 公开仓治理（个人材料出仓 + 旧文档清理）

- **做了什么**：① 删除三份已被新体系覆盖的旧文档（旧版 SPEC/AI_CODING_WORKFLOW/实操手册），独有"四条血泪教训"先并入整改日志；② 面试背诵材料×8 移出公开仓至仓外 `project/docs/`（与复盘/录音同放）；③ 拍板"个人材料一律不入仓"写入 _INDEX 公开仓纪律；④ 推送前重写未推送历史（软重置合并文档提交），确保背诵材料从未进入推送历史
- **坑**：`git rm` 会连工作区文件一起删，先搬文件要用普通 `mv` 再 `git rm --cached`；"删了再提交"≠"没进过历史"，公开仓推送前必须核 `git log origin/main..main --diff-filter=A`
- **量化**：文档提交合并为 1 个；待推送 = 9 个代码提交 + 1 个文档提交

