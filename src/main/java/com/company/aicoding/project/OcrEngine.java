package com.company.aicoding.project;

import java.io.File;
import java.io.IOException;

/** Extracts plain text from an image without requiring a vision-capable model. */
public interface OcrEngine {
    OcrResult recognize(File imageFile) throws IOException, InterruptedException;
}
