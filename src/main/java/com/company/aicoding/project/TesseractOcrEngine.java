package com.company.aicoding.project;

import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/** Uses a bundled or system-installed Tesseract command line executable. */
public final class TesseractOcrEngine implements OcrEngine {
    private static final int TIMEOUT_SECONDS = 45;
    private static final int MAX_DIAGNOSTIC_BYTES = 4000;
    private static final int MAX_OCR_CHARS = 60000;

    private final List<String> executableCandidates;
    private final String preferredLanguage;

    public static TesseractOcrEngine createDefault() {
        Set<String> candidates = new LinkedHashSet<String>();
        addIfPresent(candidates, System.getProperty("ai.coding.ocr.tesseract"));
        addIfPresent(candidates, System.getenv("AI_CODING_OCR_TESSERACT"));
        File applicationDirectory = applicationDirectory();
        if (applicationDirectory != null) {
            candidates.add(new File(applicationDirectory, "tools/tesseract/tesseract.exe").getPath());
        }
        candidates.add(new File("tools/tesseract/tesseract.exe").getPath());
        candidates.add(new File("tesseract/tesseract.exe").getPath());
        candidates.add("tesseract.exe");
        candidates.add("tesseract");

        String language = firstNonBlank(System.getProperty("ai.coding.ocr.languages"),
                System.getenv("AI_CODING_OCR_LANGUAGES"), "chi_sim+eng");
        return new TesseractOcrEngine(new ArrayList<String>(candidates), language);
    }

    private static File applicationDirectory() {
        try {
            File location = new File(TesseractOcrEngine.class.getProtectionDomain().getCodeSource()
                    .getLocation().toURI());
            return location.isFile() ? location.getParentFile() : location;
        } catch (Exception ignored) {
            return null;
        }
    }

    TesseractOcrEngine(List<String> executableCandidates, String preferredLanguage) {
        this.executableCandidates = new ArrayList<String>(executableCandidates);
        this.preferredLanguage = preferredLanguage == null || preferredLanguage.trim().length() == 0
                ? "chi_sim+eng" : preferredLanguage.trim();
    }

    @Override
    public OcrResult recognize(File imageFile) throws IOException, InterruptedException {
        if (imageFile == null || !imageFile.isFile()) {
            return OcrResult.failure("Image file does not exist.");
        }

        String lastFailure = "";
        boolean executableStarted = false;
        for (String executable : executableCandidates) {
            if (looksLikePath(executable) && !new File(executable).isFile()) {
                continue;
            }
            for (String language : languageAttempts()) {
                Attempt attempt;
                try {
                    attempt = run(executable, imageFile, language);
                    executableStarted = true;
                } catch (IOException ex) {
                    lastFailure = compact(ex.getMessage());
                    break;
                }
                if (attempt.successful) {
                    return OcrResult.success(attempt.text, "tesseract", language);
                }
                lastFailure = attempt.message;
            }
        }

        if (!executableStarted) {
            return OcrResult.unavailable("Tesseract was not found. Put it in tools\\tesseract or add it to PATH.");
        }
        return OcrResult.failure(lastFailure.length() == 0 ? "Tesseract OCR failed." : lastFailure);
    }

    private Attempt run(String executable, File imageFile, String language)
            throws IOException, InterruptedException {
        File outputBase = File.createTempFile("ai-coding-ocr-", "");
        if (!outputBase.delete()) {
            outputBase.deleteOnExit();
        }
        File outputText = new File(outputBase.getPath() + ".txt");
        File diagnostic = File.createTempFile("ai-coding-ocr-log-", ".txt");
        try {
            ProcessBuilder builder = new ProcessBuilder(executable, imageFile.getAbsolutePath(),
                    outputBase.getAbsolutePath(), "-l", language, "--psm", "6");
            builder.redirectErrorStream(true);
            builder.redirectOutput(diagnostic);
            configureBundledTessdata(builder, executable);
            Process process = builder.start();
            boolean completed = process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!completed) {
                process.destroyForcibly();
                return Attempt.failure("Tesseract OCR timed out after " + TIMEOUT_SECONDS + " seconds.");
            }
            String log = readLimited(diagnostic, Charset.defaultCharset(), MAX_DIAGNOSTIC_BYTES).trim();
            if (process.exitValue() != 0) {
                return Attempt.failure("Tesseract exited with code " + process.exitValue()
                        + (log.length() == 0 ? "." : ": " + compact(log)));
            }
            if (!outputText.isFile()) {
                return Attempt.failure("Tesseract completed without producing OCR text.");
            }
            String text = new String(Files.readAllBytes(outputText.toPath()), StandardCharsets.UTF_8).trim();
            if (text.length() > MAX_OCR_CHARS) {
                text = text.substring(0, MAX_OCR_CHARS) + "\n... [OCR text truncated]";
            }
            return Attempt.success(text);
        } finally {
            deleteQuietly(outputText);
            deleteQuietly(outputBase);
            deleteQuietly(diagnostic);
        }
    }

    private List<String> languageAttempts() {
        List<String> languages = new ArrayList<String>();
        languages.add(preferredLanguage);
        if (!"eng".equalsIgnoreCase(preferredLanguage)) {
            languages.add("eng");
        }
        return languages;
    }

    private void configureBundledTessdata(ProcessBuilder builder, String executable) {
        File executableFile = new File(executable);
        File parent = executableFile.getAbsoluteFile().getParentFile();
        if (parent == null) {
            return;
        }
        File tessdata = new File(parent, "tessdata");
        if (tessdata.isDirectory()) {
            builder.environment().put("TESSDATA_PREFIX", tessdata.getAbsolutePath());
        }
    }

    private static String readLimited(File file, Charset charset, int maxBytes) throws IOException {
        byte[] bytes = Files.readAllBytes(file.toPath());
        int length = Math.min(bytes.length, maxBytes);
        return new String(bytes, 0, length, charset);
    }

    private static boolean looksLikePath(String executable) {
        return executable.contains("\\") || executable.contains("/") || new File(executable).isAbsolute();
    }

    private static void addIfPresent(Set<String> values, String value) {
        if (value != null && value.trim().length() > 0) {
            values.add(value.trim());
        }
    }

    private static String firstNonBlank(String first, String second, String fallback) {
        if (first != null && first.trim().length() > 0) {
            return first.trim();
        }
        if (second != null && second.trim().length() > 0) {
            return second.trim();
        }
        return fallback;
    }

    private static String compact(String value) {
        String result = value == null ? "" : value.replace('\r', ' ').replace('\n', ' ').trim();
        while (result.contains("  ")) {
            result = result.replace("  ", " ");
        }
        return result.length() > 500 ? result.substring(0, 500) + "..." : result;
    }

    private static void deleteQuietly(File file) {
        if (file != null && file.exists() && !file.delete()) {
            file.deleteOnExit();
        }
    }

    private static final class Attempt {
        private final boolean successful;
        private final String text;
        private final String message;

        private Attempt(boolean successful, String text, String message) {
            this.successful = successful;
            this.text = text;
            this.message = message;
        }

        private static Attempt success(String text) {
            return new Attempt(true, text, "");
        }

        private static Attempt failure(String message) {
            return new Attempt(false, "", message);
        }
    }
}
