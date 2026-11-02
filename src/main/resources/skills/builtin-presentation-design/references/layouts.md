布局与组件手册

模板页索引（两个内置PPT模板各8页，从0起）：
0 封面：标题、主题、副标题、单位/汇报人/日期。
1 目录：4个章节，可按需不用。
2 成果：3个指标卡，指标值必须有真实来源。无数据可将此页替换为图文实例，不用虚构数字。
3 对比：问题原因与改进举措，左右各3项，相关项目一一对应。
4 路径：4阶段推进任务，写行动、责任与节点，不把整段正文塞进小卡片。
5 案例：左图右文；内置工业图标只是示意素材，不能声称是现场照片。
6 任务表：重点事项、举措、责任、节点；按shape编号和tableCell操作修改。
7 总结：一句话结论和下一步。

素材：officeAssets(query={"op":"list"})。导出背景：paths=["assets/gov-cover.png"],query={"op":"export","id":"gov-red-cover"}。
导出图标：paths=["assets/trend.png"],query={"op":"export","id":"trend"}。
PPT背景：officeWrite query={"operations":[{"op":"background","slide":0,"path":"assets/gov-cover.png"}]}。
指标组件：{"op":"component","kind":"metric","slide":1,"x":60,"y":160,"width":260,"height":220,"title":"质量提升","value":"真实指标","text":"口径与来源","color":"9B1825"}。
复制页面：{"op":"duplicateSlide","index":2}追加到末尾。表格改单元格：{"op":"tableCell","slide":6,"shape":实际表格编号,"row":1,"column":0,"text":"真实任务"}。
以上query是JSON字符串，外层仍遵循客户端工具协议。操作前先officeRead确认复制后的新编号。

文字与图片：标题通常28—40点，正文18—24点，说明不宜小于12—14点。预留边距及换行余量；字体变小不是解决内容过多的首选，优先精简或拆页。背景不压低文字对比度。照片优先用用户资料，所有图片标明真实用途；没有图片时用图形表达结构，不伪造照片。
