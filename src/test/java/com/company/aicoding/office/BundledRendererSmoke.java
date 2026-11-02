package com.company.aicoding.office;

import java.io.File;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

/** Manual integration check against the actual bundled native renderer. */
public final class BundledRendererSmoke {
    public static void main(String[] args) throws Exception {
        File root = new File(args[0]).getCanonicalFile();
        OfficeTemplates.export(root);
        File engine = OfficeRenderer.discover();
        if (engine == null || !engine.getCanonicalPath().contains("tools" + File.separator + "libreoffice"))
            throw new AssertionError("Bundled engine was not discovered: " + engine);
        System.out.println("ENGINE=" + engine);
        for (String name : new String[]{"Word-正式报告.docx", "Excel-数据报表.xlsx", "PPT-blue.pptx"}) {
            String result = OfficeRenderer.render(root, new File(root, name));
            if (!result.startsWith("PDF预览已生成：")) throw new AssertionError(result);
            File pdf = new File(root, result.substring("PDF预览已生成：".length()));
            try (PDDocument doc = PDDocument.load(pdf)) {
                if (doc.getNumberOfPages() < 1 || new PDFTextStripper().getText(doc).trim().isEmpty())
                    throw new AssertionError("Empty PDF: " + pdf);
                if (name.endsWith("pptx") && doc.getNumberOfPages() != 3)
                    throw new AssertionError("Missing slides");
                System.out.println("PASS " + name + " pages=" + doc.getNumberOfPages() + " PDF=" + pdf);
            }
        }
    }
}
