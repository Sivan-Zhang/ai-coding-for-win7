package com.company.aicoding.project;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TesseractOcrEngineTest {
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void reportsUnavailableWhenNoExecutableCanBeFound() throws Exception {
        File image = temporaryFolder.newFile("screen.png");
        Files.write(image.toPath(), new byte[]{1, 2, 3});
        File missing = new File(temporaryFolder.getRoot(), "missing/tesseract.exe");

        OcrResult result = new TesseractOcrEngine(Arrays.asList(missing.getPath()), "eng")
                .recognize(image);

        assertFalse(result.isSuccessful());
        assertFalse(result.isAvailable());
        assertTrue(result.getMessage().contains("not found"));
    }
}
