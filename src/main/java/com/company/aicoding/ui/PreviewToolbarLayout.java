package com.company.aicoding.ui;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
/** Equal-height rows: toolbar controls never flow over the page navigator. */
final class PreviewToolbarLayout implements LayoutManager {
 private List<Component> visible(Container p){List<Component> result=new ArrayList<>();for(Component c:p.getComponents())if(c.isVisible())result.add(c);return result;}
 private int cellWidth(Container p){int w=120;for(Component c:visible(p))w=Math.max(w,c.getPreferredSize().width);return w;}
 private int cellHeight(Container p){int h=0;for(Component c:visible(p))h=Math.max(h,c.getPreferredSize().height);return h;}
 private int columns(Container p){int w=p.getWidth();if(w<=0&&p.getParent()!=null)w=p.getParent().getWidth();return Math.max(1,Math.min(4,(w+6)/(cellWidth(p)+6)));}
 public Dimension preferredLayoutSize(Container p){synchronized(p.getTreeLock()){int cols=columns(p),rows=(visible(p).size()+cols-1)/cols;Insets in=p.getInsets();return new Dimension(cellWidth(p)*cols+6*(cols-1)+in.left+in.right,rows*cellHeight(p)+Math.max(0,rows-1)*6+in.top+in.bottom);}}
 public Dimension minimumLayoutSize(Container p){return new Dimension(0,preferredLayoutSize(p).height);}
 public void layoutContainer(Container p){synchronized(p.getTreeLock()){List<Component> items=visible(p);Insets in=p.getInsets();int cols=columns(p),w=Math.max(0,(p.getWidth()-in.left-in.right-6*(cols-1))/cols),h=cellHeight(p);for(int i=0;i<items.size();i++)items.get(i).setBounds(in.left+(i%cols)*(w+6),in.top+(i/cols)*(h+6),w,h);}}
 public void addLayoutComponent(String name,Component c){}public void removeLayoutComponent(Component c){}
}
