package com.company.aicoding.project;

public final class OcrResult {
    private final boolean successful;
    private final boolean available;
    private final String text;
    private final String engine;
    private final String language;
    private final String message;

    private OcrResult(boolean successful, boolean available, String text, String engine,
                      String language, String message) {
        this.successful = successful;
        this.available = available;
        this.text = text == null ? "" : text;
        this.engine = engine == null ? "" : engine;
        this.language = language == null ? "" : language;
        this.message = message == null ? "" : message;
    }

    public static OcrResult success(String text, String engine, String language) {
        return new OcrResult(true, true, text, engine, language, "");
    }

    public static OcrResult unavailable(String message) {
        return new OcrResult(false, false, "", "", "", message);
    }

    public static OcrResult failure(String message) {
        return new OcrResult(false, true, "", "tesseract", "", message);
    }

    public boolean isSuccessful() {
        return successful;
    }

    public boolean isAvailable() {
        return available;
    }

    public String getText() {
        return text;
    }

    public String getEngine() {
        return engine;
    }

    public String getLanguage() {
        return language;
    }

    public String getMessage() {
        return message;
    }
}
