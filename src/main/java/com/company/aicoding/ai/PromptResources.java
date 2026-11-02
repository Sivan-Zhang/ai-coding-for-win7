package com.company.aicoding.ai;
import java.io.*;import java.nio.charset.StandardCharsets;
/** Versioned, reviewable prompts packaged with the application. */
final class PromptResources {
 static String read(String name){try(InputStream in=PromptResources.class.getResourceAsStream("/prompts/"+name)){if(in==null)throw new IllegalStateException("Missing prompt: "+name);ByteArrayOutputStream bytes=new ByteArrayOutputStream();byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1)bytes.write(b,0,n);return new String(bytes.toByteArray(),StandardCharsets.UTF_8)+"\n";}catch(IOException ex){throw new IllegalStateException("Cannot read prompt: "+name,ex);}}
}
