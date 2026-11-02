package com.company.aicoding.ui;
import org.junit.Test;
import static org.junit.Assert.*;
public class MessageCodeBlockTest {
    @Test public void copyUsesOriginalCodeWithoutLabelsOrLineNumbers()throws Exception{
        final java.awt.datatransfer.Clipboard clipboard=new java.awt.datatransfer.Clipboard("isolated-code-test");
        String source="public class Demo {\n\t// 中文\n}\n";
        javax.swing.SwingUtilities.invokeAndWait(()->new MessageCodeBlock(null,"java",source).copyTo(clipboard));
        assertEquals(source,clipboard.getData(java.awt.datatransfer.DataFlavor.stringFlavor));
    }
    @Test public void preservesCodeIndentationTabsAndTrailingNewline(){
        MessageCodeBlock.Fence f=MessageCodeBlock.parse(new String[]{"```java","class Demo {","\tString s = \"你好\";","}","```","后文"},0);
        assertEquals("java",f.language);assertEquals("class Demo {\n\tString s = \"你好\";\n}\n",f.source);assertEquals(4,f.end);
    }
    @Test public void supportsLongFencesTildesAndStreamedPartialCode(){
        MessageCodeBlock.Fence f=MessageCodeBlock.parse(new String[]{"````md","```java","code","```","````"},0);
        assertEquals("```java\ncode\n```\n",f.source);
        assertEquals("print(1)\n",MessageCodeBlock.parse(new String[]{"~~~python","print(1)","~~~"},0).source);
        assertEquals("partial",MessageCodeBlock.parse(new String[]{"```js","partial"},0).source);
        assertNull(MessageCodeBlock.parse(new String[]{"普通文字"},0));
    }
}
