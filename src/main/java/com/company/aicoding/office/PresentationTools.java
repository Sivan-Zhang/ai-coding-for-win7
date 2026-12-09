package com.company.aicoding.office;

import com.company.aicoding.agent.AgentAction;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.apache.poi.xslf.usermodel.XMLSlideShow;

import java.awt.Dimension;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Locale;
import java.util.List;

/** Builds editable presentations using a content plan and the existing offline slide renderer. */
final class PresentationTools {
    static final String NAME = "officePresentation";
    static final String HELP = "officePresentation：没有指定模板时从零制作可编辑PPTX。"
            + "paths=[新文件.pptx]，query是JSON字符串 {op:create,theme:blue/minimal/dark,slides:[{title,text/bullets/steps/rows/...}]}。"
            + "layout 省略或用 auto，程序根据内容选版：text/bullets普通正文，steps流程，rows表格，quote引文，rightText对照，image图文，items并列；role=metrics用指标卡，role=comparison用数值条形图，role=summary用结论页。文字、表格和条目可自动分页。"
            + "op=check可省略paths，按同样的排版规则试排，回报页码和错误，不写文件。"
            + "layout=compose可自由组合：columns:[{weight:2,blocks:[{kind:text,label:小标题,text:结论}]},"
            + "{weight:1,blocks:[{kind:metric,label:指标,value:真实值},{kind:callout,text:说明}]}]。"
            + "1–3个columns，每栏1–3个blocks，weight为1–4的相对尺寸；image块用path和可选label。"
            + "cover/section/content用text；cover可用image指定项目图片；twoColumn用leftTitle,text,rightTitle,rightText；"
            + "metrics用items:[{label,value,detail}] 2–4项；timeline用items:[{label,detail}] 3–5项；"
            + "cards用items:[{label,detail}] 2–6项，适合并列发现、案例或举措；"
            + "bars用items:[{label,value:非负数字}] 2–6项，可设unit；"
            + "table用rows:[[表头…],[数据…]]，2–5列、2–7行；"
            + "imageRight用text和image（项目内PNG/JPEG）。正文页可用source标注资料出处。"
            + "按页选适合信息的版式，用真实数据，先读参考资料；检查报错后缩短或拆页，不反复套用同一页型。";

    String execute(File root, AgentAction action, JsonNode spec) throws IOException {
        root = root.getCanonicalFile();
        if (action.getQuery() != null && action.getQuery().length() > 500_000) {
            throw new IOException("PPT 方案过长，请精简文字或拆成多个文件");
        }
        String operation = spec.path("op").asText("create");
        boolean check = "check".equals(operation);
        if (!check && !"create".equals(operation)) throw new IOException("op 仅支持 check 或 create");
        String theme = spec.path("theme").asText("blue");
        if (!Arrays.asList("blue", "minimal", "dark").contains(theme)) {
            throw new IOException("theme 须为 blue、minimal 或 dark");
        }
        List<ObjectNode> slides = PresentationPlan.prepare(spec.path("slides"), 40);
        if (check) {
            try (XMLSlideShow deck = new XMLSlideShow()) {
                deck.setPageSize(new Dimension(960, 540));
                for (JsonNode page : slides) {
                    SlideLayouts.build(root, deck, deck.createSlide(), page, theme);
                }
            }
            return "PPT 试排通过，共 " + slides.size() + " 页。可以使用相同 slides 调用 create 保存。";
        }
        if (action.getPaths().size() != 1) throw new IOException("paths 须指定一个新的 .pptx 文件");
        File output = OfficeTools.resolve(root, action.getPaths().get(0));
        if (!output.getName().toLowerCase(Locale.ROOT).endsWith(".pptx")) {
            throw new IOException("输出格式须为 .pptx");
        }
        ObjectMapper mapper = new ObjectMapper();
        ObjectNode batch = mapper.createObjectNode().put("create", true).put("theme", theme);
        for (JsonNode page : slides) {
            ObjectNode slide = page.deepCopy();
            batch.withArray("operations").add(slide.put("op", "slide"));
        }
        return new OfficeTools().write(root, output, mapper.writeValueAsString(batch));
    }
}
