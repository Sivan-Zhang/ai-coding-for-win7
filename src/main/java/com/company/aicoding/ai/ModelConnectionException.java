package com.company.aicoding.ai;

import java.io.IOException;

/** Distinguishes model transport failures from database and tool network failures. */
public class ModelConnectionException extends IOException {
    public ModelConnectionException(IOException cause) {
        super("模型服务连接失败：" + cause.getMessage(), cause);
    }
}
