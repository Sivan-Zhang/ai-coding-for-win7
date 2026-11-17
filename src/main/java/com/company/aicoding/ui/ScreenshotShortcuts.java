package com.company.aicoding.ui;
import javax.swing.*;import java.awt.event.*;import java.io.*;import java.nio.file.*;import java.util.*;
public final class ScreenshotShortcuts {
 private ScreenshotShortcuts(){}
 public static final int DEFAULT_KEY=KeyEvent.VK_A,DEFAULT_MODIFIERS=InputEvent.ALT_DOWN_MASK;
 static Path file(){return Paths.get(System.getProperty("user.home"),".ai-coding-client","shortcuts.properties");}
 static Properties load(){Properties p=new Properties();try(InputStream in=Files.newInputStream(file())){p.load(in);}catch(IOException ignored){}return p;}
 public static boolean enabled(){return Boolean.parseBoolean(load().getProperty("screenshot.enabled","true"));}
 public static int key(){try{return Integer.parseInt(load().getProperty("screenshot.key","65"));}catch(Exception e){return DEFAULT_KEY;}}
 public static int modifiers(){try{return Integer.parseInt(load().getProperty("screenshot.modifiers",String.valueOf(DEFAULT_MODIFIERS)));}catch(Exception e){return DEFAULT_MODIFIERS;}}
 public static String label(int key,int modifiers){return KeyEvent.getModifiersExText(modifiers)+"+"+KeyEvent.getKeyText(key);}
 public static String captureMode(){return load().getProperty("capture.mode","auto");}
 public static void saveCaptureMode(String mode)throws IOException{if(!java.util.Arrays.asList("auto","native","window").contains(mode))throw new IOException("截图方式无效");Properties p=load();p.setProperty("capture.mode",mode);Files.createDirectories(file().getParent());try(OutputStream out=Files.newOutputStream(file())){p.store(out,"Screenshot shortcuts");}}
 public static void save(boolean enabled,int key,int modifiers)throws IOException{
  int mask=InputEvent.CTRL_DOWN_MASK|InputEvent.ALT_DOWN_MASK|InputEvent.META_DOWN_MASK|InputEvent.SHIFT_DOWN_MASK;
  modifiers&=mask;if(key<=0||(modifiers&(InputEvent.CTRL_DOWN_MASK|InputEvent.ALT_DOWN_MASK|InputEvent.META_DOWN_MASK))==0)throw new IOException("截图快捷键需包含 Alt、Ctrl 或 Windows 键");
  Properties p=load();p.setProperty("screenshot.enabled",String.valueOf(enabled));p.setProperty("screenshot.key",String.valueOf(key));p.setProperty("screenshot.modifiers",String.valueOf(modifiers));Files.createDirectories(file().getParent());try(OutputStream out=Files.newOutputStream(file())){p.store(out,"Screenshot shortcuts");}ScreenshotHotkey.reload();
 }
}
