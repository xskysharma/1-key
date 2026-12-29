package com.onewave.onekey;
import android.app.*;
import android.graphics.drawable.*;
import android.content.res.ColorStateList;
import java.util.ArrayList;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.view.inputmethod.*;
import android.content.*;
import android.provider.Settings;
import static android.view.ViewGroup.LayoutParams.*;
public class Studio extends Activity {
 Style u; LinearLayout list,group;int tab;
 public void onCreate(Bundle b){super.onCreate(b);if(getIntent().getBooleanExtra("preferences",false))tab=1;draw();}
 protected void onNewIntent(Intent intent){
  super.onNewIntent(intent);setIntent(intent);
  if(intent.getBooleanExtra("preferences",false)||intent.getBooleanExtra("languages",false)){
   getSystemService(InputMethodManager.class).hideSoftInputFromWindow(getWindow().getDecorView().getWindowToken(),0);
   tab=intent.getBooleanExtra("preferences",false)?1:2;draw();
  }
 }
 void draw(){
  u=new Style(this);group=null;
  LinearLayout root=u.line(true);root.setBackgroundColor(u.bg);root.setPadding(u.dp(14),0,u.dp(14),u.dp(10));
  root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(u.dp(14)+i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),u.dp(14)+i.getSystemWindowInsetRight(),u.dp(10)+i.getSystemWindowInsetBottom());return i;});
  getWindow().getDecorView().setSystemUiVisibility(u.dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
  ScrollView sc=new ScrollView(this);list=u.line(true);sc.addView(list);sc.setVerticalScrollBarEnabled(false);
  String[] titles={"Setup","Layout","Typing","Privacy","About"};
  LinearLayout header=u.line(false);
  if(tab==0)header.addView(u.logo(),u.dp(50),u.dp(50));
  else{TextView back=u.button("‹",()->{tab=0;draw();});back.setTextSize(31);back.setContentDescription("Back to setup");header.addView(back,u.dp(42),u.dp(42));}
  TextView h=u.label(new String[]{"1-key","Preferences","Typing","Privacy","About"}[tab],23,u.ink);h.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);h.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
  u.add(header,h,1,-1,8);header.addView(u.label("1.0.6",13,u.sub));u.add(root,header,0,u.dp(64),2);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
  if(getIntent().getBooleanExtra("languages",false)){getIntent().removeExtra("languages");root.post(this::languages);}
  if(tab==0){
   section("Get started");
   action("Enable 1-key",()->startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
   action("Choose keyboard",()->getSystemService(InputMethodManager.class).showInputMethodPicker());
   section("Try it here");
   EditText e=new EditText(this);e.setHint("Type kaise or hello…");e.setTextColor(u.ink);e.setHintTextColor(u.sub);e.setSaveEnabled(false);e.setBackground(u.box(u.key,20));e.setPadding(u.dp(16),0,u.dp(16),0);u.add(list,e,0,u.dp(92),4);
   note("Hold the space bar for languages. Drag the space bar to move the cursor. Hold a top-row letter for a number. Double-tap Shift for capitals. Select a phrase and tap the four squares for writing tools.");
  }else if(tab==1){
   section("Appearance");
   choice("Theme","System","Light","Graphite","Forest");
   choice("Height","Balanced","Short","Tall");
   choice("Letters","Regular","Large","Small");
   toggle("Key outlines",true);
   section("Keys");
   choice("Reach","Auto","Left","Right","Full","Split");
   toggle("Number row",false);
   toggle("Password numbers",false,"Show a number row in password fields");
   toggle("Emoji key",true);toggle("Comma key",true);toggle("Full stop key",true);
   section("Key tap");
   toggle("Press feedback",true,"Highlight each key as you touch it");
   toggle("Haptics",true,"Follow your phone’s vibration settings");
   choice("Tap feel","Keyboard","Light tick");
   choice("Hold time","350 ms","250 ms","500 ms");
   note("Auto splits the keyboard on wide screens. Short screens use a lower height limit.");
  }else if(tab==2){
   String tag=u.p.getString("locale",u.p.getInt("Language",0)==1?"en":"mix");
   section("Languages");
   action("Language    ·    "+Languages.name(tag),this::languages);
   section("Corrections and suggestions");
   toggle("Auto-correction",true,"Correct on Space. Tap Delete to undo.");
   toggle("Suggestions",true,"Show word and phrase suggestions");
   toggle("Double-space full stop",true);
   section("Glide typing");
   toggle("Glide typing",true,"Slide between letters in English or Hinglish");
   toggle("Glide trail",true,"Trace the movement of your finger");
   toggle("Glide delete",true,"Swipe left from Delete and lift to erase a word");
   toggle("Glide cursor control",true,"Drag across the space bar to move the cursor");
   choice("Cursor speed","Normal","Fast","Precise");
   section("Clipboard");
   toggle("Paste shortcut",true,"Paste on tap. No clipboard history is saved.");
   note("English and Hinglish support glide and correction on Space. Tap Backspace immediately to undo. Other languages offer character pages. Hold the space bar to switch. Tap a Devanagari suggestion to insert it. No personal dictionary is saved.");
  }else if(tab==4){about();}else{
   section("On this device");toggle("Private mode",false);
   note("The keyboard has no internet permission, advertising or analytics. It saves settings only. Private mode hides suggestions and disables writing tools. Password fields automatically use private mode.");
   note("The optional Translate app sends reviewed text to the provider you choose when you tap Send. It requires your own API key. Text you copy enters Android’s clipboard.");
   section("App updates");action("Check for updates",this::updates);section("About 1-key");action("Dictionary credits",()->new AlertDialog.Builder(this).setMessage(Languages.read(this,"NOTICE.txt")).setPositiveButton("Close",null).show());
   action("Reset preferences",()->new AlertDialog.Builder(this).setMessage("Restore all keyboard defaults?").setPositiveButton("Reset",(d,i)->{u.p.edit().clear().apply();draw();}).setNegativeButton("Cancel",null).show());
  }
  LinearLayout nav=u.line(false);
  GradientDrawable capsule=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,u.dark?new int[]{0xff2d3037,0xff15171c}:new int[]{0xffffffff,0xfff6f8ff});
  capsule.setCornerRadius(u.dp(38));capsule.setStroke(u.dp(1),u.dark?0xff464a52:0xffd4d9e3);
  nav.setBackground(capsule);nav.setElevation(u.dp(5));nav.setClipToOutline(true);
  for(int i=0;i<5;i++){
   int index=i;boolean chosen=tab==i;
   LinearLayout item=u.line(true);item.setSelected(chosen);item.setOnClickListener(v->select(index));
   int colour=chosen?(u.dark?0xff8cf4d7:0xff005b50):u.sub;
   if(chosen)item.setBackground(u.box(u.dark?0xff314c4b:0xffd9f5ec,30));
   KeyIcon icon=new KeyIcon(this,new String[]{"Home","Sliders","Keys","Lock","Info"}[i],colour);
   icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
   item.addView(icon,u.dp(28),u.dp(28));
   TextView title=u.label(titles[i],11,colour);title.setSingleLine();title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
   title.setAutoSizeTextTypeUniformWithConfiguration(8,11,1,android.util.TypedValue.COMPLEX_UNIT_SP);
   item.addView(title,-1,u.dp(18));u.add(nav,item,1,u.dp(54),4);
  }
  u.add(root,nav,0,-2,3);setContentView(root);
 }
 float startX,startY;boolean swiping;
 void select(int index){
  if(index==tab||index<0||index>=5)return;
  int direction=index>tab?1:-1;
  tab=index;draw();list.setTranslationX(direction*u.dp(28));list.setAlpha(.55f);
  list.animate().translationX(0).alpha(1).setDuration(180).start();
 }
 public boolean dispatchTouchEvent(MotionEvent e){
  int action=e.getActionMasked();
  if(action==MotionEvent.ACTION_DOWN){startX=e.getX();startY=e.getY();swiping=false;}
  if(action==MotionEvent.ACTION_MOVE&&!swiping&&e.getPointerCount()==1){
   float dx=e.getX()-startX;
   if(Math.abs(dx)>u.dp(36)&&Math.abs(dx)>2.4f*Math.abs(e.getY()-startY)){
    MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(cancel);cancel.recycle();swiping=true;
   }
  }
  if(swiping){
   if(action==MotionEvent.ACTION_UP&&Math.abs(e.getX()-startX)>u.dp(65))select(tab+(e.getX()<startX?1:-1));
   return true;
  }
  return super.dispatchTouchEvent(e);
 }
 void browse(String path){
  try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://github.com/xskysharma"+path)));}
  catch(ActivityNotFoundException e){Toast.makeText(this,"No browser available",Toast.LENGTH_SHORT).show();}
 }
 void updates(){
  String pkg="com.onewave.onekey.translate";
  if(getPackageManager().checkSignatures(getPackageName(),pkg)==0){
   try{startActivity(new Intent().setClassName(pkg,pkg+".Updates"));return;}catch(ActivityNotFoundException ignored){}
  }
  new AlertDialog.Builder(this).setTitle("App updates").setMessage("1-key stays offline. Install the matching 1-key Translate companion for verified downloads and optional automatic checks, or update manually on GitHub.").setPositiveButton("GitHub releases",(d,i)->browse("/1-key/releases/latest")).setNegativeButton("Close",null).show();
 }
 void about(){
  LinearLayout card=u.line(true);
  GradientDrawable glass=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff0d4745,0xff101b27});
  glass.setCornerRadius(u.dp(28));glass.setStroke(u.dp(1),0xff41756e);
  card.setBackground(glass);card.setPadding(u.dp(14),u.dp(18),u.dp(14),u.dp(19));
  ImageView hero=u.logo();hero.setBackground(u.box(0xffeaf0f6,23));hero.setClipToOutline(true);card.addView(hero,u.dp(146),u.dp(146));
  TextView title=u.label("Version 1.0.6",17,0xffffffff);title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
  u.add(card,title,0,-2,9);card.addView(u.label("No ads or account. Typing stays on your device.",14,0xffd0e5e2));u.add(list,card,0,-2,4);
  section("Designed and developed by");
  LinearLayout author=u.line(false);author.setPadding(u.dp(15),u.dp(15),u.dp(15),u.dp(15));
  TextView monogram=u.label("AS",18,0xffffffff);monogram.setBackground(u.box(0xff007365,28));author.addView(monogram,u.dp(50),u.dp(50));
  LinearLayout details=u.line(true);
  TextView name=u.label("Aakash Sharma",20,u.ink);name.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
  name.setGravity(Gravity.START);details.addView(name,-1,-2);
  TextView handle=u.label("GitHub  ·  @xskysharma",14,u.sub);handle.setGravity(Gravity.START);details.addView(handle,-1,-2);
  u.add(author,details,1,-2,10);author.addView(u.label("↗",22,u.sub));author.setOnClickListener(v->browse(""));group.addView(author,-1,-2);
  action("View source on GitHub",()->browse("/1-key"));
  section("App updates");action("Look for a new version",this::updates);
  action("Release notes",()->browse("/1-key/releases/latest"));
  note("© 2026 Aakash Sharma");
 }
 void languages(){
  String[] codes=Languages.codes(this);
  ArrayList<String> visible=new ArrayList<>();ArrayList<String> labels=new ArrayList<>();
  LinearLayout body=u.line(true);EditText search=new EditText(this);search.setHint("Search languages");body.addView(search,-1,-2);
  ListView items=new ListView(this);body.addView(items,-1,u.dp(340));
  ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,labels);items.setAdapter(adapter);
  AlertDialog dialog=new AlertDialog.Builder(this).setView(body).setNegativeButton("Cancel",null).create();
  search.addTextChangedListener(new android.text.TextWatcher(){
   public void beforeTextChanged(CharSequence s,int a,int b,int c){}
   public void onTextChanged(CharSequence s,int a,int b,int c){}
   public void afterTextChanged(android.text.Editable s){
    labels.clear();visible.clear();
    for(String code:codes){String name=Languages.name(code);
     if((name+" "+code).toLowerCase(java.util.Locale.ROOT).contains(s.toString().toLowerCase(java.util.Locale.ROOT))){labels.add(name);visible.add(code);}}
    adapter.notifyDataSetChanged();
   }
  });search.setText("");
  items.setOnItemClickListener((parent,view,i,id)->{u.p.edit().putString("locale",visible.get(i)).apply();dialog.dismiss();draw();});
  dialog.show();
 }
 void note(String s){TextView t=u.label(s,15,u.sub);t.setGravity(Gravity.START);t.setLineSpacing(u.dp(3),1);u.add(list,t,0,-2,14);}
 void section(String title){
  TextView heading=u.label(title,15,u.ink);heading.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
  heading.setGravity(Gravity.START);heading.setPadding(u.dp(12),u.dp(19),0,u.dp(9));list.addView(heading,-1,-2);
  group=u.line(true);group.setBackground(u.box(u.key,22));group.setClipToOutline(true);list.addView(group,-1,-2);
 }
 String icon(String k){
  if(k.startsWith("Language"))return "Language";
  if(k.startsWith("Glide")||k.startsWith("Cursor"))return "Glide";
  if(k.contains("Paste"))return "Paste";
  if(k.contains("Private")||k.startsWith("Password"))return "Lock";
  if(k.contains("Theme")||k.contains("outlines"))return "Display";
  if(k.contains("Emoji"))return "☺";
  if(k.contains("Haptic")||k.contains("feel")||k.contains("feedback"))return "Haptic";
  if(k.contains("correction")||k.contains("Suggestions"))return "Proofread";
  if(k.contains("keyboard")||k.contains("row")||k.contains("key"))return "Keys";
  if(k.contains("Letters")||k.contains("stop"))return "Edit";
  return "Sliders";
 }
 LinearLayout row(String k,String info){
  if(group.getChildCount()>0){
   View divider=new View(this);divider.setBackgroundColor(u.dark?0xff323236:0xffe6e6ed);
   LinearLayout.LayoutParams line=new LinearLayout.LayoutParams(-1,1);line.leftMargin=u.dp(62);group.addView(divider,line);
  }
  LinearLayout r=u.line(false);r.setMinimumHeight(u.dp(64));r.setPadding(u.dp(13),u.dp(11),u.dp(14),u.dp(11));
  KeyIcon badge=new KeyIcon(this,icon(k),0xffffffff);badge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
  GradientDrawable tile=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0xff45505b,0xff20252c});
  tile.setCornerRadius(u.dp(11));tile.setStroke(u.dp(1),0xff646b75);badge.setBackground(tile);
  r.addView(badge,u.dp(36),u.dp(36));
  LinearLayout labels=u.line(true);labels.setPadding(u.dp(13),0,u.dp(8),0);
  TextView title=u.label(k,16,u.ink);title.setGravity(Gravity.START);labels.addView(title,-1,-2);
  if(!info.isEmpty()){TextView desc=u.label(info,14,u.sub);desc.setGravity(Gravity.START);desc.setPadding(0,u.dp(3),0,0);labels.addView(desc,-1,-2);}
  u.add(r,labels,1,-2,0);group.addView(r,-1,-2);
  r.setBackground(new RippleDrawable(ColorStateList.valueOf(0x225678ac),null,u.box(0xffffffff,0)));return r;
 }
 void action(String s,Runnable f){
  String[] parts=s.split(" *· *",2);LinearLayout r=row(parts[0],parts.length==2?parts[1]:"");
  r.addView(u.label("›",24,u.sub));r.setOnClickListener(v->f.run());
 }
 void toggle(String k,boolean def){toggle(k,def,"");}
 void toggle(String k,boolean def,String info){
  LinearLayout r=row(k,info);
  Switch sw=new Switch(this){
   final android.graphics.Paint paint=new android.graphics.Paint(1);
   float progress;
   android.animation.ValueAnimator animator;
   public void setChecked(boolean value){
    boolean animate=isLaidOut()&&value!=isChecked();
    super.setChecked(value);
    if(animator!=null)animator.cancel();
    if(!animate){progress=value?1:0;invalidate();return;}
    animator=android.animation.ValueAnimator.ofFloat(progress,value?1:0);
    animator.setDuration(150);
    animator.addUpdateListener(a->{progress=(float)a.getAnimatedValue();invalidate();});
    animator.start();
   }
   public void draw(android.graphics.Canvas c){
    float top=(getHeight()-u.dp(30))/2f;
    paint.setColor(android.graphics.Color.rgb(
     (int)((u.dark?87:188)*(1-progress)+38*progress),
     (int)((u.dark?89:191)*(1-progress)+176*progress),
     (int)((u.dark?96:201)*(1-progress)+91*progress)));
    c.drawRoundRect(0,top,getWidth(),top+u.dp(30),u.dp(15),u.dp(15),paint);
    paint.setColor(0xffffffff);
    c.drawCircle(u.dp(15)+progress*(getWidth()-u.dp(30)),getHeight()/2f,u.dp(12),paint);
   }
  };
  sw.setChecked(u.p.getBoolean(k,def));sw.setContentDescription(k);
  sw.setOnCheckedChangeListener((v,b)->u.p.edit().putBoolean(k,b).apply());r.addView(sw,u.dp(50),u.dp(44));
  r.setOnClickListener(v->sw.toggle());
 }
 void choice(String k,String... options){
  int n=u.p.getInt(k,0);
  LinearLayout r=row(k,"");
  TextView value=u.label(options[n]+"  ›",14,u.ink);value.setBackground(u.box(u.dark?0xff303036:0xffeff1f8,18));value.setPadding(u.dp(12),u.dp(7),u.dp(12),u.dp(7));r.addView(value);

  r.setOnClickListener(v->{
   int offset=((ScrollView)list.getParent()).getScrollY();
   new AlertDialog.Builder(this,u.dark?AlertDialog.THEME_DEVICE_DEFAULT_DARK:AlertDialog.THEME_DEVICE_DEFAULT_LIGHT).setTitle(k).setSingleChoiceItems(options,n,(d,i)->{
    u.p.edit().putInt(k,i).apply();d.dismiss();draw();ScrollView scroll=(ScrollView)list.getParent();scroll.post(()->scroll.scrollTo(0,offset));
   }).show();
  });
 }
}
