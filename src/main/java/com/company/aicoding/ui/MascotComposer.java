package com.company.aicoding.ui;
import com.formdev.flatlaf.util.UIScale;import javax.swing.*;import java.awt.*;import java.awt.event.*;import java.awt.image.BufferedImage;
/** The input owns the pet state; the workspace owns its overlay, so dragging never clips to the input. */
final class MascotComposer extends JLayeredPane {
 static final int DRAG_FRAME_MILLIS=300;
 enum State{PERCHED,GRABBED,BLINK}
 private final JPanel composer;private JPanel arena;private State state=State.PERCHED;private long stateSince=System.currentTimeMillis(),nextBlink=stateSince+6500;
 private double dockX=1;private boolean pressed,moved,floatingDrag;private Point pressPoint,grabOffset;
 private final JComponent mascot=new JComponent(){
  protected void paintComponent(Graphics graphics){if(floatingDrag)return;Graphics2D g=(Graphics2D)graphics.create();try{g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);g.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION,RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY);g.setRenderingHint(RenderingHints.KEY_RENDERING,RenderingHints.VALUE_RENDER_QUALITY);BufferedImage image=currentImage();Rectangle crop=currentCrop();g.drawImage(image,0,0,getWidth(),getHeight(),crop.x,crop.y,crop.x+crop.width,crop.y+crop.height,null);}finally{g.dispose();}}
  public boolean contains(int x,int y){if(x<0||y<0||x>=getWidth()||y>=getHeight())return false;Rectangle crop=currentCrop();int xx=crop.x+Math.min(crop.width-1,(int)((long)x*crop.width/Math.max(1,getWidth()))),yy=crop.y+Math.min(crop.height-1,(int)((long)y*crop.height/Math.max(1,getHeight())));return (currentImage().getRGB(xx,yy)>>>24)>24;}
 };
 private BufferedImage lastAnimatedImage;
 private final Timer animation=new Timer(50,e->tick());
 MascotComposer(JPanel composer){this.composer=composer;setOpaque(false);add(composer,JLayeredPane.DEFAULT_LAYER);add(mascot,JLayeredPane.PALETTE_LAYER);mascot.setToolTipText("发仔");mascot.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));MouseAdapter mouse=new MouseAdapter(){
  public void mousePressed(MouseEvent e){if(e.isPopupTrigger()){popup(e);return;}if(!SwingUtilities.isLeftMouseButton(e)||arena==null)return;pressed=true;moved=false;floatingDrag=false;pressPoint=SwingUtilities.convertPoint(mascot,e.getPoint(),arena);double rx=e.getX()/(double)Math.max(1,mascot.getWidth()),ry=e.getY()/(double)Math.max(1,mascot.getHeight());setState(State.GRABBED);Dimension size=petSize();grabOffset=new Point((int)Math.round(rx*size.width),(int)Math.round(ry*size.height));movePet(pressPoint.x-grabOffset.x,pressPoint.y-grabOffset.y,size);}
  @Override public void mouseDragged(MouseEvent event) {
      if (!pressed || arena == null) return;
      Point position = SwingUtilities.convertPoint(mascot, event.getPoint(), arena);
      moved |= position.distance(pressPoint) >= UIScale.scale(4);
      if (!moved) return;
      Point screen = event.getLocationOnScreen();
      boolean outsideDock = !dockContains(screen);
      if (outsideDock) {
          MainFrame.previewMascotDrag(new Point(screen.x - grabOffset.x, screen.y - grabOffset.y), event.getWhen());
      } else if (floatingDrag) {
          DesktopMascot.cancelDragPreview();
      }
      floatingDrag = outsideDock;
      movePet(position.x - grabOffset.x, position.y - grabOffset.y, petSize());
  }

  @Override public void mouseReleased(MouseEvent event) {
      if (event.isPopupTrigger()) { popup(event); return; }
      if (!pressed) return;
      pressed = false;
      if (moved && !dockContains(event.getLocationOnScreen())) {
          if (floatingDrag) DesktopMascot.finishDragPreview(event.getWhen());
          else MainFrame.showDesktopMascot(event.getLocationOnScreen());
      } else {
          if (floatingDrag) DesktopMascot.cancelDragPreview();
          if (moved) dockX = clamp((mascot.getX() - getX())
                  / (double)Math.max(1, getWidth() - petSize(State.PERCHED).width - UIScale.scale(24)));
          setState(moved ? State.PERCHED : State.BLINK);
          nextBlink = System.currentTimeMillis() + 6500;
      }
      floatingDrag = false;
      layoutPet();
  }
  @Override public void mouseClicked(MouseEvent event) {
      if (SwingUtilities.isLeftMouseButton(event) && event.getClickCount() == 2) MainFrame.openMascotChat();
  }
 };mascot.addMouseListener(mouse);mascot.addMouseMotionListener(mouse);MascotPreferences.register(this);}
 void setPetEnabled(boolean enabled){mascot.setVisible(enabled);pressed=false;if(!enabled){animation.stop();if(state==State.GRABBED)setState(State.PERCHED);}else{if(isDisplayable())animation.start();layoutPet();}revalidate();if(getParent()!=null){getParent().revalidate();getParent().repaint();}}
 void attachPet(JPanel workspace){arena=workspace;workspace.add(mascot);workspace.setComponentZOrder(mascot,0);}
 private boolean perched(){return state!=State.GRABBED;}
 private void setState(State next){state=next;stateSince=System.currentTimeMillis();mascot.repaint();}
 private int elapsedFrame(int delay){return (int)((System.currentTimeMillis()-stateSince)/delay);}
 private BufferedImage currentImage() {
     if (state == State.GRABBED) return DesktopPetAssets.DRAG[new int[]{0, 1, 2, 1}[elapsedFrame(DRAG_FRAME_MILLIS) % 4]];
     if (state == State.BLINK) return DesktopPetAssets.PEEK_BLINK[Math.min(4, elapsedFrame(80))];
     return DesktopPetAssets.PEEK;
 }
 private Rectangle currentCrop(){return perched()?DesktopPetAssets.PEEK_BOUNDS:DesktopPetAssets.BODY_BOUNDS;}
 private Dimension petSize(){return petSize(perched()?State.PERCHED:State.GRABBED);}
 private Dimension petSize(State mode){Rectangle r=mode==State.PERCHED?DesktopPetAssets.PEEK_BOUNDS:DesktopPetAssets.BODY_BOUNDS;double scale=UIScale.scale(100)/(double)DesktopPetAssets.REFERENCE_BOUNDS.width;return new Dimension(Math.max(1,(int)Math.round(r.width*scale)),Math.max(1,(int)Math.round(r.height*scale)));}
 private static double clamp(double n){return Math.max(0,Math.min(1,n));}
 private void movePet(int x,int y,Dimension size){Container parent=mascot.getParent();if(parent==null)return;Rectangle old=mascot.getBounds();mascot.setBounds(Math.max(0,Math.min(x,Math.max(0,parent.getWidth()-size.width))),Math.max(0,Math.min(y,Math.max(0,parent.getHeight()-size.height))),size.width,size.height);parent.repaint(old.union(mascot.getBounds()).x,old.union(mascot.getBounds()).y,old.union(mascot.getBounds()).width,old.union(mascot.getBounds()).height);}
 boolean dockContains(Point screen) {
     if (!isShowing()) return false;
     Window window = SwingUtilities.getWindowAncestor(this);
     if (window instanceof Frame && ((((Frame) window).getExtendedState() & Frame.ICONIFIED) != 0)) return false;
     Point origin = getLocationOnScreen();
     int band = UIScale.scale(58);
     Rectangle dropArea = new Rectangle(origin.x, origin.y - band / 2, getWidth(), band + UIScale.scale(36));
     return dropArea.contains(screen);
 }

 void layoutPet() {
     if (!mascot.isVisible() || pressed) return;
     Dimension size = petSize();
     int x = (int)Math.round(dockX * Math.max(0, getWidth() - size.width - UIScale.scale(24)));
     int y = bandHeight() - size.height + UIScale.scale(2);
     if (arena == null) mascot.setBounds(x, Math.max(0, y), size.width, size.height);
     else movePet(getX() + x, getY() + y, size);
 }

 void returnToInput() {
     pressed = false;
     floatingDrag = false;
     setState(State.PERCHED);
     dockX = 1;
     layoutPet();
 }
 private void popup(MouseEvent e){JPopupMenu menu=new JPopupMenu();JMenuItem home=new JMenuItem("回到输入框");home.addActionListener(a->returnToInput());menu.add(home);JMenuItem desktop=new JMenuItem("显示桌面发仔");desktop.addActionListener(a->MainFrame.showDesktopMascot());menu.add(desktop);JCheckBoxMenuItem think=MainFrame.mascotThinkingMenuItem();if(think!=null)menu.add(think);menu.show(mascot,e.getX(),e.getY());}
 int bandHeight(){return UIScale.scale(58);}
 int chromeHeight(){Insets in=composer.getInsets();int height=in.top+in.bottom;BorderLayout layout=(BorderLayout)composer.getLayout();for(String side:new String[]{BorderLayout.NORTH,BorderLayout.SOUTH}){Component c=layout.getLayoutComponent(side);if(c!=null&&c.isVisible())height+=c.getPreferredSize().height;}return height;}
 public Dimension getPreferredSize(){Dimension d=composer.getPreferredSize();return new Dimension(d.width,d.height+bandHeight());}
 public Dimension getMinimumSize(){return new Dimension(0,UIScale.scale(95)+bandHeight());}
 public void doLayout(){int top=bandHeight();composer.setBounds(0,top,getWidth(),Math.max(0,getHeight()-top));layoutPet();}
 private void tick() {
     if (!mascot.isShowing()) return;
     long now = System.currentTimeMillis();
     if (state == State.BLINK && now - stateSince >= 400) {
         setState(State.PERCHED);
         nextBlink = now + 6500;
         layoutPet();
     } else if (state == State.PERCHED && now >= nextBlink) {
         setState(State.BLINK);
     }
     BufferedImage image = currentImage();
     if (image != lastAnimatedImage) {
         lastAnimatedImage = image;
         mascot.repaint();
     }
 }
 public void addNotify(){super.addNotify();if(MascotPreferences.docked())animation.start();}
 public void removeNotify(){animation.stop();if(floatingDrag)DesktopMascot.cancelDragPreview();floatingDrag=false;pressed=false;if(state==State.GRABBED)setState(State.PERCHED);super.removeNotify();}
}
