package com.company.aicoding.apply;

import com.company.aicoding.model.AiFileChange;
import com.company.aicoding.model.AiFileEdit;
import com.company.aicoding.model.SelectedFile;
import com.company.aicoding.project.FileContextReader;
import com.company.aicoding.project.ProjectPaths;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ChangeValidator {
    private final File projectRoot;

    public ChangeValidator(File projectRoot) {
        this.projectRoot = projectRoot;
    }

    public void bindAndValidate(List<AiFileChange> changes, List<SelectedFile> selectedFiles) throws IOException {
        if (changes == null || changes.isEmpty()) {
            throw new IOException("模型没有返回任何可应用修改。请调整需求或让自动模式先读取相关文件后再修改。");
        }
        Map<String, SelectedFile> selectedByPath = new HashMap<String, SelectedFile>();
        File canonicalRoot = projectRoot.getCanonicalFile();
        for (SelectedFile selectedFile : selectedFiles) {
            selectedByPath.put(normalize(canonicalRoot, selectedFile.getRelativePath()), selectedFile);
        }

        Set<String> returnedPaths = new HashSet<String>();
        for (AiFileChange change : changes) {
            String path = normalize(canonicalRoot, change.getPath());
            if (!returnedPaths.add(path)) {
                throw new IOException("模型返回了重复的文件路径，已拒绝：" + change.getPath());
            }
            if (!selectedByPath.containsKey(path)) {
                throw new IOException("模型返回了未选择的文件路径，已拒绝：" + change.getPath());
            }
            SelectedFile selectedFile = selectedByPath.get(path);
            if (selectedFile.isReadOnlyContext()) {
                throw new IOException("模型尝试修改只读附件，已拒绝：" + change.getPath());
            }
            File target = selectedFile.getFile().getCanonicalFile();
            FileContextReader.ensureInsideRoot(canonicalRoot, target);
            if (target.exists() && !target.isFile()) {
                throw new IOException("模型返回的目标路径不是文件：" + change.getPath());
            }
            change.setPath(path);
            change.setTargetFile(target);
            change.setOriginalContent(selectedFile.getContent());
            change.setCharsetName(selectedFile.getCharsetName());
            change.setUtf8Bom(selectedFile.hasUtf8Bom());
            change.setNewFile(!target.exists());
            if (change.getNewContent() == null && change.getEdits() != null && !change.getEdits().isEmpty()) {
                change.setNewContent(applyEdits(selectedFile.getContent(), change.getEdits(), change.getPath()));
            }
            if (change.getNewContent() == null) {
                throw new IOException("模型返回缺少 newContent 或 edits：" + change.getPath());
            }
        }
    }

    private String applyEdits(String original, List<AiFileEdit> edits, String path) throws IOException {
        String result = original == null ? "" : original;
        for (AiFileEdit edit : edits) {
            if (edit == null || edit.getOldText() == null || edit.getNewText() == null) {
                throw new IOException("模型返回了不完整的局部编辑：" + path);
            }
            String oldText = edit.getOldText();
            if (oldText.length() == 0) {
                throw new IOException("局部编辑的 oldText 不能为空：" + path);
            }
            int first = result.indexOf(oldText);
            if (first < 0) {
                throw new IOException("局部编辑找不到原文，文件可能已变化：" + path);
            }
            if (result.indexOf(oldText, first + Math.max(1, oldText.length())) >= 0) {
                throw new IOException("局部编辑原文出现多次，已拒绝模糊替换：" + path);
            }
            result = result.substring(0, first) + edit.getNewText()
                    + result.substring(first + oldText.length());
        }
        return result;
    }

    private String normalize(File canonicalRoot, String path) throws IOException {
        return ProjectPaths.normalizeSafeRelativeFilePath(canonicalRoot, path)
                .replace('\\', '/')
                .replaceFirst("^/+", "");
    }
}
