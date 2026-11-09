东安智码可选排版预览插件（LibreOffice 25.2.7.2 x64）

1. 将压缩包里的tools文件夹解压到东安智码EXE旁边：
   东安智码目录/
     DongAn-CodeWise-1.7.2-Win7-x64-portable.exe
     tools/libreoffice/program/soffice.com
   不要只复制soffice.com；整个tools/libreoffice目录必须保留。
2. 重启智码，在文档预览区点击“排版预览（PDF）”。
   JAR用户也可将tools文件夹放在JAR旁边。
3. 如电脑已经安装LibreOffice，可以不下载插件，自动检测或通过
   发送区“选项→预览引擎设置”指定soffice.com/soffice.exe。
4. 移走tools/libreoffice即可停用插件。主程序仍可生成、修改文档和使用基础内容预览。

基础预览不是Office页面：Word显示提取的文字/表格，Excel显示数据，PPT由Java基础绘制。
插件将文档转换为PDF再显示页面，更适合检查排版，但不能保证与Microsoft Office完全一致。
字体、公式、图表、分页和复杂特效仍可能存在差异；编辑界面仍是基础内容编辑，不是完整Office。
插件附带说明支持Windows 7 SP1 x64，尚未在实际Win7电脑验收；请在目标机器验证。
这是可选插件包，不包含主程序，也不需要单独安装Python。
原始许可证与来源见tools/libreoffice/CodeWise-THIRD-PARTY.txt及同目录原始许可文件。
