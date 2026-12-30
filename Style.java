package com.onewave.onekey;
import android.content.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import android.content.res.Configuration;
public final class Style {
 public final Context c;
 public final SharedPreferences p;
 public int bg,ink,key,tint,accent,sub;
 public boolean dark;
 public Style(Context ctx){
  c=ctx;p=c.getSharedPreferences("layout5",0);
  int theme=p.getInt("Theme",0);
  dark=theme==2 || theme==3 || theme==0 && (c.getResources().getConfiguration().uiMode&48)==Configuration.UI_MODE_NIGHT_YES;
  bg=dark?0xff15151f:0xffecedf6; ink=dark?0xfff7fafb:0xff2e3037;
  key=dark?0xff232431:0xffffffff;tint=dark?0xff414958:0xffdae2f8;
  accent=theme==3?0xff006859:0xff46628c;sub=dark?0xffbebec8:0xff555965;
  if(theme>=4){
   accent=new int[]{0xff006b67,0xff875037,0xff6c518e,0xff36643a,0xff963646,0xff245ca1}[theme-4];
   bg=android.graphics.Color.rgb(221+android.graphics.Color.red(accent)/6,221+android.graphics.Color.green(accent)/6,221+android.graphics.Color.blue(accent)/6);
   tint=bg-0x101010;
  }
  if(ctx instanceof android.inputmethodservice.InputMethodService && dark){
   bg=theme==3?0xff102421:0xff15171d;key=theme==3?0xff213e3b:0xff30343c;
   if(theme==3)tint=0xff345956;
  }
 }
 public GradientDrawable raised(int colour,int r){
  int top=android.graphics.Color.argb(255,Math.min(255,android.graphics.Color.red(colour)+9),Math.min(255,android.graphics.Color.green(colour)+9),Math.min(255,android.graphics.Color.blue(colour)+9));
  GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{top,colour,colour,colour,colour-0x070707});
  g.setCornerRadius(dp(r));return g;
 }
 public int dp(float n){return Math.round(n*c.getResources().getDisplayMetrics().density);}
 public GradientDrawable box(int colour,int r){GradientDrawable g=new GradientDrawable();g.setColor(colour);g.setCornerRadius(dp(r));return g;}
 public LinearLayout line(boolean vertical){LinearLayout l=new LinearLayout(c);l.setOrientation(vertical?1:0);l.setGravity(Gravity.CENTER);return l;}
 public TextView label(String text,int size,int color){
  TextView t=new TextView(c);t.setText(text);t.setTextSize(size);t.setTextColor(color);t.setGravity(Gravity.CENTER);t.setIncludeFontPadding(false);return t;
 }
 public void add(LinearLayout l,View t,float weight,int height,int margin){
  LinearLayout.LayoutParams a=new LinearLayout.LayoutParams(l.getOrientation()==1?-1:0,height,weight);
  int m=dp(margin);a.setMargins(m,m,m,m);l.addView(t,a);
 }
 public TextView button(String s,Runnable f){
  TextView t=label(s,15,ink);t.setBackground(box(key,20));t.setMinHeight(dp(48));
  t.setOnClickListener(v->f.run());return t;
 }
 public ImageView logo(){ImageView i=new ImageView(c);i.setImageResource(c.getResources().getIdentifier("premium","mipmap",c.getPackageName()));i.setScaleType(ImageView.ScaleType.FIT_CENTER);i.setContentDescription("1-key Premium");return i;}
}
