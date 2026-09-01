package com.company.aicoding.project;

import org.apache.pdfbox.io.MemoryUsageSetting;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class PdfSupport {
    private static final int DEFAULT_MAX_TEXT_CHARS = 60000;
    private static final int DEFAULT_MAX_RENDER_PAGES = 3;
    private static final float DEFAULT_RENDER_DPI = 110f;

    private PdfSupport() {
    }

    public static String extractText(File file, int maxChars) throws IOException {
        int effectiveMaxChars = maxChars <= 0 ? DEFAULT_MAX_TEXT_CHARS : maxChars;
        PDDocument document = PDDocument.load(file, MemoryUsageSetting.setupTempFileOnly());
        try {
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(document);
            String trimmed = text == null ? "" : text.trim();
            if (trimmed.length() == 0) {
                return "[PDF attachment: " + file.getName() + ", " + file.length()
                        + " bytes, " + document.getNumberOfPages()
                        + " pages. No selectable text was extracted. If a vision model is configured, the first pages will be sent as images in chat mode.]";
            }
            if (trimmed.length() > effectiveMaxChars) {
                return "[PDF text extracted from " + file.getName() + ", truncated to "
                        + effectiveMaxChars + " characters]\n"
                        + trimmed.substring(0, effectiveMaxChars);
            }
            return "[PDF text extracted from " + file.getName() + ", pages="
                    + document.getNumberOfPages() + "]\n" + trimmed;
        } finally {
            document.close();
        }
    }

    public static List<PdfPageImage> renderFirstPages(File file) throws IOException {
        return renderPages(file, DEFAULT_MAX_RENDER_PAGES, DEFAULT_RENDER_DPI);
    }

    public static List<PdfPageImage> renderPages(File file, int maxPages, float dpi) throws IOException {
        List<PdfPageImage> images = new ArrayList<PdfPageImage>();
        PDDocument document = PDDocument.load(file, MemoryUsageSetting.setupTempFileOnly());
        try {
            PDFRenderer renderer = new PDFRenderer(document);
            int pages = Math.min(Math.max(maxPages, 0), document.getNumberOfPages());
            for (int index = 0; index < pages; index++) {
                BufferedImage image = renderer.renderImageWithDPI(index, dpi, ImageType.RGB);
                try {
                    ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                    ImageIO.write(image, "png", outputStream);
                    images.add(new PdfPageImage(index + 1, outputStream.toByteArray()));
                } finally {
                    image.flush();
                }
            }
            return images;
        } finally {
            document.close();
        }
    }

    public static class PdfPageImage {
        private final int pageNumber;
        private final byte[] pngBytes;

        public PdfPageImage(int pageNumber, byte[] pngBytes) {
            this.pageNumber = pageNumber;
            this.pngBytes = pngBytes;
        }

        public int getPageNumber() {
            return pageNumber;
        }

        public byte[] getPngBytes() {
            return pngBytes;
        }
    }
}
