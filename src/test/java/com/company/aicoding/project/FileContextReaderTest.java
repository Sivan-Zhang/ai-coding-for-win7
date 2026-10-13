package com.company.aicoding.project;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.poi.hslf.usermodel.HSLFSlide;
import org.apache.poi.hslf.usermodel.HSLFSlideShow;
import org.apache.poi.hslf.usermodel.HSLFTextBox;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xslf.usermodel.XSLFSlide;
import org.apache.poi.xslf.usermodel.XSLFTextBox;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.File;
import java.io.IOException;
import java.awt.image.BufferedImage;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.imageio.ImageIO;

import com.company.aicoding.model.SelectedFile;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FileContextReaderTest {
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test(expected = IOException.class)
    public void rejectsFilesOutsideProjectRoot() throws Exception {
        File root = temporaryFolder.newFolder("project");
        File outside = temporaryFolder.newFile("secret.java").getCanonicalFile();

        FileContextReader.ensureInsideRoot(root.getCanonicalFile(), outside);
    }

    @Test
    public void readsGbkFilesWithoutCorruptingChineseText() throws Exception {
        File root = temporaryFolder.newFolder("gbk-project");
        File source = new File(root, "Demo.java");
        Files.write(source.toPath(), "class Demo { String text = \"中文\"; }".getBytes(Charset.forName("GBK")));

        FileNode node = new FileNode(source, "Demo.java", false);
        List<SelectedFile> selectedFiles = new FileContextReader(root, 10000L, 10000L)
                .readSelectedFiles(Arrays.asList(node));

        assertEquals(1, selectedFiles.size());
        assertEquals("class Demo { String text = \"中文\"; }", selectedFiles.get(0).getContent());
        assertEquals("GBK", selectedFiles.get(0).getCharsetName());
        assertFalse(selectedFiles.get(0).hasUtf8Bom());
    }
    @Test public void legacyByteLimitsDoNotRejectLargeSelectedFiles() throws Exception {
        File root=temporaryFolder.newFolder("large-project");
        File first=new File(root,"one.txt"),second=new File(root,"two.txt");
        byte[] bytes=new byte[900000];java.util.Arrays.fill(bytes,(byte)'x');
        Files.write(first.toPath(),bytes);Files.write(second.toPath(),bytes);
        List<SelectedFile> selected=new FileContextReader(root,200000,800000)
                .readSelectedFiles(Arrays.asList(new FileNode(first,"one.txt",false),new FileNode(second,"two.txt",false)));
        assertEquals(2,selected.size());assertEquals(900000,selected.get(0).getContent().length());
    }

    @Test
    public void readsUtf8BomFilesAndStripsBomFromContent() throws Exception {
        File root = temporaryFolder.newFolder("utf8-bom-project");
        File source = new File(root, "Demo.java");
        byte[] content = "class Demo {}".getBytes(StandardCharsets.UTF_8);
        byte[] bytes = new byte[content.length + 3];
        bytes[0] = (byte) 0xEF;
        bytes[1] = (byte) 0xBB;
        bytes[2] = (byte) 0xBF;
        System.arraycopy(content, 0, bytes, 3, content.length);
        Files.write(source.toPath(), bytes);

        FileNode node = new FileNode(source, "Demo.java", false);
        List<SelectedFile> selectedFiles = new FileContextReader(root, 10000L, 10000L)
                .readSelectedFiles(Arrays.asList(node));

        assertEquals("class Demo {}", selectedFiles.get(0).getContent());
        assertEquals("UTF-8", selectedFiles.get(0).getCharsetName());
        assertTrue(selectedFiles.get(0).hasUtf8Bom());
    }

    @Test
    public void extractsDocxTextAsReadOnlyContext() throws Exception {
        File root = temporaryFolder.newFolder("docx-project");
        File source = new File(root, "note.docx");
        writeDocx(source, "hello docx");

        FileNode node = new FileNode(source, "note.docx", false);
        List<SelectedFile> selectedFiles = new FileContextReader(root, 10000L, 10000L)
                .readSelectedFiles(Arrays.asList(node));

        assertEquals("hello docx", selectedFiles.get(0).getContent());
        assertTrue(selectedFiles.get(0).isReadOnlyContext());
    }

    @Test
    public void describesImageAsReadOnlyContext() throws Exception {
        File root = temporaryFolder.newFolder("image-project");
        File source = new File(root, "screen.png");
        BufferedImage image = new BufferedImage(2, 3, BufferedImage.TYPE_INT_RGB);
        ImageIO.write(image, "png", source);

        FileNode node = new FileNode(source, "screen.png", false);
        OcrEngine unavailableOcr = new OcrEngine() {
            @Override
            public OcrResult recognize(File imageFile) {
                return OcrResult.unavailable("not installed");
            }
        };
        List<SelectedFile> selectedFiles = new FileContextReader(root, 10000L, 10000L, unavailableOcr)
                .readSelectedFiles(Arrays.asList(node));

        assertTrue(selectedFiles.get(0).getContent().contains("2x3"));
        assertTrue(selectedFiles.get(0).getContent().contains("Local OCR unavailable"));
        assertTrue(selectedFiles.get(0).isReadOnlyContext());
    }

    @Test
    public void includesLocalOcrTextInImageContext() throws Exception {
        File root = temporaryFolder.newFolder("ocr-image-project");
        File source = new File(root, "screen.png");
        BufferedImage image = new BufferedImage(20, 30, BufferedImage.TYPE_INT_RGB);
        ImageIO.write(image, "png", source);

        OcrEngine fakeOcr = new OcrEngine() {
            @Override
            public OcrResult recognize(File imageFile) {
                return OcrResult.success("Login failed: invalid password", "test-ocr", "eng");
            }
        };
        FileNode node = new FileNode(source, "screen.png", false);
        List<SelectedFile> selectedFiles = new FileContextReader(root, 10000L, 10000L, fakeOcr)
                .readSelectedFiles(Arrays.asList(node));

        String context = selectedFiles.get(0).getContent();
        assertTrue(context.contains("20x30"));
        assertTrue(context.contains("engine=test-ocr"));
        assertTrue(context.contains("Login failed: invalid password"));
    }

    @Test
    public void allowsLargePdfWhenOnlyMetadataIsUsedAsContext() throws Exception {
        File root = temporaryFolder.newFolder("pdf-project");
        File source = new File(root, "large.pdf");
        writePdf(source, "hello pdf");

        FileNode node = new FileNode(source, "large.pdf", false);
        List<SelectedFile> selectedFiles = new FileContextReader(root, 300L, 1000L)
                .readSelectedFiles(Arrays.asList(node));

        assertEquals(1, selectedFiles.size());
        assertTrue(selectedFiles.get(0).getContent().contains("hello pdf"));
        assertTrue(selectedFiles.get(0).isReadOnlyContext());
    }

    @Test
    public void extractsExcelAndPowerPointTextAsReadOnlyContext() throws Exception {
        File root = temporaryFolder.newFolder("office-project");
        File xls = new File(root, "report.xls");
        File xlsx = new File(root, "report.xlsx");
        File ppt = new File(root, "briefing.ppt");
        File pptx = new File(root, "briefing.pptx");
        writeWorkbook(xls, false, "legacy spreadsheet");
        writeWorkbook(xlsx, true, "modern spreadsheet");
        writePresentation(ppt, false, "legacy presentation");
        writePresentation(pptx, true, "modern presentation");

        List<SelectedFile> selectedFiles = new FileContextReader(root, 10000L, 10000L)
                .readSelectedFiles(Arrays.asList(
                        new FileNode(xls, "report.xls", false),
                        new FileNode(xlsx, "report.xlsx", false),
                        new FileNode(ppt, "briefing.ppt", false),
                        new FileNode(pptx, "briefing.pptx", false)));

        assertEquals(4, selectedFiles.size());
        assertTrue(selectedFiles.get(0).getContent().contains("legacy spreadsheet"));
        assertTrue(selectedFiles.get(1).getContent().contains("modern spreadsheet"));
        assertTrue(selectedFiles.get(2).getContent().contains("legacy presentation"));
        assertTrue(selectedFiles.get(3).getContent().contains("modern presentation"));
        for (SelectedFile selectedFile : selectedFiles) {
            assertTrue(selectedFile.isReadOnlyContext());
        }
    }

    @Test
    public void recognizesAllRequestedOfficeFileTypesAsReadOnlyContext() throws Exception {
        File root = temporaryFolder.newFolder("office-type-project");
        for (String extension : Arrays.asList(".doc", ".docx", ".xls", ".xlsx", ".ppt", ".pptx")) {
            File file = new File(root, "attachment" + extension);
            assertTrue(file.createNewFile());
            assertTrue(ProjectFileTypes.isSupportedContextFile(file));
            assertTrue(ProjectFileTypes.isReadOnlyContextFile(file));
        }
    }

    private void writeDocx(File file, String text) throws Exception {
        ZipOutputStream outputStream = new ZipOutputStream(Files.newOutputStream(file.toPath()));
        try {
            outputStream.putNextEntry(new ZipEntry("word/document.xml"));
            String xml = "<w:document><w:body><w:p><w:r><w:t>" + text + "</w:t></w:r></w:p></w:body></w:document>";
            outputStream.write(xml.getBytes(StandardCharsets.UTF_8));
            outputStream.closeEntry();
        } finally {
            outputStream.close();
        }
    }

    private void writePdf(File file, String text) throws Exception {
        PDDocument document = new PDDocument();
        try {
            PDPage page = new PDPage();
            document.addPage(page);
            PDPageContentStream contentStream = new PDPageContentStream(document, page);
            try {
                contentStream.beginText();
                contentStream.setFont(PDType1Font.HELVETICA, 12);
                contentStream.newLineAtOffset(50, 700);
                contentStream.showText(text);
                contentStream.endText();
            } finally {
                contentStream.close();
            }
            document.save(file);
        } finally {
            document.close();
        }
    }

    private void writeWorkbook(File file, boolean modernFormat, String text) throws Exception {
        org.apache.poi.ss.usermodel.Workbook workbook = modernFormat ? new XSSFWorkbook() : new HSSFWorkbook();
        try {
            Sheet sheet = workbook.createSheet("Summary");
            Row row = sheet.createRow(0);
            row.createCell(0).setCellValue(text);
            java.io.FileOutputStream output = new java.io.FileOutputStream(file);
            try {
                workbook.write(output);
            } finally {
                output.close();
            }
        } finally {
            workbook.close();
        }
    }

    private void writePresentation(File file, boolean modernFormat, String text) throws Exception {
        if (modernFormat) {
            XMLSlideShow slideShow = new XMLSlideShow();
            try {
                XSLFSlide slide = slideShow.createSlide();
                XSLFTextBox textBox = slide.createTextBox();
                textBox.setText(text);
                java.io.FileOutputStream output = new java.io.FileOutputStream(file);
                try {
                    slideShow.write(output);
                } finally {
                    output.close();
                }
            } finally {
                slideShow.close();
            }
            return;
        }

        HSLFSlideShow slideShow = new HSLFSlideShow();
        try {
            HSLFSlide slide = slideShow.createSlide();
            HSLFTextBox textBox = new HSLFTextBox();
            textBox.setText(text);
            slide.addShape(textBox);
            java.io.FileOutputStream output = new java.io.FileOutputStream(file);
            try {
                slideShow.write(output);
            } finally {
                output.close();
            }
        } finally {
            slideShow.close();
        }
    }
}
