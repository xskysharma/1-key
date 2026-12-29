package com.onewave.onekey;
import android.app.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.view.inputmethod.*;
import android.content.*;
import android.provider.Settings;
import static android.view.ViewGroup.LayoutParams.*;
public class Studio extends Activity {
 Style u; LinearLayout list;int tab;
 public void onCreate(Bundle b){super.onCreate(b);draw();}
 void draw(){
  u=new Style(this);
  LinearLayout root=u.line(true);root.setBackgroundColor(u.bg);root.setPadding(u.dp(14),0,u.dp(14),u.dp(10));
  root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(u.dp(14)+i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),u.dp(14)+i.getSystemWindowInsetRight(),u.dp(10)+i.getSystemWindowInsetBottom());return i;});
  getWindow().getDecorView().setSystemUiVisibility(u.dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
  ScrollView sc=new ScrollView(this);list=u.line(true);sc.addView(list);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
  String[] titles={"Welcome","Layout","Typing","Privacy"};
  LinearLayout header=u.line(false);
  header.addView(u.logo(),u.dp(74),u.dp(74));
  TextView h=u.label(titles[tab],29,u.ink);h.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);h.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
  u.add(header,h,1,-1,8);header.addView(u.label("1.0.5",13,u.sub));u.add(list,header,0,u.dp(90),2);
  if(tab==0){
   note("GET STARTED");
   action("01    Enable 1-key",()->startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
   action("02    Choose keyboard",()->getSystemService(InputMethodManager.class).showInputMethodPicker());
   note("TRY IT HERE");
   EditText e=new EditText(this);e.setHint("Type kaise or hello…");e.setTextColor(u.ink);e.setHintTextColor(u.sub);e.setSaveEnabled(false);e.setBackground(u.box(u.key,20));e.setPadding(u.dp(16),0,u.dp(16),0);u.add(list,e,0,u.dp(92),4);
   note("Drag the space bar to move the cursor. Hold a top-row letter for a number. Double-tap Shift for capitals. Select a phrase and tap the logo for writing tools.");
  }else if(tab==1){
   choice("Theme","System","Light","Dark");
   choice("Reach","Auto","Left","Right","Full","Split");
   choice("Height","Balanced","Short","Tall");
   choice("Letters","Regular","Large","Small");
   toggle("Number row",false);toggle("Key outlines",true);
   note("Auto uses a split layout on wide screens. Short screens use a lower height limit. A split leaves a central gap for your thumbs.");
  }else if(tab==2){
   choice("Language","English + Hinglish","English");
   toggle("Suggestions",true);toggle("Glide typing",true);toggle("Double-space full stop",true);toggle("Haptics",true);
   choice("Cursor speed","Normal","Fast","Precise");
   choice("Hold time","350 ms","250 ms","500 ms");
   note("Hindi suggestions use a built-in Roman Hindi word list. Tap a Devanagari suggestion to insert it. No personal dictionary is saved.");
  }else{
   toggle("Private mode",false);
   note("The keyboard has no internet permission, advertising or analytics. It saves settings only. Private mode hides suggestions and disables writing tools. Password fields automatically use private mode.");
   note("The optional Translate app sends reviewed text to the provider you choose when you tap Send. It requires your own API key. Text you copy enters Android’s clipboard.");
   action("Reset preferences",()->new AlertDialog.Builder(this).setMessage("Restore all keyboard defaults?").setPositiveButton("Reset",(d,i)->{u.p.edit().clear().apply();draw();}).setNegativeButton("Cancel",null).show());
  }
  LinearLayout nav=u.line(false);nav.setBackground(u.box(u.key,30));
  for(int i=0;i<4;i++){int index=i;TextView t=u.button(titles[i],()->{tab=index;draw();});t.setTextSize(13);if(tab==i){t.setBackground(u.box(u.accent,25));t.setTextColor(0xff09221d);}u.add(nav,t,1,u.dp(48),4);}
  u.add(root,nav,0,-2,3);setContentView(root);
 }
 void note(String s){TextView t=u.label(s,15,u.sub);t.setGravity(Gravity.START);t.setLineSpacing(u.dp(3),1);u.add(list,t,0,-2,14);}
 void action(String s,Runnable r){TextView t=u.button(s,r);t.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);t.setPadding(u.dp(18),0,u.dp(14),0);u.add(list,t,0,u.dp(60),4);}
 void toggle(String key,boolean def){
  Switch s=new Switch(this);s.setText(key);s.setTextSize(16);s.setTextColor(u.ink);s.setBackground(u.box(u.key,20));s.setPadding(u.dp(18),0,u.dp(16),0);s.setChecked(u.p.getBoolean(key,def));s.setOnCheckedChangeListener((v,b)->u.p.edit().putBoolean(key,b).apply());u.add(list,s,0,u.dp(60),4);
 }
 void choice(String k,String... options){
  int n=u.p.getInt(k,0);action(k+"     ·     "+options[n]+"    ›",()->new AlertDialog.Builder(this).setTitle(k).setSingleChoiceItems(options,n,(d,i)->{u.p.edit().putInt(k,i).apply();d.dismiss();draw();}).show());
 }
}
