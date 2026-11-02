---
name: builtin-report-writing
description: 基于本地Word模板撰写工作汇报、年度总结和会议纪要，保持层级、事实来源与可编辑结构。
---
先理解受众、篇幅与用途；先提炼结论再展开依据，不把原始资料逐段拼贴。不编造单位、日期、政策、比例、荣誉和责任人。
officeTemplates列出gov-report.docx及用户导入模板，officeCreateFromTemplate创建副本。officeRead先读取段落/表格编号，outline查看章节。用replaceParagraph/tableCell局部修改，不重建未改章节。
正式汇报建议“总体情况—重点工作及成效—问题分析—后续举措”。每个小节先结论、再事实、最后行动。年度总结区分已完成和拟开展，会议纪要区分讨论意见、形成决议和待办。
使用真实Word段落、标题样式和表格；不用空格拼版、不把正文画成图片。保留模板页眉页脚、页边距与未改动对象。长文档按章节增量保存，不让每次工具返回包含全部正文。
必要时officeCom先environment确认Word；inspect可列出书签与内容控件。bookmark按name填充，contentControl按tag填充，找不到标记先定位而非猜测。
officeRenderPages按批检查分页、标题孤行、表格跨页、页眉页脚及字距。没有实际页面图时只报告内容/结构检查。只根据工具成功结果报告保存和验证范围。
