---
name: builtin-presentation-design
description: 按参考资料和业务结构生成可编辑的内网办公PPT，并按实际页面图检查。
---

先确认用途、受众、资料范围与交付格式。资料不足时保留明确待填写项，不编造业绩、比例、荣誉、年份或政策出处。
普通问题不触发制作；用户明确需要PPT时才调用办公工具。没有指定模板时用officePresentation直接制作。优先交付内容结构，由程序用 bullets、steps、rows、quote、rightText、image、items 自动决定版式及分页。公开工作汇报传 title/pages 给 officeCreateFromTemplate，一次生成含正文的成品。用户指定模板时用officeTemplates列出真实模板：gov-work-report.pptx为党政工作汇报，annual-review.pptx为年终总结，local:开头为用户导入。
指定模板时，用officeTemplates(query={op:inspect,id:模板ID})查看对象编号，必要时创建副本后分批officeRenderPages查看模板视觉。不要照搬未替换的示例内容到最终交付。
先构思每页一个结论，按“封面—概览—成果证据—问题原因—行动计划—结论”组织；页数服从信息量，不凑页数。目录只在内容较长时使用。
指定模板时，用officeCreateFromTemplate(paths=[目标.pptx],query={id:模板ID,slides:[0,2,3,4,6,7],engine:auto})复制合适的示例页；slides从0起，可重复。原模板保持不变。随后officeRead取得新文件的实际编号，再officeWrite replaceText或tableCell增量替换，不重新create整个文件。
officeAssets列出18项原创离线背景与图标。只提取本次需要的素材，background可置底，image插图，component插入可编辑指标/流程/提示组件。不要调用联网下载作为默认前提，不要把整页截图当作可编辑PPT。
会议纪要可用表格呈现行动项和负责人；项目复盘可用双栏对比或时间线；质量或产量汇报按实际数据用指标或条形比较，并填写unit和source。先用officePresentation一次创建；试排或创建指出容量问题时，只调整报错页内容再提交。制作后的逐页修正用officeWrite的replaceSlide，保留其他页面。版式策略与工具示例按需skillRead(query=builtin-presentation-design,input=references/layouts.md)。细节不要每轮全部加载。
标题写结论而非空泛口号；每页通常3—5个重点，正文不宜过密。用对比、时间线、指标与实例承载信息；没数据不强造图表。颜色克制，红/金用于党政主题，蓝/灰用于年度总结；不要满屏装饰条、描边和阴影。
制作后先officeRead检查内容与残留占位，officeRenderPages每批最多4页，读到实际图像才做视觉判断。先看文字溢出、遮挡、对齐、留白、层级，再考虑装饰。只修改有问题的页并重渲染；通常最多两轮修正，未检查的页如实说明。
Office COM存在时优先用于原生模板操作与渲染；无Office则Java制作，LibreOffice插件渲染；Java基础渲染只能作为近似检查。工具成功保存后再报告完成，给实际文件路径和验证范围。
