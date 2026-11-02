package com.company.aicoding.ai;
import com.fasterxml.jackson.databind.*;
import com.company.aicoding.project.ProjectPaths;
import org.junit.Test;
import java.io.File;
import static org.junit.Assert.*;
public class ModelPathJsonTest {
    private final ObjectMapper json=new ObjectMapper();
    @Test public void repairsSingleAndDoubleBackslashesBeforeEscapeDecoding()throws Exception{
        String slash=String.valueOf('\\');
        for(String sep:new String[]{slash,slash+slash}){
            String raw="{\"paths\":[\"src"+sep+"new"+sep+"test.java\",\"中文"+sep+"report.txt\"]}";
            JsonNode paths=json.readTree(ModelPathJson.normalize(raw)).path("paths");
            assertEquals("src/new/test.java",paths.get(0).asText());assertEquals("中文/report.txt",paths.get(1).asText());
        }
    }
    @Test public void neverRewritesCodeOrMessages()throws Exception{
        String code="String s = \"C:\\new\\test\";\n\\bregex\\t";
        String raw="{\"changes\":[{\"path\":\"src\\new.txt\",\"newContent\":"+json.writeValueAsString(code)+"}],\"message\":\"line\\nnext\"}";
        JsonNode result=json.readTree(ModelPathJson.normalize(raw));
        assertEquals("src/new.txt",result.path("changes").get(0).path("path").asText());
        assertEquals(code,result.path("changes").get(0).path("newContent").asText());assertEquals("line\nnext",result.path("message").asText());
    }
    @Test public void keepsUnicodeAndRejectsTraversalAfterNormalization()throws Exception{
        String raw="{\"path\":\"\\u4e2d\\u6587/report.txt\"}";
        assertEquals("中文/report.txt",json.readTree(ModelPathJson.normalize(raw)).path("path").asText());
        String path=json.readTree(ModelPathJson.normalize("{\"path\":\"..\\Windows\\bad.txt\"}")).path("path").asText();
        try{ProjectPaths.normalizeSafeRelativeFilePath(new File("project"),path);fail();}catch(java.io.IOException expected){}
    }
    @Test public void ignoresPathLookingTextInsideCode()throws Exception{
        String code="{\"path\":\"C:\\temp\\new.txt\"}";
        String raw="{\"newContent\":"+json.writeValueAsString(code)+"}";
        assertEquals(raw,ModelPathJson.normalize(raw));
    }
}
