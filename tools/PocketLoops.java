import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.io.*;
import javax.imageio.*;
import javax.imageio.metadata.*;

class PocketLoops {
 static Graphics2D g;
 static final int INK=0x392639, CREAM=0xfff1d4, PINK=0xff747d;
 static void oval(int c,int x,int y,int w,int h){
    g.setColor(new Color(c));g.fillOval(x-w,y-h,w*2,h*2);
 }
 static void bean(int c,int x,int y,int w,int h){
    oval(INK,x,y,w+2,h+2); oval(c,x,y,w,h);
 }
 static void heart(int x,int y,int r){
    var t=g.getTransform();g.translate(x,y);g.scale(r/12.,r/12.);
    var p=new Path2D.Double();p.moveTo(0,10);p.curveTo(-25,-6,-6,-18,0,-7);p.curveTo(6,-18,25,-6,0,10);
    g.setColor(new Color(0xff385c));g.fill(p);oval(0xffcdd8,-6,-6,2,2);g.setTransform(t);
 }
 static void buddy(int x,int y,int c,int k,double a,int side){
    var t=g.getTransform();g.translate(x,y);g.rotate(.08*Math.sin(a)*side);g.scale(side,1);
    int u=(int)(6*Math.sin(a)),v=(int)(6*Math.cos(a));
    bean(c,0,44,39,44);
    for(int d:new int[]{-1,1}){
      bean(c,27*d,-22,13,c==CREAM?22:13);oval(PINK,27*d,-22,7,c==CREAM?15:7);
    }
    bean(c,0,1,45,35);
    for(int d:new int[]{-1,1}){
      oval(0xff9c90,25*d,10,7,4);
      if(k==0||k==3||k==4||k==7||k==8||v==-6){
        g.setColor(new Color(INK));g.drawArc(d*16-5,-4,10,9,k==7||k==8?180:0,180);
      }else{oval(INK,d*16,0,4,6);oval(0xffffff,d*16-1,-2,1,2);}
      if(k==5) oval(0x66dfff,d*17,10+(int)(a*4),3,6);
    }
    if(k==4||k==3){oval(INK,0,11,9,9+u/2);oval(PINK,0,15+u/2,6,4);}
    else{g.setColor(new Color(INK));g.drawArc(-6,6,12,9,k==5?0:180,180);}
    if(k==0){bean(c,39,28+u/2,23,10);}
    else if(k==1||k==2||k==3||k==9){
      bean(c,47+u,4+v,11,17);bean(c,-39,k==3?-v:36,11,15);
      if(k==2)bean(c,41+u,-8+v,6,11);
    } else{
      for(int d:new int[]{-1,1})bean(c,d*(k==6?15+u:21),33+v/2,12,11);
    }
    if(k==7||k==11)heart(0,29,19+u);
    g.setTransform(t);
 }
 static int[] colors={0xffbcac,0x92dfde,0xb8e8aa,0xc7b5ff,0xffd17f,0x89bdec,0xffb396,0xffaccd,0x887fbc,0xf7bb83,0xaadbd3,0xe8aff0};
 static BufferedImage frame(int k,int f){
    BufferedImage b=new BufferedImage(240,160,BufferedImage.TYPE_INT_RGB);
    g=b.createGraphics();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
    g.setStroke(new BasicStroke(3,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
    double a=f*Math.PI/9;int u=(int)(7*Math.sin(a)),v=(int)(7*Math.cos(a));
    g.setColor(new Color(colors[k]));g.fillRect(0,0,240,160);
    g.setColor(new Color(255,255,255,65));g.fillOval(-60,80+u,360,190);
    for(int j=0;j<15;j++){
      int x=(j*77+21)%240,y=(j*41+160-f*80/9)%160;
      if(k==3||k==6){g.setColor(new Color(colors[j%12]).darker());g.fillRoundRect(x,y,5,9,3,3);}
      else{oval(0xfff4da,x,y,4,1);oval(0xfff4da,x,y,1,4);}
    }
    if(k==0){buddy(74+v,100+u/2,CREAM,k,a,1);buddy(166-v,100+u/2,0xd99068,k,a,-1);heart(120,47-u,13+v/2);}
    else buddy(120+(k==9?u*3:u),104+(k==3?2:1)*v,k%2==0?CREAM:0xf7ae76,k,a,1);
    String label=new String[]{"HUGS","HI!","OK!","YAY!","HAHA","SORRY","BRAVO","LOVE","ZZZ","BYE!","THANK YOU","MISS YOU"}[k];
    g.setFont(new Font("SansSerif",Font.BOLD,25));int w=g.getFontMetrics().stringWidth(label);
    g.setColor(new Color(INK));g.drawString(label,120-w/2,32+v/3);g.setColor(Color.WHITE);g.drawString(label,120-w/2,30+v/3);
    g.dispose();return b;
 }
 public static void main(String[] args)throws Exception{
  File dir=new File("assets/loops");dir.mkdirs();
  for(int k=0;k<colors.length;k++){
   File out=new File(dir,k+".gif");
   var gif=ImageIO.getImageWritersByFormatName("gif").next();
   try(var stream=ImageIO.createImageOutputStream(out)){
    gif.setOutput(stream);gif.prepareWriteSequence(null);
    for(int f=0;f<18;f++){
     var b=frame(k,f);var param=gif.getDefaultWriteParam();
     var m=gif.getDefaultImageMetadata(new ImageTypeSpecifier(b),param);String format=m.getNativeMetadataFormatName();
     var root=(IIOMetadataNode)m.getAsTree(format);var control=(IIOMetadataNode)root.getElementsByTagName("GraphicControlExtension").item(0);
     control.setAttribute("delayTime","8");
     if(f==0){var apps=new IIOMetadataNode("ApplicationExtensions");var loop=new IIOMetadataNode("ApplicationExtension");
      loop.setAttribute("applicationID","NETSCAPE");loop.setAttribute("authenticationCode","2.0");loop.setUserObject(new byte[]{1,0,0});apps.appendChild(loop);root.appendChild(apps);}
     m.setFromTree(format,root);gif.writeToSequence(new IIOImage(b,null,m),param);
    }
    gif.endWriteSequence();
   } finally {gif.dispose();}
   try(var stream=ImageIO.createImageInputStream(out)){
    var reader=ImageIO.getImageReaders(stream).next();reader.setInput(stream);
    if(reader.getNumImages(true)!=18 || out.length()>2000000)throw new IOException();
    for(int f=0;f<18;f++)reader.read(f);
    reader.dispose();
   }
  }
 }
}
