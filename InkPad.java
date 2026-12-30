package com.onewave.onekey.service;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import com.onewave.onekey.Style;
import java.util.*;
import java.util.function.Consumer;

final class InkPad extends View {
 final Style u;final LinearLayout choices;
 final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
 final Path path=new Path();
 final ArrayList<float[]> lines=new ArrayList<>();
 final Consumer<String> insert;
 final float[] current=new float[1024];
 int length;boolean caps;
 InkPad(Style style,LinearLayout panel,Consumer<String> send){
  super(style.c);u=style;insert=send;
  choices=u.line(false);panel.addView(choices,-1,u.dp(44));
  setBackground(u.box(u.key,20));setContentDescription("Draw one printed English letter");
  u.add(panel,this,1,0,4);
  LinearLayout tools=u.line(false);panel.addView(tools,-1,u.dp(44));
  for(String id:new String[]{"Aa","Clear","Space","⌫"}){
   TextView b=u.button(id,()->{
    if(id.equals("Aa"))caps=!caps;
    else if(id.equals("Clear"))lines.clear();
    else if(id.equals("⌫")&&!lines.isEmpty())lines.remove(lines.size()-1);
    else{insert.accept(id.equals("Space")?" ":id);lines.clear();}
    show();
   });
   b.setMinHeight(0);u.add(tools,b,1,-1,3);
  }
  show();
 }
 void show(){
  choices.removeAllViews();
  String top=BlockLetters.rank(BlockLetters.feature(lines));
  if(top.isEmpty())choices.addView(u.label("Print one letter, then tap a match",15,u.sub),-1,-1);
  for(char key:top.toCharArray()){
   String s=String.valueOf(caps?key:Character.toLowerCase(key));
   TextView b=u.button(s,()->{insert.accept(s);lines.clear();show();});
   b.setTextSize(21);b.setMinHeight(0);
   if(choices.getChildCount()==0)b.setBackground(u.box(u.tint,22));
   u.add(choices,b,1,-1,3);
  }
  invalidate();
 }
 void point(float x,float y){
  if(length>=current.length)return;
  if(length>0&&Math.hypot(x-current[length-2],y-current[length-1])<u.dp(1))return;
  current[length++]=x;current[length++]=y;
 }
 public boolean onTouchEvent(MotionEvent e){
  switch(e.getActionMasked()){
   case MotionEvent.ACTION_DOWN:length=0;if(lines.size()>=12)lines.clear();point(e.getX(),e.getY());break;
   case MotionEvent.ACTION_MOVE:
    for(int k=0;k<e.getHistorySize();k++)point(e.getHistoricalX(k),e.getHistoricalY(k));
    point(e.getX(),e.getY());break;
   case MotionEvent.ACTION_UP:point(e.getX(),e.getY());if(length>2)lines.add(Arrays.copyOf(current,length));length=0;show();break;
   case MotionEvent.ACTION_CANCEL:length=0;break;
  }
  invalidate();return true;
 }
 void stroke(Canvas c,float[] coords,int n){
  if(n<2)return;
  path.reset();path.moveTo(coords[0],coords[1]);
  for(int i=2;i<n;i+=2)path.lineTo(coords[i],coords[i+1]);
  c.drawPath(path,paint);
 }
 protected void onDraw(Canvas c){
  paint.setColor(u.tint);paint.setStrokeWidth(u.dp(1));c.drawLine(u.dp(16),getHeight()*.83f,getWidth()-u.dp(16),getHeight()*.83f,paint);
  paint.setColor(u.ink);paint.setStyle(Paint.Style.STROKE);paint.setStrokeCap(Paint.Cap.ROUND);
  paint.setStrokeJoin(Paint.Join.ROUND);paint.setStrokeWidth(u.dp(3));
  for(float[] line:lines)stroke(c,line,line.length);
  stroke(c,current,length);
 }
}
