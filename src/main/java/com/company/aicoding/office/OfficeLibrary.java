package com.company.aicoding.office;
import java.io.*;import java.nio.file.*;import java.util.*;
/** Local originals and imported templates. Originals are never edited by creation tools. */
public final class OfficeLibrary {
 public static final String PUBLIC_REPORT_ID = "public-work-report.pptx";
 private final File home;

 private File resolvePublicReport() throws IOException {
  Path directory = new File(home, "builtin-public-report-v1").toPath();
  Files.createDirectories(directory);
  Path file = directory.resolve(PUBLIC_REPORT_ID);
  synchronized (OfficeLibrary.class) {
   if (!Files.exists(file)) {
    Path staging = Files.createTempFile(directory, "template-", ".tmp");
    try (InputStream source = OfficeLibrary.class.getResourceAsStream("/office/templates/" + PUBLIC_REPORT_ID)) {
     if (source == null) throw new IOException("公开工作汇报模板未随客户端安装");
     Files.copy(source, staging, StandardCopyOption.REPLACE_EXISTING);
     Files.move(staging, file);
    } finally {
     Files.deleteIfExists(staging);
    }
   }
  }
  return file.toFile();
 }
 public OfficeLibrary(){this(new File(System.getProperty("user.home"),".ai-coding-client/office-library"));}
 public OfficeLibrary(File home){this.home=home;}
 public Map<String,String> list()throws IOException{Map<String,String> entries=new LinkedHashMap<>();entries.put(PUBLIC_REPORT_ID,"公开工作汇报：原版封面、目录、章节过渡与正文底版");entries.put("gov-work-report.pptx","党政工作汇报：封面、目录、指标、对比、流程、图文、任务、总结");entries.put("annual-review.pptx","年终总结：深蓝商务、年度回顾、成果、改进与计划");entries.put("gov-report.docx","工作汇报Word：封面、分级正文、表格、页眉页脚");entries.put("annual-metrics.xlsx","年度指标Excel：数据、汇总公式与任务台账");File imports=new File(home,"imported");if(imports.isDirectory()){File[] files=imports.listFiles();if(files!=null){Arrays.sort(files);for(File file:files)if(valid(file.getName())&&file.isFile()&&!Files.isSymbolicLink(file.toPath())&&entries.size()<80)entries.put("local:"+file.getName(),"本地导入模板："+file.getName());}}return entries;}
 public File resolve(String id)throws IOException{if(id==null)throw new IOException("缺少模板ID");if(PUBLIC_REPORT_ID.equals(id))return resolvePublicReport();if(id.startsWith("local:")){String name=id.substring(6);if(!valid(name))throw new IOException("模板ID不合法");File parent=new File(home,"imported").getCanonicalFile(),file=new File(parent,name).getCanonicalFile();if(!file.toPath().startsWith(parent.toPath())||!file.isFile()||Files.isSymbolicLink(new File(parent,name).toPath()))throw new IOException("模板不存在");return file;}
  if(!list().containsKey(id))throw new IOException("模板ID不存在，请officeTemplates列出");File builtin=new File(home,"builtin-1.8.0");synchronized(OfficeLibrary.class){if(!new File(builtin,"READY").isFile()){Files.createDirectories(builtin.toPath());OriginalOfficeTemplates.build(builtin);Files.write(new File(builtin,"READY").toPath(),new byte[]{1});}}return new File(builtin,id);
 }
 public String importTemplate(File source)throws IOException{if(!source.isFile()||!valid(source.getName())||source.length()>50L*1024*1024)throw new IOException("请选择50MB以内的pptx/potx/docx/dotx/xlsx/xltx模板");File target=new File(new File(home,"imported"),source.getName()).getCanonicalFile();Files.createDirectories(target.toPath().getParent());if(target.exists())throw new IOException("同名模板已存在，请先重命名后导入，避免覆盖");Files.copy(source.toPath(),target.toPath());return "local:"+target.getName();}
 private static boolean valid(String name){return !name.contains("/")&&!name.contains("\\")&&!name.contains(":")&&!name.startsWith(".")&&name.toLowerCase(Locale.ROOT).matches(".*\\.(pptx|potx|docx|dotx|xlsx|xltx)$");}
 public File home(){return home;}
}
