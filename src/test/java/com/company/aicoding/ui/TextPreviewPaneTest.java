package com.company.aicoding.ui;
import org.junit.*;import org.junit.rules.TemporaryFolder;import java.io.*;import static org.junit.Assert.*;
public class TextPreviewPaneTest {
 @Rule public TemporaryFolder temp=new TemporaryFolder();
 @Test public void rendersMarkdownStructureAndCode(){String html=TextPreviewPane.render("# 标题\n\n| 字段 | 类型 |\n| --- | --- |\n| 名字 | 文本 |\n\n```java\nint n=1;\n```",true,new File("x.md"),new File("."));assertTrue(html.contains("<h1>标题</h1>"));assertTrue(html.contains("<table"));assertTrue(html.contains("<pre>"));assertTrue(html.contains("int n=1;"));}
 @Test public void doesNotLoadRemoteResourcesOrExecuteActiveHtml(){String html=TextPreviewPane.render("<script>alert(1)</script><iframe src='http://example.com'></iframe><img src='https://example.com/x.png'><div style='background:url(http://example.com/a)'>正文</div>",false,new File("x.html"),new File("."));assertFalse(html.contains("example.com"));assertFalse(html.contains("alert(1)"));assertTrue(html.contains("正文"));}
 @Test public void previewsProjectImagesOnly()throws Exception{File root=temp.newFolder(),image=new File(root,"picture.png"),doc=new File(root,"x.md");java.nio.file.Files.write(image.toPath(),new byte[]{1});String html=TextPreviewPane.render("![图](picture.png)",true,doc,root);assertTrue(html.contains(image.toURI().toString()));assertFalse(TextPreviewPane.render("![图](../outside.png)",true,doc,root).contains("<img"));}
}
