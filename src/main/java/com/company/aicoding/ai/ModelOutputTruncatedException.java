package com.company.aicoding.ai;

import java.io.IOException;

/** The service explicitly reported that generation ended at its output-token limit. */
public final class ModelOutputTruncatedException extends IOException {
    private final String finishReason;
    private final String partialContent;

    public ModelOutputTruncatedException(String finishReason) {
        this(finishReason, "");
    }

    public ModelOutputTruncatedException(String finishReason, String partialContent) {
        super("模型回答达到输出 Token 上限（finish_reason=" + finishReason + "），内容没有生成完整。"
                + "客户端会先尝试要求模型压缩重答；若仍失败，请增大“最大输出 Token”，或把复杂问题拆成几步。");
        this.finishReason = finishReason;
        this.partialContent = partialContent == null ? "" : partialContent;
    }

    public String getFinishReason() { return finishReason; }
    public String getPartialContent() { return partialContent; }
}
