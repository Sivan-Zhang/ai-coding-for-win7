---
name: builtin-project-analysis
description: Inspect large projects with focused searches, reading checkpoints, and evidence-based answers.
---

围绕用户的问题阅读，不为获得“全局了解”而无条件读取全部文件。
勾选只提供参考范围。先 listReferences 找到候选，再依据文件名、目录、关键词定位目标。
优先搜索和读取相关范围。readFileRange 以返回的 NEXT_LINE 为准续读，原请求结束行不代表该范围已全部送达。
每批阅读后保留简短工作笔记：目标、文件、已读范围、关键事实、未确认问题和下一步。事实保留来源位置。
收到 EOF 只代表到达文件尾，还要检查前文覆盖是否连续；不要声称未读取的内容已经检查。
需要核查旧内容时说明原因并缩小到有关范围。发现重复跳过后改变策略或据已有证据回答，不反复提交完全相同调用。
信息足够时直接回答，区分已确认事实和推测；报告缺失证据，避免无关工具调用。
