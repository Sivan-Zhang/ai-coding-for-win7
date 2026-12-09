package com.company.aicoding.extension;

import com.company.aicoding.agent.AgentAction;
import com.company.aicoding.project.ProjectPaths;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

public final class SkillDraft {
    public static final String TOOL = "skillCreate";
    public static final String HELP = "创建可导入的 Skill 草稿。仅在用户明确要求制作 Skill 时调用。"
            + "query=小写英文编号（可含数字和连字符），message=一句话说明用途和触发场景，input=Markdown操作说明。"
            + "说明应包含适用输入、必要步骤、交付格式与检查项。工具生成 <编号>/SKILL.md，不安装、不启用。";

    private SkillDraft() {}

    public static boolean isCreationRequest(String text) {
        return text != null && text.matches("(?is).*(?:制作|创建|生成|编写|新建|做一个|做个|create|write|build).*?(?:skill|技能).*");
    }

    public static void exportTemplate(Path destination) throws IOException {
        try (InputStream template = SkillDraft.class.getResourceAsStream("/skill-template/SKILL.md")) {
            if (template == null) throw new IOException("内置 Skill 模板缺失。");
            Files.copy(template, destination);
        }
    }

    public static String relativePath(AgentAction action) throws IOException {
        String id = action.getQuery() == null ? "" : action.getQuery().trim();
        if (!id.matches("[a-z0-9]+(?:-[a-z0-9]+)*") || id.length() > 64 || id.startsWith("builtin-")) {
            throw new IOException("Skill 编号须为 1–64 位小写英文字母、数字和连字符，且不能用 builtin- 前缀。");
        }
        return ProjectPaths.normalizeSafeRelativeFilePath(null, id + "/SKILL.md");
    }

    public static String create(File root, AgentAction action) throws IOException {
        String path = relativePath(action);
        String description = action.getMessage() == null ? "" : action.getMessage().trim();
        String body = action.getInput() == null ? "" : action.getInput().trim();
        if (description.isEmpty() || description.length() > 240 || description.matches("(?s).*[\\r\\n].*")) {
            throw new IOException("请填写一行 1–240 字的 Skill 用途说明。");
        }
        if (body.isEmpty() || body.length() > 12000 || body.startsWith("---")) {
            throw new IOException("请提供 1–12,000 字的 Markdown 正文；名称与描述由工具生成。");
        }
        String id = path.substring(0, path.indexOf('/'));
        String quotedDescription = new ObjectMapper().writeValueAsString(description);
        byte[] bytes = ("---\nname: " + id + "\ndescription: " + quotedDescription
                + "\n---\n\n" + body + "\n").getBytes(StandardCharsets.UTF_8);
        Path base = root.getCanonicalFile().toPath();
        Path directory = base.resolve(id);
        Path file = base.resolve(path);
        try {
            Files.createDirectory(directory);
        } catch (java.nio.file.FileAlreadyExistsException exists) {
            throw new IOException("已存在同名目录 " + id + "，请换一个 Skill 编号。");
        }
        Path staging = null;
        try {
            staging = Files.createTempFile(directory, ".skill-", ".tmp");
            Files.write(staging, bytes, StandardOpenOption.TRUNCATE_EXISTING);
            Files.move(staging, file);
        } finally {
            if (staging != null) Files.deleteIfExists(staging);
            if (!Files.exists(file)) Files.deleteIfExists(directory);
        }
        return "Skill 草稿已保存：" + path + "。审核内容后，可通过技能与工具的导入功能启用。";
    }
}
