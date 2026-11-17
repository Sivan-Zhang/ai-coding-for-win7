package com.company.aicoding.ui;
import com.sun.jna.platform.win32.*;import com.sun.jna.platform.win32.WinDef.*;
import java.awt.*;import java.awt.event.*;import javax.swing.*;
public final class ScreenshotHotkey {
 private static volatile Runnable action;private static volatile int threadId;private static volatile Thread worker;private static volatile String state="全局快捷键将在程序启动时启用";
 private static volatile boolean enabled;private static volatile int key,modifiers;
 private static void refresh(){enabled=ScreenshotShortcuts.enabled();key=ScreenshotShortcuts.key();modifiers=ScreenshotShortcuts.modifiers();}
 private static final int ID=0x4347,RELOAD=0x8001;
 private ScreenshotHotkey(){}
 public static synchronized void initialize(Runnable capture){if(action!=null)return;action=capture;refresh();
  KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(e->{if(!recording()&&e.getID()==KeyEvent.KEY_PRESSED&&enabled&&e.getKeyCode()==key&&(e.getModifiersEx()&0x3C0)==modifiers){captureNow();return true;}return false;});
  if(!System.getProperty("os.name","").toLowerCase().contains("win")){state="当前系统支持应用内快捷键";return;}
  worker=new Thread(()->{try{threadId=Kernel32.INSTANCE.GetCurrentThreadId();WinUser.MSG msg=new WinUser.MSG();User32.INSTANCE.PeekMessage(msg,null,0,0,0);register();while(User32.INSTANCE.GetMessage(msg,null,0,0)>0){if(msg.message==0x0312&&msg.wParam.intValue()==ID&&enabled)captureNow();else if(msg.message==RELOAD)register();}}catch(Throwable e){state="全局快捷键暂不可用，可使用截图菜单";}finally{try{User32.INSTANCE.UnregisterHotKey(null,ID);}catch(Throwable ignored){}threadId=0;}},"screenshot-hotkey");worker.setDaemon(true);worker.start();Runtime.getRuntime().addShutdownHook(new Thread(ScreenshotHotkey::close,"screenshot-hotkey-close"));
 }
 private static void register(){User32.INSTANCE.UnregisterHotKey(null,ID);if(!ScreenshotShortcuts.enabled()){state="截图快捷键已关闭";return;}int m=ScreenshotShortcuts.modifiers(),nativeMask=0x4000;if((m&InputEvent.ALT_DOWN_MASK)!=0)nativeMask|=1;if((m&InputEvent.CTRL_DOWN_MASK)!=0)nativeMask|=2;if((m&InputEvent.SHIFT_DOWN_MASK)!=0)nativeMask|=4;if((m&InputEvent.META_DOWN_MASK)!=0)nativeMask|=8;
  boolean ok=User32.INSTANCE.RegisterHotKey(null,ID,nativeMask,ScreenshotShortcuts.key());state=ok?"已启用全局截图："+ScreenshotShortcuts.label(ScreenshotShortcuts.key(),m):"快捷键被其他程序占用，可更换组合键或使用截图菜单";
 }
 public static String status(){return state;}
 public static void reload(){refresh();int id=threadId;if(id!=0)User32.INSTANCE.PostThreadMessage(id,RELOAD,new WPARAM(0),new LPARAM(0));}
 private static boolean recording(){Component focus=KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();return focus instanceof JComponent&&Boolean.TRUE.equals(((JComponent)focus).getClientProperty("recordingScreenshotShortcut"));}
 public static void captureNow(){if(recording())return;Runnable capture=action;if(capture!=null)SwingUtilities.invokeLater(capture);}
 public static synchronized void close(){int id=threadId;if(id!=0)User32.INSTANCE.PostThreadMessage(id,0x0012,new WPARAM(0),new LPARAM(0));}
}
