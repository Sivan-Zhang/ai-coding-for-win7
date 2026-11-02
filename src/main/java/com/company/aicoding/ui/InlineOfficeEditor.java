package com.company.aicoding.ui;

import com.company.aicoding.office.OfficeEditSession;
import javax.swing.*;
import javax.swing.event.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.function.Function;

/** Edits existing document objects, never reconstructs a document from HTML. */
final class InlineOfficeEditor {
    private static void undo(JTextArea text){javax.swing.undo.UndoManager history=new javax.swing.undo.UndoManager();text.getDocument().addUndoableEditListener(history);text.getInputMap().put(KeyStroke.getKeyStroke("control Z"),"documentUndo");text.getInputMap().put(KeyStroke.getKeyStroke("control Y"),"documentRedo");text.getActionMap().put("documentUndo",new AbstractAction(){public void actionPerformed(ActionEvent e){if(history.canUndo())history.undo();}});text.getActionMap().put("documentRedo",new AbstractAction(){public void actionPerformed(ActionEvent e){if(history.canRedo())history.redo();}});}
    static JComponent word(OfficeEditSession session,Runnable changed,Function<OfficeEditSession.Grid,JComponent> table){
        JPanel paper=new JPanel();paper.setLayout(new BoxLayout(paper,BoxLayout.Y_AXIS));paper.setBackground(Color.WHITE);paper.setBorder(BorderFactory.createEmptyBorder(24,26,40,26));
        JScrollPane scroll=new JScrollPane(paper);scroll.setBorder(BorderFactory.createEmptyBorder());
        JPanel result=new JPanel(new BorderLayout());JPanel nav=new JPanel(new FlowLayout(FlowLayout.LEFT));JComboBox<String> sections=new JComboBox<>();int count=Math.max(1,(session.wordBlocks.size()+79)/80);for(int i=0;i<count;i++)sections.addItem("内容段 "+(i*80+1)+"–"+Math.min(session.wordBlocks.size(),(i+1)*80));nav.add(new JLabel("直接点击正文修改"));if(count>1)nav.add(sections);result.add(nav,BorderLayout.NORTH);result.add(scroll);
        Runnable show=()->{paper.removeAll();int start=sections.getSelectedIndex()*80;for(int b=start;b<Math.min(session.wordBlocks.size(),start+80);b++){int[] block=session.wordBlocks.get(b);OfficeEditSession.Grid grid=null;for(OfficeEditSession.Grid item:session.grids)if((block[0]==0&&item.kind.equals("word"))||(block[0]==1&&item.kind.equals("table")&&item.objectIndex==block[1])){grid=item;break;}if(grid==null)continue;
            if(block[0]==1){JComponent cells=table.apply(grid);cells.setPreferredSize(new Dimension(500,Math.min(350,Math.max(95,grid.values.length*32+32))));cells.setMaximumSize(new Dimension(Integer.MAX_VALUE,350));paper.add(cells);paper.add(Box.createVerticalStrut(12));continue;}
            if(block[1]>=grid.values.length)continue;final OfficeEditSession.Grid target=grid;final int row=block[1];String style=String.valueOf(grid.values[row][1]);int size=style.toLowerCase(Locale.ROOT).matches(".*(heading|标题).*1.*")?25:style.toLowerCase(Locale.ROOT).matches(".*(heading|标题).*")?20:16;
            JTextArea text=new JTextArea(String.valueOf(grid.values[row][2]));text.putClientProperty("codewise.wordRow",row);text.setFont(UIManager.getFont("TextArea.font").deriveFont(size>16?Font.BOLD:Font.PLAIN,(float)com.formdev.flatlaf.util.UIScale.scale(size)));text.setLineWrap(true);text.setWrapStyleWord(true);text.setForeground(new Color(36,50,71));text.setBackground(Color.WHITE);text.setBorder(BorderFactory.createEmptyBorder(7,5,7,5));text.setRows(Math.max(1,Math.min(30,1+text.getText().length()/55)));text.setMaximumSize(new Dimension(Integer.MAX_VALUE,text.getPreferredSize().height));
            undo(text);text.addFocusListener(new FocusAdapter(){public void focusGained(FocusEvent e){text.setBackground(new Color(242,247,255));}public void focusLost(FocusEvent e){text.setBackground(Color.WHITE);}});
            text.getDocument().addDocumentListener(new DocumentListener(){void update(){target.set(row,2,text.getText());text.setRows(Math.max(1,Math.min(80,text.getLineCount()+text.getText().length()/55)));text.setMaximumSize(new Dimension(Integer.MAX_VALUE,text.getPreferredSize().height));paper.revalidate();changed.run();}public void insertUpdate(DocumentEvent e){update();}public void removeUpdate(DocumentEvent e){update();}public void changedUpdate(DocumentEvent e){}});paper.add(text);
        }paper.add(Box.createVerticalGlue());paper.revalidate();paper.repaint();SwingUtilities.invokeLater(()->scroll.getVerticalScrollBar().setValue(0));};sections.addActionListener(e->show.run());show.run();return result;
    }
    static final class Slide extends JPanel implements Scrollable {
        private BufferedImage image;private final Dimension size;private final Map<Integer,Rectangle2D> anchors;private final OfficeEditSession session;private final Runnable changed;private final int page;
        private final JTextArea typing=new JTextArea();private int row=-1,version;private final javax.swing.Timer debounce;private SwingWorker<BufferedImage,Void> worker;private boolean disposed;
        Slide(BufferedImage image,Dimension size,Map<Integer,Rectangle2D> anchors,OfficeEditSession session,int page,Runnable changed){this.image=image;this.size=size;this.anchors=anchors;this.session=session;this.page=page;this.changed=changed;setLayout(null);setBackground(new Color(234,239,246));typing.setLineWrap(true);typing.setWrapStyleWord(true);typing.setBorder(BorderFactory.createLineBorder(new Color(59,130,246),2));typing.setVisible(false);typing.putClientProperty("codewise.slideText",Boolean.TRUE);add(typing);
            debounce=new javax.swing.Timer(450,e->redraw());debounce.setRepeats(false);typing.getDocument().addDocumentListener(new DocumentListener(){void update(){if(row<0)return;session.grids.get(0).set(row,1,typing.getText());changed.run();debounce.restart();}public void insertUpdate(DocumentEvent e){update();}public void removeUpdate(DocumentEvent e){update();}public void changedUpdate(DocumentEvent e){}});
            typing.addFocusListener(new FocusAdapter(){public void focusLost(FocusEvent e){typing.setVisible(false);redraw();}});addMouseListener(new MouseAdapter(){public void mousePressed(MouseEvent e){int hit=hit(e.getPoint());if(hit<0){typing.setVisible(false);requestFocusInWindow();return;}row=-1;typing.setText(String.valueOf(session.grids.get(0).values[hit][1]));row=hit;typing.setFont(UIManager.getFont("TextArea.font").deriveFont((float)Math.max(13,Math.min(25,22*scale()))));place();typing.setVisible(true);typing.requestFocusInWindow();typing.selectAll();}});setFocusable(true);
        }
        private double scale(){return Math.max(.1,(getWidth()-32)/(double)size.width);}
        private Rectangle bounds(int r){int shape=((Number)session.grids.get(0).values[r][0]).intValue();Rectangle2D a=anchors.get(shape);if(a==null)return new Rectangle();double s=scale();return new Rectangle(16+(int)(a.getX()*s),16+(int)(a.getY()*s),Math.max(40,(int)(a.getWidth()*s)),Math.max(26,(int)(a.getHeight()*s)));}
        private int hit(Point point){Object[][] values=session.grids.get(0).values;for(int r=values.length-1;r>=0;r--)if(bounds(r).contains(point))return r;return -1;}
        private void place(){if(row>=0)typing.setBounds(bounds(row));}
        public void doLayout(){place();}
        private void redraw(){if(disposed)return;final int id=++version;final Object[][] values=session.grids.get(0).values;final String[] text=new String[values.length];for(int r=0;r<values.length;r++)text[r]=String.valueOf(values[r][1]);if(worker!=null)worker.cancel(true);worker=new SwingWorker<BufferedImage,Void>(){protected BufferedImage doInBackground()throws Exception{OfficeEditSession snapshot=OfficeEditSession.load(session.file,page);if(snapshot.grids.get(0).values.length!=text.length)throw new java.io.IOException("文件对象已改变，请重新载入");for(int r=0;r<text.length;r++)snapshot.grids.get(0).set(r,1,text[r]);return snapshot.renderSlide(page);}protected void done(){if(disposed||id!=version)return;try{image=get();repaint();}catch(Exception ignored){}}};worker.execute();}
        void disposeEditor(){disposed=true;debounce.stop();if(worker!=null)worker.cancel(true);}
        protected void paintComponent(Graphics g){super.paintComponent(g);int w=Math.max(1,getWidth()-32),h=(int)(w*size.height/(double)size.width);g.drawImage(image,16,16,w,h,null);g.setColor(new Color(122,158,202));for(int r=0;r<session.grids.get(0).values.length;r++){Rectangle b=bounds(r);g.drawRect(b.x,b.y,b.width,b.height);}}
        public Dimension getPreferredSize(){int w=getParent() instanceof JViewport?getParent().getWidth():600;return new Dimension(w,(int)((w-32)*size.height/(double)size.width)+32);}public Dimension getPreferredScrollableViewportSize(){return new Dimension(600,400);}public int getScrollableUnitIncrement(Rectangle r,int o,int d){return 24;}public int getScrollableBlockIncrement(Rectangle r,int o,int d){return Math.max(24,r.height-24);}public boolean getScrollableTracksViewportWidth(){return true;}public boolean getScrollableTracksViewportHeight(){return false;}
    }
}
