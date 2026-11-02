package com.company.aicoding.office;

import java.io.*;
import java.nio.*;
import java.nio.charset.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/** Editable source snapshot, with encoding retention, conflict checks and backups. */
public final class TextDocumentSession {
    public final File file; public final String revision,original; public final Charset charset;
    private final byte[] bom; private final String newline;
    private TextDocumentSession(File f,String hash,String text,Charset cs,byte[] prefix){file=f;revision=hash;charset=cs;bom=prefix;newline=text.contains("\r\n")?"\r\n":"\n";original=text.replace("\r\n","\n");}
    public static TextDocumentSession load(File source)throws IOException {
        File file=source.getCanonicalFile(); if(file.length()>5L*1024*1024)throw new IOException("文本超过5MB，请使用代码编辑器或外部打开");
        String hash=OfficeEditSession.hash(file);byte[] bytes=Files.readAllBytes(file.toPath());int skip=0;Charset cs=StandardCharsets.UTF_8;
        if(bytes.length>=3&&(bytes[0]&255)==239&&(bytes[1]&255)==187&&(bytes[2]&255)==191)skip=3;
        else if(bytes.length>=2&&(bytes[0]&255)==255&&(bytes[1]&255)==254){cs=StandardCharsets.UTF_16LE;skip=2;}
        else if(bytes.length>=2&&(bytes[0]&255)==254&&(bytes[1]&255)==255){cs=StandardCharsets.UTF_16BE;skip=2;}
        else if(file.getName().toLowerCase(Locale.ROOT).matches(".*\\.html?$")){
            Matcher m=Pattern.compile("(?i)<meta[^>]*charset\\s*=\\s*['\"]?([a-zA-Z0-9_-]+)").matcher(new String(bytes,0,Math.min(bytes.length,4096),StandardCharsets.ISO_8859_1));
            if(m.find())try{cs=Charset.forName(m.group(1));}catch(Exception ex){throw new IOException("HTML声明了不支持的编码："+m.group(1));}
        }
        String text;try{text=decode(bytes,skip,cs);}catch(CharacterCodingException ex){if(skip!=0||!cs.equals(StandardCharsets.UTF_8))throw new IOException("文件编码不匹配，未修改原件",ex);cs=Charset.forName("GB18030");try{text=decode(bytes,skip,cs);}catch(CharacterCodingException e){throw new IOException("无法识别文件编码，请使用外部编辑器",e);}}
        if(text.indexOf('\0')>=0)throw new IOException("文件包含二进制内容，不能作为文本编辑");
        if(!hash.equals(OfficeEditSession.hash(file)))throw new IOException("文件正在被其他程序修改，请重新打开");
        return new TextDocumentSession(file,hash,text,cs,Arrays.copyOf(bytes,skip));
    }
    private static String decode(byte[] bytes,int skip,Charset cs)throws CharacterCodingException{return cs.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes,skip,bytes.length-skip)).toString();}
    public boolean dirty(String text){return !original.equals(text);}
    public void save(File root,String text)throws IOException {
        Path base=root.getCanonicalFile().toPath(),target=file.getCanonicalFile().toPath();if(!target.startsWith(base))throw new IOException("项目外文件只读");
        ByteBuffer encoded;try{encoded=charset.newEncoder().onUnmappableCharacter(CodingErrorAction.REPORT).onMalformedInput(CodingErrorAction.REPORT).encode(CharBuffer.wrap(text.replace("\r\n","\n").replace("\n",newline)));}catch(CharacterCodingException ex){throw new IOException("新内容无法用原编码保存，请在外部编辑器转换为UTF-8",ex);}
        byte[] data=new byte[bom.length+encoded.remaining()];System.arraycopy(bom,0,data,0,bom.length);encoded.get(data,bom.length,data.length-bom.length);
        if(!revision.equals(OfficeEditSession.hash(file)))throw new IOException("文件已被模型或其他程序修改，请重新加载，避免覆盖");
        Path backup=base.resolve(".codewise-office-backups");if(Files.isSymbolicLink(backup))throw new IOException("备份目录异常");Files.createDirectories(backup);
        Path temp=Files.createTempFile(target.getParent(),".text-",".tmp");try{Files.write(temp,data);if(!revision.equals(OfficeEditSession.hash(file)))throw new IOException("保存时检测到文件变化，请重新加载");Files.copy(target,backup.resolve(UUID.randomUUID()+"-"+file.getName()));try{Files.move(temp,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException ex){Files.move(temp,target,StandardCopyOption.REPLACE_EXISTING);}}finally{Files.deleteIfExists(temp);}
    }
}
