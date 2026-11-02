package com.company.aicoding.agent;

import com.company.aicoding.project.ProjectPaths;
import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;

/** Recoverable, project-local file operations. Never overwrites an existing target. */
public final class AgentFileOperations {
    private static File target(File root,String value)throws IOException{
        File base=root.getCanonicalFile();
        if(base.getParentFile()==null||base.equals(new File(System.getProperty("user.home")).getCanonicalFile()))throw new IOException("不能将磁盘根目录或用户主目录作为操作项目。");
        String relative=ProjectPaths.normalizeSafeRelativeFilePath(base,value);
        for(String part:relative.split("/"))if(Arrays.asList(".git",".svn",".codewise-operations").contains(part.toLowerCase(Locale.ROOT)))throw new IOException("禁止操作版本管理或恢复记录目录。");
        Path path=base.toPath().resolve(relative).normalize();
        for(Path p=path;p!=null&&!p.equals(base.toPath());p=p.getParent())if(Files.isSymbolicLink(p))throw new IOException("不允许通过符号链接操作文件。");
        File result=path.toFile().getCanonicalFile();
        if(result.equals(base)||!result.toPath().startsWith(base.toPath()))throw new IOException("操作目标必须位于项目内部，且不能是项目根目录。");
        return result;
    }
    public String execute(File root,AgentAction action)throws IOException{
        String kind=action.getAction();List<String> paths=action.getPaths();
        if("listFileOperations".equals(kind))return list(root,action.getQuery(),action.getStartLine());
        if("restoreFile".equals(kind))return restore(root,action.getQuery());
        if(paths==null||paths.size()!=("moveFile".equals(kind)||"copyFile".equals(kind)?2:1))throw new IOException("需要一个路径；移动/复制需要 paths=[源路径,目标路径]。");
        File source=target(root,paths.get(0));
        if("createDirectory".equals(kind)){Files.createDirectories(source.toPath());return "已创建目录："+paths.get(0);}
        if(!source.exists())throw new IOException("源路径不存在："+paths.get(0));
        String id=UUID.randomUUID().toString();File record=recordDirectory(root,id);Properties log=new Properties();
        log.setProperty("kind",kind);log.setProperty("source",paths.get(0));log.setProperty("status","planned");
        File destination="deleteFile".equals(kind)?new File(record,"payload"):target(root,paths.get(1));
        if(destination.exists())throw new IOException("目标已经存在，未覆盖："+paths.get(paths.size()-1));
        if(destination.toPath().startsWith(source.toPath()))throw new IOException("不能将目录移动或复制到自身内部。");
        log.setProperty("destination","deleteFile".equals(kind)?"payload":paths.get(1));
        save(record,log);
        if("copyFile".equals(kind)){
            Path staging=new File(record,"copy-staging").toPath();copy(source.toPath(),staging);Files.createDirectories(destination.toPath().getParent());Files.move(staging,destination.toPath());
        }else if("moveFile".equals(kind)||"deleteFile".equals(kind)){
            Files.createDirectories(destination.toPath().getParent());Files.move(source.toPath(),destination.toPath());
        }else throw new IOException("未知文件操作。");
        log.setProperty("status","completed");try{save(record,log);}catch(IOException failure){return "操作已完成："+kind+"；记录 ID="+id+"，但状态更新失败；恢复区内容仍保留，请检查磁盘权限/空间。";}
        return "操作已完成："+kind+" "+paths+"；记录 ID="+id+("deleteFile".equals(kind)?"。文件已移入项目恢复区，可用 restoreFile(query=记录ID) 恢复。":"。未覆盖任何已有目标。");
    }
    private String list(File root,String query,Integer start)throws IOException{
        File base=new File(root.getCanonicalFile(),".codewise-operations");if(!base.exists())return "尚无文件操作记录。";
        if(Files.isSymbolicLink(base.toPath())||!base.getCanonicalFile().toPath().startsWith(root.getCanonicalFile().toPath()))throw new IOException("恢复区路径异常。");
        File[] records=base.listFiles();if(records==null)return "无法列出恢复记录。";Arrays.sort(records,(a,b)->Long.compare(b.lastModified(),a.lastModified()));
        String filter=query==null?"":query.toLowerCase(Locale.ROOT);int skip=Math.max(0,start==null?0:start-1),matched=0,count=0;StringBuilder out=new StringBuilder();
        for(File record:records){if(Files.isSymbolicLink(record.toPath())||!record.isDirectory())continue;
            try{UUID.fromString(record.getName());}catch(Exception e){continue;}
            File metadata=new File(record,"operation.properties");if(Files.isSymbolicLink(metadata.toPath())||!metadata.isFile())continue;
            Properties p=new Properties();try(InputStream in=new FileInputStream(metadata)){p.load(in);}
            if(!(p.getProperty("source","")+p.getProperty("destination","")).toLowerCase(Locale.ROOT).contains(filter))continue;
            if(matched++<skip)continue;if(count++>=20)break;
            out.append("ID=").append(record.getName()).append(" | ").append(p.getProperty("kind")).append(" | ").append(p.getProperty("source")).append(" -> ").append(p.getProperty("destination")).append(" | ").append(p.getProperty("status")).append('\n');
        }
        return out+"\n每页20项；仍需查看更多时 startLine="+(skip+Math.min(count,20)+1)+"；本页为空表示无更多匹配。";
    }
    private File recordDirectory(File root,String id)throws IOException{
        File base=new File(root.getCanonicalFile(),".codewise-operations");
        if(Files.isSymbolicLink(base.toPath())||!base.getCanonicalFile().toPath().startsWith(root.getCanonicalFile().toPath()))throw new IOException("恢复区路径异常。");
        File directory=new File(base,id);if(Files.isSymbolicLink(directory.toPath())||!directory.getCanonicalFile().toPath().startsWith(base.getCanonicalFile().toPath()))throw new IOException("恢复记录路径异常。");Files.createDirectories(directory.toPath());return directory;
    }
    private String restore(File root,String id)throws IOException{
        try{if(!UUID.fromString(id).toString().equals(id))throw new Exception();}catch(Exception e){throw new IOException("恢复记录 ID 无效。");}
        File record=recordDirectory(root,id);Properties p=new Properties();try(InputStream in=new FileInputStream(new File(record,"operation.properties"))){p.load(in);}
        if(!"deleteFile".equals(p.getProperty("kind"))||!Arrays.asList("completed","planned").contains(p.getProperty("status")))throw new IOException("此记录不是可恢复的删除。");
        File destination=target(root,p.getProperty("source"));if(destination.exists())throw new IOException("原位置已被占用，未覆盖。");
        Path payload=new File(record,"payload").toPath();if(Files.isSymbolicLink(payload))throw new IOException("恢复内容路径异常。");
        Files.createDirectories(destination.toPath().getParent());Files.move(payload,destination.toPath());p.setProperty("status","restored");save(record,p);return "已恢复："+p.getProperty("source");
    }
    private void save(File directory,Properties p)throws IOException{try(OutputStream out=new FileOutputStream(new File(directory,"operation.properties"))){p.store(out,"CodeWise recoverable operation");}}
    private void copy(Path source,Path destination)throws IOException{
        final int[] count={0};final long[] bytes={0};
        Files.walkFileTree(source,new SimpleFileVisitor<Path>(){
            void check(Path p)throws IOException{if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("复制已中断，暂存保留在恢复区。");if(++count[0]>10000||Files.isSymbolicLink(p)||!p.toRealPath().startsWith(source.toRealPath()))throw new IOException("复制数量过大或包含符号链接/项目外联接；未写入目标，暂存位于恢复区。");}
            public FileVisitResult preVisitDirectory(Path p,BasicFileAttributes a)throws IOException{check(p);Files.createDirectories(destination.resolve(source.relativize(p)));return FileVisitResult.CONTINUE;}
            public FileVisitResult visitFile(Path p,BasicFileAttributes a)throws IOException{check(p);bytes[0]+=a.size();if(bytes[0]>512L*1024*1024)throw new IOException("本次复制超过512MB，目标未创建，暂存保留。");Files.copy(p,destination.resolve(source.relativize(p)));return FileVisitResult.CONTINUE;}
        });
    }
}
