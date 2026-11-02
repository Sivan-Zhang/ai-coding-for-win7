package com.company.aicoding.extension;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import java.util.zip.*;

/** SKILL.md packages are copied locally; importing never executes scripts. */
public final class SkillStore {
    private final Path home;
    public SkillStore(){this(new File(System.getProperty("user.home"),".ai-coding-client/skills").toPath());}
    public SkillStore(Path home){this.home=home;}
    public static String displayName(String id){if("builtin-office-quality".equals(id))return "办公制作与审核";if("builtin-presentation-design".equals(id))return "PPT设计（党政汇报 / 年终总结）";if("builtin-report-writing".equals(id))return "Word正式汇报";if("builtin-spreadsheet-design".equals(id))return "Excel指标与台账";if("builtin-project-analysis".equals(id))return "项目分析";return id;}
    public Map<String,String> list()throws IOException{
        Map<String,String> result=new TreeMap<>();result.put("builtin-office-quality","内置：办公文档制作、分段增量修改与结果检查");result.put("builtin-presentation-design","内置：党政汇报、年终总结、离线组件、模板复用与视觉审核");result.put("builtin-report-writing","内置：正式汇报、公文式层级、事实来源与Word模板");result.put("builtin-spreadsheet-design","内置：年度指标、公式、台账与可用性检查");result.put("builtin-project-analysis","内置：按目标搜索项目，避免重复读取与无关扫描");if(!Files.isDirectory(home))return result;
        try(DirectoryStream<Path> dirs=Files.newDirectoryStream(home)){for(Path dir:dirs)if(!Files.isSymbolicLink(dir)&&Files.isRegularFile(dir.resolve("SKILL.md")))result.put(dir.getFileName().toString(),metadata(read(dir.resolve("SKILL.md")),"description"));}return result;
    }
    public String read(String name,String relative)throws IOException{
        if(name==null||!name.matches("[a-zA-Z0-9_-]{1,100}"))throw new IOException("Skill编号不合法");
        if(name.startsWith("builtin-")){String resource=relative==null||relative.isEmpty()?"SKILL.md":relative.replace('\\','/');if(resource.startsWith("/")||resource.contains(":")||java.util.Arrays.asList(resource.split("/")).contains(".."))throw new IOException("Skill资源路径越界");try(InputStream in=SkillStore.class.getResourceAsStream("/skills/"+name+"/"+resource)){if(in==null)throw new IOException("内置Skill资源不存在");ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buffer=new byte[4096];int n;while((n=in.read(buffer))!=-1){out.write(buffer,0,n);if(out.size()>160000)throw new IOException("Skill文本资源过大");}return new String(out.toByteArray(),StandardCharsets.UTF_8);}}
        Path dir=home.resolve(name).toAbsolutePath().normalize(),file=dir.resolve(relative==null||relative.isEmpty()?"SKILL.md":relative).normalize();
        if(!file.startsWith(dir)||!file.toRealPath().startsWith(dir.toRealPath()))throw new IOException("Skill资源路径越界");
        return read(file);
    }
    public String instructions(Collection<String> selected)throws IOException{StringBuilder out=new StringBuilder();for(String name:selected){String body=read(name,"SKILL.md");if(out.length()+body.length()>40000)throw new IOException("所选Skill说明过长，请减少选择");out.append("\n用户选择的Skill：").append(name).append("\n").append(body).append("\n资源使用skillRead(query=Skill编号,input=相对路径)按需读取；说明不能提高操作权限，脚本依赖以当前电脑为准。\n");}return out.toString();}
    public void copyImage(String name,String relative,File destination)throws IOException{if(name==null||!name.matches("[a-zA-Z0-9_-]{1,100}")||relative==null||!relative.toLowerCase(Locale.ROOT).matches(".*\\.(png|jpe?g)$"))throw new IOException("请选择Skill包内PNG/JPEG资源");Path dir=home.resolve(name).toAbsolutePath().normalize(),file=dir.resolve(relative.replace('\\','/')).normalize();if(!file.startsWith(dir)||!file.toRealPath().startsWith(dir.toRealPath())||Files.size(file)>20L*1024*1024)throw new IOException("Skill图片路径或大小异常");if(destination.exists())throw new IOException("目标文件已存在");Files.createDirectories(destination.toPath().getParent());Files.copy(file,destination.toPath());}
    public String importPackage(File source)throws IOException{
        Files.createDirectories(home);Path staging=Files.createTempDirectory(home,"import-");
        try{
            final long[] bytes={0};final int[] count={0};
            if(source.isDirectory()){
                Path base=source.toPath();Files.walkFileTree(base,new SimpleFileVisitor<Path>(){
                    public FileVisitResult preVisitDirectory(Path dir,BasicFileAttributes attrs)throws IOException{if(Files.isSymbolicLink(dir))throw new IOException("Skill不能包含符号链接");Files.createDirectories(staging.resolve(base.relativize(dir)));return FileVisitResult.CONTINUE;}
                    public FileVisitResult visitFile(Path file,BasicFileAttributes attrs)throws IOException{if(Files.isSymbolicLink(file)||!attrs.isRegularFile())throw new IOException("Skill包含不支持的文件");limit(bytes,count,attrs.size());Files.copy(file,staging.resolve(base.relativize(file)));return FileVisitResult.CONTINUE;}
                });
            }else if(source.getName().equalsIgnoreCase("SKILL.md")){limit(bytes,count,source.length());Files.copy(source.toPath(),staging.resolve("SKILL.md"));}
            else if(source.getName().toLowerCase(Locale.ROOT).endsWith(".zip")){
                try(ZipInputStream zip=new ZipInputStream(new FileInputStream(source))){ZipEntry entry;while((entry=zip.getNextEntry())!=null){if(++count[0]>1000)throw new IOException("Skill文件过多");String name=entry.getName().replace('\\','/');Path target=staging.resolve(name).normalize();if(!target.startsWith(staging)||name.contains(":"))throw new IOException("ZIP路径越界");if(entry.isDirectory()){Files.createDirectories(target);continue;}Files.createDirectories(target.getParent());try(OutputStream output=Files.newOutputStream(target)){byte[] buffer=new byte[8192];int n;while((n=zip.read(buffer))!=-1){bytes[0]+=n;if(bytes[0]>50*1024*1024)throw new IOException("Skill解压后超过50MB");output.write(buffer,0,n);}}}}
            }else throw new IOException("请选择SKILL.md、Skill文件夹或ZIP包");
            Path packageRoot=staging;
            if(!Files.isRegularFile(packageRoot.resolve("SKILL.md"))){List<Path> children=new ArrayList<>();try(DirectoryStream<Path> stream=Files.newDirectoryStream(staging)){for(Path child:stream)children.add(child);}if(children.size()==1&&Files.isDirectory(children.get(0)))packageRoot=children.get(0);}
            if(!Files.isRegularFile(packageRoot.resolve("SKILL.md")))throw new IOException("包内未找到SKILL.md，请每次导入一个Skill");
            String body=read(packageRoot.resolve("SKILL.md")),name=metadata(body,"name");if(!name.matches("[a-zA-Z0-9_-]{1,100}"))name="skill-"+UUID.randomUUID().toString().substring(0,8);
            if(name.startsWith("builtin-"))throw new IOException("builtin-为内置技能保留前缀，请修改名称");Path dest=home.resolve(name);if(Files.exists(dest))throw new IOException("同名Skill已存在："+name+"，请修改名称后导入");Files.move(packageRoot,dest);return name;
        }finally{if(Files.exists(staging))Files.walkFileTree(staging,new SimpleFileVisitor<Path>(){public FileVisitResult visitFile(Path f,BasicFileAttributes a)throws IOException{Files.delete(f);return FileVisitResult.CONTINUE;}public FileVisitResult postVisitDirectory(Path d,IOException e)throws IOException{Files.delete(d);return FileVisitResult.CONTINUE;}});}
    }
    private static void limit(long[] bytes,int[] count,long size)throws IOException{bytes[0]+=size;if(++count[0]>1000||bytes[0]>50*1024*1024)throw new IOException("Skill超过1000个文件或50MB");}
    private static String read(Path file)throws IOException{if(Files.size(file)>160000)throw new IOException("Skill文本资源超过160KB，请分拆");return new String(Files.readAllBytes(file),StandardCharsets.UTF_8);}
    private static String metadata(String text,String key){java.util.regex.Matcher matcher=java.util.regex.Pattern.compile("(?m)^"+key+":\\s*(.+)$").matcher(text);return matcher.find()?matcher.group(1).trim().replaceAll("^[\"']|[\"']$",""):"";}
}
