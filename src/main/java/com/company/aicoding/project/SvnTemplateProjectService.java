package com.company.aicoding.project;

import org.tmatesoft.svn.core.SVNDepth;
import org.tmatesoft.svn.core.SVNException;
import org.tmatesoft.svn.core.SVNURL;
import org.tmatesoft.svn.core.internal.io.dav.DAVRepositoryFactory;
import org.tmatesoft.svn.core.wc.SVNClientManager;
import org.tmatesoft.svn.core.wc.SVNRevision;
import org.tmatesoft.svn.core.wc.SVNUpdateClient;

import java.io.File;
import java.io.IOException;

/** Exports an SVN template with the bundled Java client, leaving no .svn metadata behind. */
public final class SvnTemplateProjectService {
    public File exportTemplate(File parentDirectory, String projectName, String templateUrl) throws Exception {
        if (parentDirectory == null || !parentDirectory.isDirectory()) {
            throw new IOException("项目所在文件夹不可用。");
        }
        String name = projectName == null ? "" : projectName.trim();
        if (name.length() == 0 || name.indexOf('/') >= 0 || name.indexOf('\\') >= 0 || ".".equals(name) || "..".equals(name)) {
            throw new IOException("项目名称不能为空，也不能包含路径分隔符。");
        }
        String url = templateUrl == null ? "" : templateUrl.trim();
        if (url.length() == 0) {
            throw new IOException("请在“数字东安模板”下方填写 SVN 地址。");
        }
        File parent = parentDirectory.getCanonicalFile();
        File target = new File(parent, name).getCanonicalFile();
        FileContextReader.ensureInsideRoot(parent, target);
        if (target.exists()) {
            throw new IOException("项目文件夹已存在：" + name);
        }
        DAVRepositoryFactory.setup();
        SVNClientManager manager = SVNClientManager.newInstance();
        try {
            SVNUpdateClient client = manager.getUpdateClient();
            // Export is intentionally used instead of checkout: it creates a clean folder
            // and never creates a working-copy .svn directory.
            client.doExport(SVNURL.parseURIEncoded(url), target, SVNRevision.HEAD, SVNRevision.HEAD,
                    null, false, SVNDepth.INFINITY);
        } catch (SVNException e) {
            throw new IOException("数字东安模板下载失败：\n" + readableMessage(e), e);
        } finally {
            manager.dispose();
        }
        if (!target.isDirectory()) {
            throw new IOException("模板下载已结束，但未生成项目目录。");
        }
        return target;
    }

    private String readableMessage(SVNException exception) {
        String message = exception.getMessage();
        return message == null || message.trim().length() == 0 ? "SVN 服务未返回具体错误。" : message.trim();
    }
}
