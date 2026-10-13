package com.company.aicoding.ai;
import org.junit.Test;
import static org.junit.Assert.*;
public class ResponsePreviewTest {
    @Test public void decodesPartialAnswerWithoutShowingProtocol() {
        assertEquals("你好\n世", ResponsePreview.text("{\"action\":\"finish\",\"message\":\"你好\\n世\\u"));
        assertEquals("你好世界", ResponsePreview.text("{\"action\":\"finish\",\"message\":\"你好\\u4e16\\u754c\"}"));
    }
    @Test public void hidesToolsSqlAndNestedMessageFields() {
        assertEquals("", ResponsePreview.text("{\"action\":\"query\",\"sql\":\"DELETE FROM A\",\"message\":\"未经验证的回答\"}"));
        assertEquals("", ResponsePreview.text("{\"changes\":[{\"message\":\"not an answer\"}]}"));
    }
    @Test public void showsPlainTextAndChangeSummary() {
        assertEquals("正文", ResponsePreview.text("正文"));
        assertEquals("新增功能", ResponsePreview.text("{\"summary\":\"新增功能"));
        assertEquals("好", ResponsePreview.text("```json\n{\"action\":\"finish\",\"message\":\"好"));
    }
}
