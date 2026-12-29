package com.onewave.onekey;
import android.graphics.*;
import android.widget.TextView;
import android.content.Context;
public final class KeyIcon extends TextView{
 final String id;final Paint p=new Paint(1);final Path path=new Path();
 public KeyIcon(Context c,String key,int colour){
  super(c);id=key;setWillNotDraw(false);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.85f);
  p.setStrokeJoin(Paint.Join.ROUND);p.setStrokeCap(Paint.Cap.ROUND);p.setColor(colour);
  setContentDescription(key);
 }
 void lines(Canvas c,float... xy){
  path.reset();path.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);c.drawPath(path,p);
 }
 protected void onDraw(Canvas c){
  float k=Math.min(Math.min(getWidth(),getHeight())*.81f,getResources().getDisplayMetrics().density*(id.equals("Settings")?23:30))/24;
  c.save();c.translate(getWidth()/2f,getHeight()/2f);c.scale(k,k);c.translate(-12,-12);
  switch(id){
   case "Sticker":lines(c,3,3,21,3,21,15,15,21,3,21,3,3);lines(c,15,21,15,15,21,15);lines(c,8,9,8,10);lines(c,14,9,14,10);c.drawArc(7,10,15,16,25,130,false,p);break;
   case "⇧":lines(c,3,12,12,3,21,12,16.5f,12,16.5f,20,7.5f,20,7.5f,12,3,12);
    if(getText().length()>0&&!"⇧".contentEquals(getText()))lines(c,10,15,14,15);break;
   case "⌫":lines(c,2,12,8,4.5f,22,4.5f,22,19.5f,8,19.5f,2,12);lines(c,12,9,18,15);lines(c,12,15,18,9);break;
   case "↵":lines(c,21,5,21,14,3,14,9,8);lines(c,3,14,9,20);break;
   case "Search":c.drawCircle(10,10,7,p);lines(c,15,15,21,21);break;
   case "Done":lines(c,3,12,9,18,21,5);break;
   case "Next":lines(c,3,12,21,12,14,5);lines(c,21,12,14,19);break;
   case "☺":c.drawCircle(12,12,9.5f,p);lines(c,9,9,9,10);lines(c,15,9,15,10);c.drawArc(7,10,17,17,20,140,false,p);break;
   case "Home":lines(c,3,11,12,3,21,11,20,11,20,21,14,21,14,14,10,14,10,21,4,21,4,11,3,11);break;
   case "Info":c.drawCircle(12,12,9.5f,p);lines(c,12,11,12,17);lines(c,12,7,12,7.4f);break;
   case "Settings":c.drawCircle(12,12,3,p);c.drawCircle(12,12,7.5f,p);for(int i=0;i<8;i++){lines(c,12,2,12,4);c.rotate(45,12,12);}break;
   case "Edit":lines(c,5,4,19,4,19,8);lines(c,5,4,5,8);lines(c,12,4,12,20);lines(c,8,20,16,20);break;
   case "Language":c.drawCircle(12,12,10,p);c.drawOval(7.5f,2,16.5f,22,p);lines(c,2,12,22,12);break;
   case "Tools":for(int x:new int[]{3,14})for(int y:new int[]{3,14})c.drawRoundRect(x,y,x+7,y+7,2,2,p);break;
   case "Proofread":lines(c,2,17,8,3,13,15);lines(c,5,12,12,12);lines(c,12,18,15,21,22,13);break;
   case "Glide":path.moveTo(3,6);path.cubicTo(14,-3,-2,23,10,13);path.cubicTo(25,-3,18,25,12,20);path.cubicTo(8,17,15,14,22,14);c.drawPath(path,p);break;
   case "Keys":c.drawRoundRect(2,5,22,19,3,3,p);for(int i=5;i<21;i+=3)lines(c,i,9,i,10);lines(c,8,15,16,15);break;
   case "Lock":c.drawRoundRect(5,10,19,21,3,3,p);c.drawArc(8,3,16,17,180,180,false,p);lines(c,12,15,12,17);break;
   case "Display":c.drawCircle(12,12,9,p);p.setStyle(Paint.Style.FILL);c.drawArc(3,3,21,21,90,180,true,p);p.setStyle(Paint.Style.STROKE);break;
   case "Haptic":c.drawRoundRect(7,4,17,20,2,2,p);lines(c,3,8,3,16);lines(c,21,8,21,16);break;
   case "Sliders":for(int i=0;i<3;i++){int x=i==1?15:8,y=5+i*7;lines(c,3,y,x-2,y);lines(c,x+2,y,21,y);c.drawCircle(x,y,2,p);}break;
   case "Paste":c.drawRoundRect(5,5,19,21,2,2,p);c.drawRoundRect(9,3,15,7,1,1,p);lines(c,9,12,15,12);lines(c,9,16,13,16);break;
   default:lines(c,4,12,20,12);
  }
  c.restore();
 }
}
