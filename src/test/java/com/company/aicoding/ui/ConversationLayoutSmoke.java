package com.company.aicoding.ui;

import com.company.aicoding.config.AppConfig;
import com.company.aicoding.session.ConversationMessage;
import javax.swing.*;
import javax.swing.text.*;
import java.awt.*;
import java.io.File;
import java.lang.reflect.*;
import java.util.List;

/** Displayable-window check: embedded ComponentViews require a native peer. */
public final class ConversationLayoutSmoke {
    static Object field(Object o,String n)throws Exception{Field f=MainFrame.class.getDeclaredField(n);f.setAccessible(true);return f.get(o);}
    public static void main(String[] args)throws Exception{
        if(!System.getProperty("user.home").contains("tmp"))throw new AssertionError("isolated home required");
        final MainFrame[] frame=new MainFrame[1];
        SwingUtilities.invokeAndWait(()->{try{
            WorkspaceTheme.install();frame[0]=new MainFrame(new AppConfig("http://localhost/v1","","test",30,.2,8192,true,1,1));
            @SuppressWarnings("unchecked") List<ConversationMessage> messages=(List<ConversationMessage>)field(frame[0],"conversationMessages");messages.clear();
            ConversationMessage message=new ConversationMessage("assistant","这是第一段。\n\n这是第二段。\n\n这是第三段。\n\n```java\npublic class Demo {\n    public int value() { return 42; }\n}\n```",1);
            message.setThinkingRequested(true);message.setThinkingContent("已完成思考");messages.add(message);
            Method update=MainFrame.class.getDeclaredMethod("updateConversationArea");update.setAccessible(true);update.invoke(frame[0]);
            ((CardLayout)field(frame[0],"cardLayout")).show((JPanel)field(frame[0],"cardPanel"),"workspace");
            frame[0].setSize(1200,850);frame[0].setVisible(true);
        }catch(Exception e){throw new RuntimeException(e);}});
        try{
            SwingUtilities.invokeAndWait(()->{try{
                ConversationTextPane pane=(ConversationTextPane)field(frame[0],"conversationArea");
                pane.dispatchEvent(new java.awt.event.MouseWheelEvent(pane,java.awt.event.MouseEvent.MOUSE_WHEEL,System.currentTimeMillis(),java.awt.event.InputEvent.CTRL_DOWN_MASK,20,20,0,false,java.awt.event.MouseWheelEvent.WHEEL_UNIT_SCROLL,3,-1));
            }catch(Exception e){throw new RuntimeException(e);}});
            SwingUtilities.invokeAndWait(()->{try{
                frame[0].validate();ConversationTextPane pane=(ConversationTextPane)field(frame[0],"conversationArea");
                boolean found=false,codeFound=false;StyledDocument doc=pane.getStyledDocument();
                for(int at=0;at<doc.getLength();at++){
                    Component c=StyleConstants.getComponent(doc.getCharacterElement(at).getAttributes());
                    if(c instanceof JButton && ((JButton)c).getText().contains("思考过程")){
                        if(!c.isShowing()||c.getWidth()<10||c.getHeight()<10)throw new AssertionError("Thinking toggle is not visible");found=true;
                    }
                    if(c instanceof MessageCodeBlock){
                        if(!c.isShowing()||c.getWidth()<100||c.getHeight()<50)throw new AssertionError("Code card is not laid out");
                        if(!((MessageCodeBlock)c).source.contains("return 42;"))throw new AssertionError("Code was lost");codeFound=true;
                    }
                }
                if(!found)throw new AssertionError("Thinking toggle absent");
                if(!codeFound)throw new AssertionError("Code card absent");
                String text=pane.getText();int gap=pane.modelToView(text.indexOf("这是第二段")).y-pane.modelToView(text.indexOf("这是第一段")).y;
                if(gap>100)throw new AssertionError("Excessive paragraph gap: "+gap);
                java.awt.image.BufferedImage image=new java.awt.image.BufferedImage(frame[0].getWidth(),frame[0].getHeight(),java.awt.image.BufferedImage.TYPE_INT_RGB);
                Graphics2D g=image.createGraphics();frame[0].printAll(g);g.dispose();javax.imageio.ImageIO.write(image,"png",new File(System.getProperty("user.home"),"visible-conversation.png"));
                System.out.println("PASS: displayable folded thinking button visible after local zoom; paragraph gap="+gap);
            }catch(Exception e){throw new RuntimeException(e);}});
        }finally{SwingUtilities.invokeAndWait(()->frame[0].dispose());}
        System.exit(0);
    }
}
