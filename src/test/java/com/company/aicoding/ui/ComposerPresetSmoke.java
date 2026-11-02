package com.company.aicoding.ui;
import com.company.aicoding.config.AppConfig;
import com.company.aicoding.office.OfficeTemplates;
import javax.swing.*;
public final class ComposerPresetSmoke {
 public static void main(String[] args)throws Exception{
  if(!System.getProperty("user.home").contains("tmp"))throw new AssertionError("isolated home required");
  SwingUtilities.invokeAndWait(()->{MainFrame frame=null;try{
   frame=new MainFrame(new AppConfig("http://127.0.0.1:1/v1","","test",10,.2,4096,true,0,0));
   JPopupMenu menu=(JPopupMenu)OfficeWorkspaceSmoke.call(frame,"buildComposerOptionsMenu",new Class<?>[]{boolean.class},false);
   JMenu presets=(JMenu)menu.getComponent(2);JCheckBoxMenuItem automatic=(JCheckBoxMenuItem)presets.getItem(0);
   automatic.doClick();automatic.doClick();if(automatic.isSelected()||!"".equals(OfficeWorkspaceSmoke.field(frame,"officeTemplate")))throw new AssertionError("Cannot deselect automatic preset");
   JMenu ppt=(JMenu)presets.getItem(2),word=(JMenu)presets.getItem(3);JCheckBoxMenuItem blue=(JCheckBoxMenuItem)ppt.getItem(0),report=(JCheckBoxMenuItem)word.getItem(0);
   blue.doClick();report.doClick();if(blue.isSelected()||!report.isSelected())throw new AssertionError("Preset exclusivity failed");
   report.doClick();OfficeWorkspaceSmoke.call(frame,"loadExtensionChoices",new Class<?>[]{});String choice=(String)OfficeWorkspaceSmoke.field(frame,"officeTemplate");if(!choice.isEmpty()||!OfficeTemplates.guidance(choice).isEmpty())throw new AssertionError("Deselection not persisted or guidance remains");
   System.out.println("PASS: automatic and concrete presets toggle off; mutually exclusive; empty choice persists without Office guidance.");
  }catch(Exception e){throw new RuntimeException(e);}finally{if(frame!=null)frame.dispose();}});System.exit(0);
 }
}
