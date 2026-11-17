package com.company.aicoding.ui;

import java.awt.*;
import com.formdev.flatlaf.util.UIScale;

/** Three groups on wide screens; mode navigation moves below tools on narrow screens. */
final class AdaptiveHeaderLayout implements LayoutManager {
    private Component left, center, right;
    public void addLayoutComponent(String constraint, Component component) {
        if (BorderLayout.WEST.equals(constraint)) left=component;
        else if (BorderLayout.EAST.equals(constraint)) right=component;
        else center=component;
    }
    public void removeLayoutComponent(Component component) {
        if(left==component)left=null;if(center==component)center=null;if(right==component)right=null;
    }
    private Dimension size(Component c){return c==null||!c.isVisible()?new Dimension():c.getPreferredSize();}
    private int gap(){return UIScale.scale(12);}
    public Dimension preferredLayoutSize(Container parent) {
        Insets in=parent.getInsets();Dimension l=size(left),c=size(center),r=size(right);
        int width=l.width+c.width+r.width+gap()*2;
        int available=parent.getWidth()-in.left-in.right;
        boolean stacked=available>0&&available<width;
        int height=stacked?Math.max(l.height,r.height)+gap()+c.height:Math.max(c.height,Math.max(l.height,r.height));
        return new Dimension(width+in.left+in.right,height+in.top+in.bottom);
    }
    public Dimension minimumLayoutSize(Container parent){return preferredLayoutSize(parent);}
    public void layoutContainer(Container parent) {
        Insets in=parent.getInsets();int width=parent.getWidth()-in.left-in.right;
        Dimension l=size(left),c=size(center),r=size(right);
        boolean stacked=width<l.width+c.width+r.width+gap()*2;
        int firstHeight=stacked?Math.max(l.height,r.height):Math.max(c.height,Math.max(l.height,r.height));
        if(left!=null)left.setBounds(in.left,in.top+(firstHeight-l.height)/2,l.width,l.height);
        if(right!=null)right.setBounds(in.left+width-r.width,in.top+(firstHeight-r.height)/2,r.width,r.height);
        if(center!=null){int start=stacked?in.left:in.left+l.width+gap();int room=stacked?width:width-l.width-r.width-gap()*2;
            center.setBounds(start,in.top+(stacked?firstHeight+gap():(firstHeight-c.height)/2),Math.max(0,room),c.height);}
    }
}
