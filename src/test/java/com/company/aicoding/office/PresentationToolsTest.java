package com.company.aicoding.office;

import com.company.aicoding.agent.AgentAction;
import com.company.aicoding.agent.AgentToolRegistry;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xslf.usermodel.XSLFTable;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.IOException;
import java.util.Collections;

import static org.junit.Assert.*;

public class PresentationToolsTest {
    @Rule public TemporaryFolder workspace = new TemporaryFolder();

    @Test public void checksAndCreatesEditableDeckThroughAgentRegistry() throws Exception {
        File root = workspace.getRoot();
        AgentToolRegistry registry = new AgentToolRegistry(null);
        String slides = "[{\"layout\":\"cover\",\"title\":\"产线质量复盘\"},"
                + "{\"layout\":\"bars\",\"title\":\"抽检数量\",\"unit\":\"件\",\"source\":\"来源：测试台账\","
                + "\"items\":[{\"label\":\"产线 A\",\"value\":0},{\"label\":\"产线 B\",\"value\":0.5}]},"
                + "{\"layout\":\"table\",\"title\":\"行动清单\",\"rows\":[[\"事项\",\"负责人\"],[\"复查工序\",\"质量组\"]]}]";
        AgentAction action = action("check", slides);
        assertFalse(OfficeCreationTools.requiresApproval(action));
        assertTrue(registry.execute(root, action).contains("3 页"));
        assertEquals(0, root.list().length);

        action = action("create", slides);
        assertTrue(OfficeCreationTools.requiresApproval(action));
        assertTrue(registry.execute(root, action).contains("办公文件已保存"));
        File output = new File(root, "汇报.pptx");
        try (XMLSlideShow deck = OfficeTools.loadDeck(output)) {
            assertEquals(3, deck.getSlides().size());
            XSLFTable table = (XSLFTable) deck.getSlides().get(2).getShapes().stream()
                    .filter(XSLFTable.class::isInstance).findFirst().get();
            assertEquals("质量组", table.getCell(1, 1).getText());
        }
        String text = new OfficeTools().read(output, 0, 2);
        assertTrue(text.contains("0.5件"));
        assertTrue(text.contains("测试台账"));
        try {
            registry.execute(root, action);
            fail("不能覆盖已经生成的文件");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("已存在"));
        }
    }

    @Test public void invalidPageReportsItsNumberAndLeavesNoOutput() throws Exception {
        File root = workspace.getRoot();
        String slides = "[{\"layout\":\"cover\",\"title\":\"复盘\"},"
                + "{\"layout\":\"table\",\"title\":\"任务表\",\"rows\":[[\"事项\",\"责任\"],[\"复查\"]]}]";
        for (String op : new String[]{"check", "create"}) {
            try {
                new OfficeTools().execute(root, action(op, slides));
                fail("必须拒绝列数错误的表格");
            } catch (IOException expected) {
                assertTrue(expected.getMessage().contains("第 2 页"));
            }
            assertEquals(0, root.list().length);
        }
    }

    @Test public void excessivePageTextIsRejectedBeforeSaving() throws Exception {
        String longTitle = String.join("", Collections.nCopies(90, "需要拆页的超长标题"));
        String slides = "[{\"layout\":\"content\",\"title\":\"" + longTitle + "\"}]";
        try {
            new OfficeTools().execute(workspace.getRoot(), action("create", slides));
            fail("排版容量检查必须拦截超长文字");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("第 1 页"));
            assertTrue(expected.getMessage().contains("超出版式容量"));
        }
        assertEquals(0, workspace.getRoot().list().length);
    }

    private AgentAction action(String op, String slides) {
        AgentAction action = new AgentAction();
        action.setAction(PresentationTools.NAME);
        if ("create".equals(op)) action.setPaths(Collections.singletonList("汇报.pptx"));
        action.setQuery("{\"op\":\"" + op + "\",\"slides\":" + slides + "}");
        return action;
    }
}
