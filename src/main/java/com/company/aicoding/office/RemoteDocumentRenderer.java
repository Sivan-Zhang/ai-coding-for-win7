package com.company.aicoding.office;
import okhttp3.*;import java.io.*;import java.nio.file.*;import java.nio.charset.StandardCharsets;import java.security.*;import java.util.concurrent.TimeUnit;
/** Optional Gotenberg adapter; no upload until a user enables the configured server. */
public final class RemoteDocumentRenderer {
 private RemoteDocumentRenderer(){}
 public static String normalize(String value)throws IOException{HttpUrl url=HttpUrl.parse(value);if(url==null||!url.username().isEmpty()||!url.password().isEmpty()||url.query()!=null||url.fragment()!=null)throw new IOException("请输入不含密码、查询参数的HTTP/HTTPS服务地址");return url.toString().replaceAll("/+$","");}
 public static String render(File root,File file,String base)throws IOException{
  base=normalize(base);if(file.length()>100L*1024*1024)throw new IOException("服务端预览暂支持100MB以内文档");
  String key;try{MessageDigest sha=MessageDigest.getInstance("SHA-256");byte[] digest=sha.digest((OfficeEditSession.hash(file)+base).getBytes(StandardCharsets.UTF_8));StringBuilder b=new StringBuilder();for(byte n:digest)b.append(String.format("%02x",n&255));key=b.toString();}catch(NoSuchAlgorithmException e){throw new IOException(e);}
  Path cache=root.toPath().toAbsolutePath().normalize().resolve(".codewise-office-preview").resolve("remote-"+key);if(Files.isSymbolicLink(cache)||Files.isSymbolicLink(cache.getParent()))throw new IOException("预览缓存路径异常");Files.createDirectories(cache);Path pdf=cache.resolve("preview.pdf");if(Files.isRegularFile(pdf)&&Files.size(pdf)>5)return result(root,pdf);
  MultipartBody body=new MultipartBody.Builder().setType(MultipartBody.FORM).addFormDataPart("files",file.getName(),RequestBody.create(MediaType.parse("application/octet-stream"),file)).build();
  OkHttpClient client=new OkHttpClient.Builder().connectTimeout(5,TimeUnit.SECONDS).readTimeout(120,TimeUnit.SECONDS).callTimeout(150,TimeUnit.SECONDS).followRedirects(false).followSslRedirects(false).build();Path temporary=Files.createTempFile(cache,"convert-",".part");
  try{try(Response response=client.newCall(new Request.Builder().url(base+"/forms/libreoffice/convert").post(body).build()).execute()){
   if(!response.isSuccessful()||response.body()==null)throw new IOException("服务器转换失败，HTTP "+response.code()+"；请检查Gotenberg地址、服务日志和文档格式");
   try(InputStream in=response.body().byteStream();OutputStream out=Files.newOutputStream(temporary)){byte[] buffer=new byte[65536];long count=0;int n;while((n=in.read(buffer))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("转换已取消");count+=n;if(count>100L*1024*1024)throw new IOException("服务器返回文件过大");out.write(buffer,0,n);}}
  }try(InputStream in=Files.newInputStream(temporary)){byte[] header=new byte[5];if(in.read(header)!=5||!"%PDF-".equals(new String(header,StandardCharsets.US_ASCII)))throw new IOException("服务器未返回有效PDF，请检查服务地址");}Files.move(temporary,pdf,StandardCopyOption.REPLACE_EXISTING);return result(root,pdf);}finally{Files.deleteIfExists(temporary);}
 }
 private static String result(File root,Path pdf)throws IOException{return "PDF预览已生成："+root.getCanonicalFile().toPath().relativize(pdf.toFile().getCanonicalFile().toPath());}
}
