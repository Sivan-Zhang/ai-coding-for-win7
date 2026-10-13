package com.company.aicoding.ai;

import java.io.IOException;
import java.nio.file.Path;

/** A saved prefix must not trigger a second full generation in the UI retry layer. */
public final class PartialOutputRecoveryException extends IOException {
    public PartialOutputRecoveryException(Path draft, IOException cause) {
        super("输出未完整结束，已保留片段：" + draft + "。请检查保存内容后缩小剩余任务范围。原因：" + cause.getMessage(), cause);
    }
}
