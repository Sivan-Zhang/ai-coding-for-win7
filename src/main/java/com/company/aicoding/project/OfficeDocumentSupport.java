package com.company.aicoding.project;

import org.apache.poi.hslf.usermodel.HSLFSlideShow;
import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.extractor.WordExtractor;
import org.apache.poi.sl.extractor.SlideShowExtractor;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xslf.extractor.XSLFExtractor;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.Locale;

/** Extracts readable text from legacy and OOXML Microsoft Office attachments. */
public final class OfficeDocumentSupport {
    private static final int DEFAULT_MAX_TEXT_CHARS = 60000;

    private OfficeDocumentSupport() {
    }

    public static String extractText(File file, int maxChars) throws IOException {
        String extension = extensionOf(file);
        int effectiveMaxChars = maxChars <= 0 ? DEFAULT_MAX_TEXT_CHARS : maxChars;
        String text;
        if (".doc".equals(extension)) {
            text = extractDocText(file);
        } else if (".docx".equals(extension)) {
            text = extractDocxText(file);
        } else if (".xls".equals(extension) || ".xlsx".equals(extension)) {
            text = extractSpreadsheetText(file);
        } else if (".ppt".equals(extension)) {
            text = extractPptText(file);
        } else if (".pptx".equals(extension)) {
            text = extractPptxText(file);
        } else {
            throw new IOException("Unsupported Office document type: " + file.getName());
        }
        return describeExtractedText(file, text, effectiveMaxChars);
    }

    private static String extractDocText(File file) throws IOException {
        FileInputStream input = new FileInputStream(file);
        try {
            HWPFDocument document = new HWPFDocument(input);
            try {
                WordExtractor extractor = new WordExtractor(document);
                try {
                    return extractor.getText();
                } finally {
                    extractor.close();
                }
            } finally {
                document.close();
            }
        } finally {
            input.close();
        }
    }

    private static String extractDocxText(File file) throws IOException {
        FileInputStream input = new FileInputStream(file);
        try {
            XWPFDocument document = new XWPFDocument(input);
            try {
                XWPFWordExtractor extractor = new XWPFWordExtractor(document);
                try {
                    return extractor.getText();
                } finally {
                    extractor.close();
                }
            } finally {
                document.close();
            }
        } finally {
            input.close();
        }
    }

    private static String extractSpreadsheetText(File file) throws IOException {
        Workbook workbook = WorkbookFactory.create(file);
        try {
            DataFormatter formatter = new DataFormatter(Locale.getDefault());
            FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
            StringBuilder text = new StringBuilder();
            for (int sheetIndex = 0; sheetIndex < workbook.getNumberOfSheets(); sheetIndex++) {
                Sheet sheet = workbook.getSheetAt(sheetIndex);
                if (text.length() > 0) {
                    text.append('\n');
                }
                text.append("[Sheet: ").append(sheet.getSheetName()).append("]\n");
                for (Row row : sheet) {
                    boolean hasContent = false;
                    StringBuilder rowText = new StringBuilder();
                    for (Cell cell : row) {
                        String value = formatter.formatCellValue(cell, evaluator).trim();
                        if (value.length() == 0) {
                            continue;
                        }
                        if (hasContent) {
                            rowText.append(" | ");
                        }
                        rowText.append(columnName(cell.getColumnIndex())).append('=').append(value);
                        hasContent = true;
                    }
                    if (hasContent) {
                        text.append(rowText).append('\n');
                    }
                }
            }
            return text.toString();
        } finally {
            workbook.close();
        }
    }

    private static String extractPptText(File file) throws IOException {
        FileInputStream input = new FileInputStream(file);
        try {
            HSLFSlideShow slideShow = new HSLFSlideShow(input);
            try {
                SlideShowExtractor extractor = new SlideShowExtractor(slideShow);
                return extractor.getText();
            } finally {
                slideShow.close();
            }
        } finally {
            input.close();
        }
    }

    private static String extractPptxText(File file) throws IOException {
        FileInputStream input = new FileInputStream(file);
        try {
            XMLSlideShow slideShow = new XMLSlideShow(input);
            try {
                XSLFExtractor extractor = new XSLFExtractor(slideShow);
                return extractor.getText();
            } finally {
                slideShow.close();
            }
        } finally {
            input.close();
        }
    }

    private static String describeExtractedText(File file, String text, int maxChars) {
        String trimmed = text == null ? "" : text.trim();
        String header = "[Office attachment: " + file.getName() + ", text extracted]";
        if (trimmed.length() == 0) {
            return header + "\n[No readable text was extracted.]";
        }
        if (trimmed.length() > maxChars) {
            return header + "\n[Text truncated to " + maxChars + " characters]\n"
                    + trimmed.substring(0, maxChars);
        }
        return header + "\n" + trimmed;
    }

    private static String columnName(int columnIndex) {
        StringBuilder name = new StringBuilder();
        int value = columnIndex + 1;
        while (value > 0) {
            int remainder = (value - 1) % 26;
            name.insert(0, (char) ('A' + remainder));
            value = (value - 1) / 26;
        }
        return name.toString();
    }

    private static String extensionOf(File file) {
        String name = file == null ? "" : file.getName().toLowerCase(Locale.ENGLISH);
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot);
    }
}
