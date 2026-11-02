package com.company.aicoding.ui;
import com.company.aicoding.config.AppConfig;
import com.company.aicoding.account.UsageTracker;
import javax.swing.*;
import java.awt.*;
import java.io.*;
import java.lang.reflect.*;

/** Manual EDT/render check in an isolated user.home. */
public final class LoginPageSmoke {
    private static Object field(Object target,String name)throws Exception{Field f=target.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(target);}
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    private static void layout(Container c){c.doLayout();for(Component v:c.getComponents())if(v instanceof Container)layout((Container)v);}
    private static void render(JComponent panel,File target)throws Exception{layout(panel);java.awt.image.BufferedImage image=new java.awt.image.BufferedImage(panel.getWidth(),panel.getHeight(),java.awt.image.BufferedImage.TYPE_INT_RGB);Graphics2D g=image.createGraphics();panel.printAll(g);g.dispose();javax.imageio.ImageIO.write(image,"png",target);}
    public static void main(String[] args)throws Exception{
        System.setProperty("codewise.accountServer", "");
        File output=new File(System.getProperty("user.home"));check(output.getPath().contains("tmp"),"isolated home required");output.mkdirs();
        SwingUtilities.invokeAndWait(()->{try{
            WorkspaceTheme.install();AppConfig c=new AppConfig("http://localhost/v1","","test",30,.2,8192,true,1,1);
            MainFrame frame=new MainFrame(c);frame.showLoginPage();
            JPanel cards=(JPanel)field(frame,"cardPanel");cards.setSize(com.formdev.flatlaf.util.UIScale.scale(1200),com.formdev.flatlaf.util.UIScale.scale(780));
            render(cards,new File(output,"login.png"));check("login".equals(field(frame,"activeCard")),"login card not active");
            AccountPage page=(AccountPage)field(frame,"accountPage");
            ((JButton)field(page,"register")).doClick();render(cards,new File(output,"register.png"));
            ((JButton)field(page,"toLogin")).doClick();((JButton)field(page,"reset")).doClick();render(cards,new File(output,"reset.png"));
            ((JButton)field(page,"toLogin")).doClick();
            ((JButton)field(page,"guest")).doClick();check("projects".equals(field(frame,"activeCard")),"guest did not reach projects");check(UsageTracker.session().guest,"guest identity absent");
            frame.showLoginPage();((JButton)field(page,"back")).doClick();check("projects".equals(field(frame,"activeCard")),"return from account switch failed");
            check(Window.getWindows().length==1,"login created a separate window");
            AppConfig oracle=new AppConfig("http://localhost/v1","","test",30,.2,8192,true,1,1,false,"oracle.jdbc.OracleDriver","","jdbc:oracle:thin:@//127.0.0.1:1521/demo","sys","","",100,30).withDatabaseRole("SYSOPER");
            DatabaseSettingsDialog settings=new DatabaseSettingsDialog(frame,oracle);
            ((JTextField)field(settings,"driverJarField")).setText(new File("portable-payload/drivers/oracle-12c/ojdbc8-12.2.0.1.jar").getCanonicalPath());
            JComboBox<?> role=(JComboBox<?>)field(settings,"roleBox");check(role.isEnabled()&&"SYSOPER".equals(role.getSelectedItem()),"Oracle role not loaded");
            Method build=DatabaseSettingsDialog.class.getDeclaredMethod("buildConfig");build.setAccessible(true);check("SYSOPER".equals(((AppConfig)build.invoke(settings)).getDatabaseRole()),"role lost on save");
            render((JComponent)settings.getContentPane(),new File(output,"database-role.png"));settings.dispose();frame.dispose();
            System.out.println("PASS: one-frame login -> guest -> projects -> account page -> back, Oracle role loads/saves, welcome and database settings render");
        }catch(Exception e){throw new RuntimeException(e);}});System.exit(0);
    }
}
