package com.company.aicoding.ui;
import java.awt.*;
/** Flow controls onto additional rows when document preview narrows the composer. */
public final class WrapFlowLayout extends FlowLayout {
    public WrapFlowLayout(){super(FlowLayout.LEFT,6,3);}
    @Override public Dimension preferredLayoutSize(Container parent){synchronized(parent.getTreeLock()){
        int width=parent.getWidth();if(width<=0)return super.preferredLayoutSize(parent);Insets in=parent.getInsets();int available=Math.max(1,width-in.left-in.right-getHgap()*2),rowWidth=0,rowHeight=0,height=getVgap()*2;
        for(Component c:parent.getComponents())if(c.isVisible()){Dimension d=c.getPreferredSize();if(rowWidth>0&&rowWidth+getHgap()+d.width>available){height+=rowHeight+getVgap();rowWidth=0;rowHeight=0;}rowWidth+=d.width+(rowWidth==0?0:getHgap());rowHeight=Math.max(rowHeight,d.height);}return new Dimension(width,height+rowHeight+in.top+in.bottom);
    }}
}
