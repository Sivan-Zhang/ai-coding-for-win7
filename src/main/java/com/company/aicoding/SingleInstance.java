package com.company.aicoding;

import java.io.*;
import java.net.*;
import java.nio.channels.*;
import java.nio.file.*;
import javax.swing.*;
import java.awt.Frame;

/** One desktop instance per local user, including when hidden in the tray. */
final class SingleInstance {
    private static FileChannel channel;
    private static FileLock lock;
    private static ServerSocket server;
    private static volatile JFrame window;
    private static volatile boolean pending;
    static boolean acquire() throws IOException {
        Path dir=Paths.get(System.getProperty("user.home"),".ai-coding-client");
        Files.createDirectories(dir);
        Path endpoint=dir.resolve("desktop-instance.port");
        channel=FileChannel.open(dir.resolve("desktop-instance.lock"),StandardOpenOption.CREATE,StandardOpenOption.WRITE);
        lock=channel.tryLock();
        if(lock==null){
            for(int attempt=0;attempt<30;attempt++){
                try{int port=Integer.parseInt(new String(Files.readAllBytes(endpoint),"US-ASCII").trim());
                    try(Socket socket=new Socket()){socket.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(),port),300);socket.getOutputStream().write(1);return false;}
                }catch(Exception ex){try{Thread.sleep(100);}catch(InterruptedException interrupted){Thread.currentThread().interrupt();throw new IOException("启动已中断",interrupted);}}
            }
            throw new IOException("已有东曜·灵犀正在运行，但暂时无法唤起，请稍后重试。");
        }
        server=new ServerSocket(0,8,InetAddress.getLoopbackAddress());
        Files.write(endpoint,Integer.toString(server.getLocalPort()).getBytes("US-ASCII"));
        Thread listener=new Thread(()->{while(!server.isClosed())try(Socket socket=server.accept()){socket.setSoTimeout(1000);if(socket.getInputStream().read()==1)restore();}catch(IOException ignored){}},"desktop-instance-activate");
        listener.setDaemon(true);listener.start();return true;
    }
    static void attach(JFrame frame){window=frame;if(pending)restore();}
    private static void restore(){pending=true;SwingUtilities.invokeLater(()->{JFrame frame=window;if(frame!=null){pending=false;frame.setVisible(true);frame.setExtendedState(frame.getExtendedState()&~Frame.ICONIFIED);frame.toFront();frame.requestFocus();}});}
}
