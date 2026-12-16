package com.company.aicoding.ai;

import com.company.aicoding.config.AppConfig;
import com.company.aicoding.model.SelectedFile;
import com.fasterxml.jackson.databind.*;
import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;
import java.io.File;
import java.lang.reflect.Method;
import java.util.*;
import static org.junit.Assert.*;

public class MessageAttachmentRequestTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();
    private OpenAiCompatibleClient client() {
        return new OpenAiCompatibleClient(new AppConfig("http://127.0.0.1:9/v1", "", "test", 5, .2, 4096, true, 200000, 800000).withContextBudget(8192,8192,false));
    }
    private String decorate(OpenAiCompatibleClient client, String request) throws Exception {
        Method method = OpenAiCompatibleClient.class.getDeclaredMethod("withMessageAttachments", String.class);
        method.setAccessible(true);
        return (String) method.invoke(client, request);
    }
    private static final String REQUEST = "{\"messages\":[{\"role\":\"system\",\"content\":\"system\"},{\"role\":\"user\",\"content\":\"question\"}]}";

    @Test public void emptyAttachmentsLeaveWirePayloadExactlyUnchanged() throws Exception {
        assertEquals(REQUEST, decorate(client(), REQUEST));
    }
    @Test public void textAttachmentsRemainStringAndAreTaskScoped() throws Exception {
        OpenAiCompatibleClient client = client();
        client.setMessageAttachments(Arrays.asList(new SelectedFile(new File("note.txt"), "note.txt", "unique-reference")));
        String output = decorate(client, REQUEST);
        JsonNode tree = new ObjectMapper().readTree(output);
        assertTrue(tree.get("messages").get(1).get("content").isTextual());
        assertTrue(output.contains("unique-reference"));
        assertEquals("system", tree.get("messages").get(0).get("content").asText());
        assertEquals(output, decorate(client, REQUEST));
        assertEquals(REQUEST, decorate(client(), REQUEST));
        client.setMessageAttachments(Collections.<SelectedFile>emptyList());
        assertEquals(REQUEST, decorate(client, REQUEST));
    }
    @Test public void imagesAreActualBase64AndPreserveExistingMultimodalContent() throws Exception {
        File image = temporary.newFile("screen.png");
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(3, 5, java.awt.image.BufferedImage.TYPE_INT_RGB), "png", image);
        OpenAiCompatibleClient client = client();
        client.setMessageAttachments(Arrays.asList(new SelectedFile(image, "screen.png", "screen")));
        String request = "{\"messages\":[{\"role\":\"user\",\"content\":[{\"type\":\"text\",\"text\":\"original\"}]}]}";
        JsonNode content = new ObjectMapper().readTree(decorate(client, request)).get("messages").get(0).get("content");
        assertEquals("original", content.get(0).get("text").asText());
        int images = 0;
        for (JsonNode part : content) if ("image_url".equals(part.path("type").asText())) {
            images++;
            String url = part.get("image_url").get("url").asText();
            assertTrue(url.startsWith("data:image/png;base64,"));
            assertArrayEquals(java.nio.file.Files.readAllBytes(image.toPath()), Base64.getDecoder().decode(url.substring(url.indexOf(',') + 1)));
        }
        assertEquals(1, images);
        assertEquals(decorate(client, request), decorate(client, request));
    }
    @Test public void referenceTextHasABoundedBudget() throws Exception {
        char[] large = new char[90000]; Arrays.fill(large, 'x');
        OpenAiCompatibleClient client = client();
        client.setMessageAttachments(Arrays.asList(new SelectedFile(new File("large.txt"), "large.txt", new String(large))));
        Method method = OpenAiCompatibleClient.class.getDeclaredMethod("prepareRequest", String.class);
        method.setAccessible(true);
        String output = (String)method.invoke(client, REQUEST);
        assertTrue(output.contains("上下文摘录已压缩"));
        assertTrue(output.length() < 32768);
        assertTrue(output.contains("question"));
    }
}
