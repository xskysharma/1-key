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
 static final int[] bases={0xffffffff,0xff000000,0xff181b21,0xffd5d7da,0xfff7f8f6,0xfffff3db,0xffffe3e7,0xffffe8aa};
 static final int[] accents={0xff46628c,0xff165bbc,0xff4545a0,0xff6632a7,0xff88408f,0xffa02867,0xffa62040,0xffae3226,0xff99431a,0xff875100,0xff775d00,0xff556819,0xff326b38,0xff00694c,0xff006967,0xff006579,0xff225d76,0xff455668,0xff705246,0xff414145};
 public static int mix(int a,int b,int pct){
  int c=0xff000000;
  for(int n=0;n<=16;n+=8)c|=((((a>>n)&255)*(100-pct)+((b>>n)&255)*pct)/100)<<n;
  return c;
 }
 public Style(Context ctx){
  c=ctx;p=c.getSharedPreferences("layout5",0);
  int theme=p.getInt("Theme",0);
  dark=theme==11||theme==12||theme==2 || theme==3 || theme==0 && (c.getResources().getConfiguration().uiMode&48)==Configuration.UI_MODE_NIGHT_YES;
  bg=dark?0xff15151f:0xffededf7; ink=dark?0xfff7fafb:0xff121a20;
  key=dark?0xff232431:0xffffffff;tint=dark?0xff414958:0xffdae3fa;
  accent=theme==3?0xff006859:0xff46628c;sub=dark?0xffbebec8:0xff555965;
  if(theme>=4&&theme<=9){
   accent=new int[]{0xff006b67,0xff875037,0xff6c518e,0xff36643a,0xff963646,0xff245ca1}[theme-4];
   bg=android.graphics.Color.rgb(221+android.graphics.Color.red(accent)/6,221+android.graphics.Color.green(accent)/6,221+android.graphics.Color.blue(accent)/6);
   tint=bg-0x101010;
  }
  if(ctx instanceof android.inputmethodservice.InputMethodService && dark){
   bg=theme==3?0xff102421:0xff15171d;key=theme==3?0xff213e3b:0xff30343c;
   if(theme==3)tint=0xff345956;
  }
  if(theme>=10&&theme<18){
   bg=bases[theme-10];key=dark?(theme==11?0xff161616:0xff30343d):0xffffffff;
   accent=new int[]{0xff46628c,0xff455668,0xff46628c,0xff414145,0xff006967,0xff875100,0xffa62040,0xff775d00}[theme-10];
  }
  int pick=p.getInt("Accent",-1);
  if(pick>=0&&pick<accents.length)accent=accents[pick];
  if(theme>=10||pick>=0)tint=dark?mix(accent,0xff16171c,42):mix(accent,0xffffffff,79);
 }
 public GradientDrawable raised(int colour,int r){
  int top=android.graphics.Color.argb(255,Math.min(255,android.graphics.Color.red(colour)+9),Math.min(255,android.graphics.Color.green(colour)+9),Math.min(255,android.graphics.Color.blue(colour)+9));
  GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{top,colour,colour,colour,mix(colour,0xff000000,3)});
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
