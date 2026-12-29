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
  float k=Math.min(Math.min(getWidth(),getHeight())*.76f,getResources().getDisplayMetrics().density*27)/24;
  c.save();c.translate(getWidth()/2f,getHeight()/2f);c.scale(k,k);c.translate(-12,-12);
  switch(id){
   case "⇧":lines(c,3,12,12,3,21,12,16.5f,12,16.5f,20,7.5f,20,7.5f,12,3,12);
    if(getText().length()>0&&!"⇧".contentEquals(getText()))lines(c,10,15,14,15);break;
   case "⌫":lines(c,2,12,8,4.5f,22,4.5f,22,19.5f,8,19.5f,2,12);lines(c,12,9,18,15);lines(c,12,15,18,9);break;
   case "↵":lines(c,21,5,21,14,3,14,9,8);lines(c,3,14,9,20);break;
   case "Search":c.drawCircle(10,10,7,p);lines(c,15,15,21,21);break;
   case "Done":lines(c,3,12,9,18,21,5);break;
   case "Next":lines(c,3,12,21,12,14,5);lines(c,21,12,14,19);break;
   case "☺":c.drawCircle(12,12,9.5f,p);lines(c,9,9,9,10);lines(c,15,9,15,10);c.drawArc(7,10,17,17,20,140,false,p);break;
   case "Settings":c.drawCircle(12,12,3,p);c.drawCircle(12,12,7.5f,p);for(int i=0;i<8;i++){lines(c,12,2,12,4);c.rotate(45,12,12);}break;
   case "Edit":lines(c,5,4,19,4,19,8);lines(c,5,4,5,8);lines(c,12,4,12,20);lines(c,8,20,16,20);break;
   case "Language":c.drawCircle(12,12,10,p);c.drawOval(7.5f,2,16.5f,22,p);lines(c,2,12,22,12);break;
   case "Tools":for(int x:new int[]{3,14})for(int y:new int[]{3,14})c.drawRoundRect(x,y,x+7,y+7,2,2,p);break;
   default:lines(c,4,12,20,12);
  }
  c.restore();
 }
}
