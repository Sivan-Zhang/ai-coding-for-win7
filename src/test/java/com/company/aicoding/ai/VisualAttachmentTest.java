package com.company.aicoding.ai;

import com.company.aicoding.config.AppConfig;
import com.company.aicoding.model.SelectedFile;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.*;
import static org.junit.Assert.*;

public class VisualAttachmentTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();
    private OpenAiCompatibleClient client() {
        return new OpenAiCompatibleClient(new AppConfig("http://localhost/v1", "", "Qwen3.8-27B", 120, .2, 8192, true, 200000, 800000));
    }
    private SelectedFile image() throws Exception {
        File file = temp.newFile("截图.png");
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(3, 5, java.awt.image.BufferedImage.TYPE_INT_RGB), "png", file);
        return new SelectedFile(file, "临时附件/截图.png", "image", "UTF-8", false, false, true);
    }
    @Test public void generationPreservesCodePromptAndIncludesPixels() throws Exception {
        OpenAiCompatibleClient client = client();
        SelectedFile image = image();
        client.setVisualAttachments(Arrays.asList(image));
        File code = temp.newFile("Demo.java");
        String source = new String(new char[12000]).replace('\0', 'a') + "UNIQUE_END_OF_SOURCE";
        SelectedFile selected = new SelectedFile(code, "Demo.java", source);
        Method method = OpenAiCompatibleClient.class.getDeclaredMethod("buildRequest", String.class, List.class, String.class);
        method.setAccessible(true);
        String json = new ObjectMapper().writeValueAsString(method.invoke(client, "按图片修改", Arrays.asList(selected), ""));
        assertTrue(json.contains("data:image/png;base64," + Base64.getEncoder().encodeToString(Files.readAllBytes(image.getFile().toPath()))));
        assertTrue(json.contains("UNIQUE_END_OF_SOURCE"));
        assertFalse(json.contains("不要直接输出修改 JSON"));
    }
    @Test public void nativeSessionKeepsPixelsInInitialMessageWithoutCountingBase64AsText() throws Exception {
        OpenAiCompatibleClient client = client();
        OpenAiCompatibleClient.AgentSession session = client.startAgentSession("看看图片", "");
        SelectedFile image = image();
        client.attachVisualFiles(session, Arrays.asList(image));
        client.attachVisualFiles(session, Arrays.asList(image));
        Field field = session.getClass().getDeclaredField("nativeMessages"); field.setAccessible(true);
        List<?> messages = (List<?>) field.get(session);
        assertEquals(2, messages.size());
        String json = new ObjectMapper().writeValueAsString(messages);
        assertEquals(1, json.split("data:image/png;base64,", -1).length - 1);
        assertTrue(json.contains("看看图片"));
    }
}
