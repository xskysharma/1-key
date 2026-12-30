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
 public void onCreate(Bundle b){super.onCreate(b);if(getIntent().getBooleanExtra("preferences",false))tab=getIntent().getIntExtra("section",5);draw();}
 protected void onNewIntent(Intent intent){
  super.onNewIntent(intent);setIntent(intent);
  if(intent.getBooleanExtra("preferences",false)||intent.getBooleanExtra("languages",false)){
   getSystemService(InputMethodManager.class).hideSoftInputFromWindow(getWindow().getDecorView().getWindowToken(),0);
   tab=intent.getBooleanExtra("preferences",false)?intent.getIntExtra("section",5):2;draw();
  }
 }
 void draw(){
  if(tab<0||tab>11)tab=5;u=new Style(this);group=null;
  LinearLayout root=u.line(true);root.setBackgroundColor(u.bg);root.setPadding(u.dp(14),0,u.dp(14),u.dp(10));
  root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(u.dp(14)+i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),u.dp(14)+i.getSystemWindowInsetRight(),u.dp(10)+i.getSystemWindowInsetBottom());return i;});
  getWindow().getDecorView().setSystemUiVisibility(u.dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
  ScrollView sc=new ScrollView(this);list=u.line(true);sc.addView(list);sc.setVerticalScrollBarEnabled(false);
  String[] titles={"Setup","Layout","Typing","Privacy","About","1-key settings","Theme","Glide typing","Clipboard","Emojis, stickers and GIFs","Corrections and suggestions","Voice typing"};
  LinearLayout header=u.line(false);
  if(tab==0)header.addView(u.logo(),u.dp(48),u.dp(48));
  else{
   TextView back=u.button("←",this::back);back.setTextSize(24);back.setBackground(u.raised(u.dark?0xff303143:0xffe0e2ef,26));back.setContentDescription("Back");header.addView(back,u.dp(42),u.dp(42));
  }
  TextView h=u.label(tab==0?"1-key":tab==1?"Preferences":titles[tab],24,u.ink);h.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
  h.setSingleLine();h.setAutoSizeTextTypeUniformWithConfiguration(14,24,1,android.util.TypedValue.COMPLEX_UNIT_SP);
  u.add(header,h,1,-1,14);u.add(root,header,0,u.dp(72),2);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
  if(getIntent().getBooleanExtra("languages",false)){getIntent().removeExtra("languages");root.post(this::languages);}
  if(tab==5||tab==2){
   section("");action("Languages · "+Languages.name(u.p.getString("locale","mix")),this::languages);
   action("Preferences",()->select(1));action("Theme",()->select(6));
   section("");action("Corrections and suggestions",()->select(10));action("Glide typing",()->select(7));
   action("Voice typing",()->select(11));action("Emojis, stickers and GIFs",()->select(9));section("");action("Clipboard",()->select(8));
   action("Privacy",()->select(3));action("About",()->select(4));
  }else if(tab==11){
   section("");toggle("Voice typing",true,"Show the microphone in the toolbar");
   action("Manage voice keyboards",()->startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
   note("The microphone switches to an enabled voice keyboard. Its provider handles audio and may use the network. Voice input is hidden in private fields.");
  }else if(tab==6){
   section("My themes");action("Save current theme",()->{u.p.edit().putInt("savedAccent",u.p.getInt("Accent",-1)).putInt("savedTheme",u.p.getInt("Theme",0)).apply();draw();});
   if(u.p.contains("savedTheme"))action("Apply saved theme",()->{u.p.edit().putInt("Accent",u.p.getInt("savedAccent",-1)).putInt("Theme",u.p.getInt("savedTheme",0)).apply();draw();});
   section("Surfaces");themes(10,"White","Pure black","Dark");themes(13,"Grey","Off-white","Cream");themes(16,"Soft cherry","Soft mustard");
   section("Accent colour");accents();
   section("Default");themes(0,"System auto","Light","Graphite");
   section("Colours");themes(3,"Forest","Lagoon","Clay");themes(6,"Iris","Leaf","Rose");themes(9,"Ocean");
   section("Appearance");toggle("Key outlines",true);toggle("Raised keys",true);
  }else if(tab==7){
   section("");toggle("Glide typing",true,"Glide your finger from letter to letter");
   toggle("Glide trail",true,"Show how your finger moves across the keyboard");
   toggle("Glide delete",true,"Drag left from Delete to preview more words. Lift to erase.");
   toggle("Glide cursor control",true,"Slide across the space bar to move the cursor");
   choice("Cursor speed","Normal","Fast","Precise");
  }else if(tab==8){
   section("");toggle("Paste shortcut",true,"Open the clipboard from the toolbar");
   toggle("Session clips",false,"Keep plain text clips you open until you leave the field. Sensitive clips are excluded.");
   choice("Keep clips for","1 hour","5 minutes","15 minutes","30 minutes");
   note("Private fields disable clipboard tools. This setting cannot delete Android’s system clipboard.");
  }else if(tab==9){
   section("Layout");toggle("Emoji fast-access row",false,"Show popular emoji above the keys");
   toggle("Emoji in symbols keyboard",false);toggle("Emoji key",true);
   LinearLayout sample=u.line(false);u.add(group,sample,0,u.dp(56),4);
   SeekBar size=new SeekBar(this);size.setMax(6);
   size.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
    public void onStartTrackingTouch(SeekBar b){}
    public void onStopTrackingTouch(SeekBar b){}
    public void onProgressChanged(SeekBar b,int n,boolean user){
     int px=20+n*2;u.p.edit().putInt("emojiSize",px).apply();
     sample.removeAllViews();for(String e:"😂 😘 😀 ❤️ 😭 😍 😎 🔥".split(" "))u.add(sample,EmojiArt.tile(u,e,px),1,-1,0);
    }
   });
   size.setProgress(u.p.getInt("emojiSize",26)/2-10);u.add(group,size,0,u.dp(46),8);
   u.add(group,u.button("Use default",()->size.setProgress(3)),0,-2,10);
   note("Tap a face to insert it. Hold it for its name. GIFs and stickers use your own images in compatible apps.");
  }else if(tab==10){
   section("");toggle("Auto-correction",true,"Correct on Space. Tap Delete to undo.");
   toggle("Suggestions",true,"Show word and phrase suggestions");toggle("Double-space full stop",true);
   note("English and Hinglish support glide and correction. Hold Space to change languages.");
  }else if(tab==0){
   section("");action("1-key settings",()->select(5));
   section("Try it here");
   EditText e=new EditText(this);e.setHint("Type kaise or hello…");e.setTextColor(u.ink);e.setHintTextColor(u.sub);e.setSaveEnabled(false);e.setBackground(u.box(u.key,20));e.setPadding(u.dp(16),0,u.dp(16),0);u.add(list,e,0,u.dp(92),4);
   section("Get started");
   action("Enable 1-key",()->startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
   action("Choose keyboard",()->getSystemService(InputMethodManager.class).showInputMethodPicker());
   note("Hold the space bar for languages. Drag the space bar to move the cursor. Hold a top-row letter for a number. Double-tap Shift for capitals. Select a phrase and tap the four squares for writing tools.");
  }else if(tab==1){
   section("Appearance");
   action("Theme",()->select(6));
   choice("Touch response","Balanced","Steady","Strict taps");
   note("Steady gives you taller keys and longer holds. Strict taps keeps the first key and turns off glide typing, flicks, cursor swipes and automatic corrections.");
   choice("Height","Balanced","Short","Tall");
   choice("Letters","Regular","Large","Small");
   toggle("Key outlines",true);
   section("Keys");
   choice("Reach","Auto","Left","Right","Full","Split","Floating");
   toggle("Number row",false);
   toggle("Password numbers",true,"Show a number row in password fields");
   toggle("Emoji key",true,"Open the emoji picker with a dedicated key");toggle("Comma key",true,"Hold for Settings or slide right for one-handed mode");toggle("Full stop key",true);
   section("Shortcuts");
   toggle("Double-space full stop",true,"Double-tap Space to enter a full stop and a space");
   toggle("Auto-space after punctuation",false);
   toggle("Auto-switch after apostrophes",true,"Return to letters after typing an apostrophe");
   toggle("Hold for numbers",true,"Hold a top-row letter to type a number");
   toggle("Hold for symbols",false,"Hold a middle or bottom row letter");
   toggle("Flick symbols",false,"Pull a letter down to enter its alternate character");
   choice("Flick sensitivity","Normal","Sensitive","Firm");
   section("Key tap");toggle("Sound",false,"Play a click when tapping keys");
   toggle("Press feedback",true,"Highlight each key as you touch it");
   toggle("Haptics",true,"Follow your phone’s vibration settings");
   choice("Tap feel","Keyboard","Light tick","Firm");
   choice("Hold time","300 ms","250 ms","500 ms","420 ms");
   note("Auto splits the keyboard on wide screens. Short screens use a lower height limit.");
  }else if(tab==4){about();}else{
   section("On this device");toggle("Private mode",false);
   note("Typing and predictions run locally. The updater uses internet access for manual GitHub checks and downloads. No adverts or analytics. Private mode hides suggestions and disables writing tools. Password fields automatically use private mode.");
   note("Search opens DuckDuckGo in your browser only when you submit. Translation uses the system on-device provider where available.");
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
  if(tab<5)u.add(root,nav,0,-2,3);setContentView(root);
 }
 float startX,startY;boolean swiping;
 void select(int index){
  if(index==tab||index<0||index>=12)return;
  int direction=index>tab?1:-1;
  tab=index;draw();list.setTranslationX(direction*u.dp(28));list.setAlpha(.55f);
  list.animate().translationX(0).alpha(1).setDuration(180).start();
 }
 public boolean dispatchTouchEvent(MotionEvent e){
  int action=e.getActionMasked();
  if(action==MotionEvent.ACTION_DOWN){startX=e.getX();startY=e.getY();swiping=false;}
  if(tab<5&&action==MotionEvent.ACTION_MOVE&&!swiping&&e.getPointerCount()==1){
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
 void back(){if(tab==0)finish();else select(tab==5||tab==2?0:5);}
 public void onBackPressed(){back();}
 void accents(){
  String[] names={"Denim","Blue","Indigo","Violet","Plum","Berry","Cherry","Red","Rust","Amber","Mustard","Olive","Leaf","Jade","Teal","Cyan","Ocean","Slate","Cocoa","Carbon"};
  for(int row=0;row<4;row++){
   LinearLayout line=u.line(false);u.add(group,line,0,u.dp(56),1);
   for(int col=0;col<5;col++){
    int index=row*5+col;
    boolean chosen=u.p.getInt("Accent",-1)==index;
    TextView pick=u.label(chosen?"✓":"",20,-1);pick.setContentDescription(names[index]);pick.setSelected(chosen);
    pick.setBackground(u.box(Style.accents[index],28));
    pick.setOnClickListener(v->accent(index));u.add(line,pick,1,-1,4);
   }
  }
  action("Use theme accent",()->accent(-1));
 }
 void accent(int n){
  int pos=((View)list.getParent()).getScrollY();
  u.p.edit().putInt("Accent",n).apply();draw();
  list.post(()->((View)list.getParent()).scrollTo(0,pos));
 }
 void themes(int start,String... names){
  LinearLayout line=u.line(false);u.add(group,line,0,u.dp(108),4);
  int[] fills={0xffd7dce5,0xffedf0fc,0xff222329,0xff143731,0xff00776b,0xff964d35,0xff74529e,0xff388947,0xffb72f47,0xff1865ad};
  for(int j=0;j<3;j++){
   int i=j+start;if(j>=names.length){u.add(line,new View(this),1,-1,4);continue;}
   LinearLayout tile=u.line(true);boolean checked=i==u.p.getInt("Theme",0);
   LinearLayout preview=u.line(true);GradientDrawable bg=u.raised(i>=10?Style.bases[i-10]:fills[i],18);boolean pale=i<2||i==10||i>12;bg.setStroke(u.dp(checked?3:1),checked?(pale?u.accent:0xffafceff):0x44888899);preview.setBackground(bg);
   preview.addView(u.label(checked?"✓":"",23,pale?0xff202532:0xffffffff),-1,u.dp(38));
   LinearLayout bar=u.line(false);for(int n:new int[]{1,1,4,1}){View v=new View(this);v.setBackground(u.box(pale?u.accent:0xaaffffff,4));u.add(bar,v,n,u.dp(9),2);}
   u.add(preview,bar,0,u.dp(15),4);tile.addView(preview,-1,u.dp(70));tile.addView(u.label(names[j],12,u.ink),-1,u.dp(24));
   tile.setOnClickListener(v->{u.p.edit().putInt("Theme",i).apply();draw();});u.add(line,tile,1,-1,4);
  }
 }
 void updates(){startActivity(new Intent(this,Updates.class));}
 void about(){
  LinearLayout card=u.line(true);
  GradientDrawable glass=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff0d4745,0xff101b27});
  glass.setCornerRadius(u.dp(28));glass.setStroke(u.dp(1),0xff41756e);
  card.setBackground(glass);card.setPadding(u.dp(14),u.dp(18),u.dp(14),u.dp(19));
  ImageView hero=u.logo();hero.setBackground(u.box(0xffeaf0f6,23));hero.setClipToOutline(true);card.addView(hero,u.dp(146),u.dp(146));
  TextView title=u.label("Version 1.0.10",17,0xffffffff);title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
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
  TextView heading=u.label(title,15,u.dark?u.sub:u.accent);heading.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
  heading.setGravity(Gravity.START);heading.setPadding(u.dp(12),u.dp(19),0,u.dp(9));if(!title.isEmpty())list.addView(heading,-1,-2);else list.addView(new View(this),-1,u.dp(tab==5?29:15));
  group=u.line(true);group.setBackground(u.raised(u.dark?u.key:0xfffafafe,23));group.setElevation(u.dp(1));group.setClipToOutline(true);list.addView(group,-1,-2);
 }
 String icon(String k){
  if(k.startsWith("Voice"))return "Voice";
  if(k.startsWith("Language"))return "Language";
  if(k.startsWith("Glide")||k.startsWith("Cursor"))return "Glide";
  if(k.contains("Paste")||k.contains("Clipboard"))return "Paste";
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
   LinearLayout.LayoutParams line=new LinearLayout.LayoutParams(-1,1);line.height=u.dp(2);group.addView(divider,line);
  }
  LinearLayout r=u.line(false);r.setMinimumHeight(u.dp(80));r.setPadding(u.dp(13),u.dp(11),u.dp(14),u.dp(11));
  KeyIcon badge=new KeyIcon(this,icon(k),u.sub);badge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
  GradientDrawable tile=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0xff45505b,0xff20252c});
  tile.setCornerRadius(u.dp(11));tile.setStroke(u.dp(1),0xff646b75);
  if(tab==2||tab==5||tab==0||tab==3||tab==4)r.addView(badge,u.dp(42),u.dp(31));
  LinearLayout labels=u.line(true);labels.setPadding(u.dp(tab==5||tab==2?18:4),0,u.dp(8),0);
  TextView title=u.label(k,17,u.ink);title.setGravity(Gravity.START);labels.addView(title,-1,-2);
  if(!info.isEmpty()){TextView desc=u.label(info,15,u.sub);desc.setGravity(Gravity.START);desc.setPadding(0,u.dp(3),0,0);labels.addView(desc,-1,-2);}
  u.add(r,labels,1,-2,0);group.addView(r,-1,-2);
  r.setBackground(new RippleDrawable(ColorStateList.valueOf(0x225678ac),null,u.box(0xffffffff,0)));return r;
 }
 void action(String s,Runnable f){
  String[] parts=s.split(" *· *",2);LinearLayout r=row(parts[0],parts.length==2?parts[1]:"");
  if(tab!=5&&tab!=2)r.addView(u.label("›",24,u.sub));r.setOnClickListener(v->f.run());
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
     (int)((u.dark?87:188)*(1-progress)+70*progress),
     (int)((u.dark?89:191)*(1-progress)+98*progress),
     (int)((u.dark?96:201)*(1-progress)+140*progress)));
    c.drawRoundRect(0,top,getWidth(),top+u.dp(30),u.dp(15),u.dp(15),paint);
    paint.setColor(0xffffffff);
    c.drawCircle(u.dp(15)+progress*(getWidth()-u.dp(30)),getHeight()/2f,u.dp(12),paint);
    paint.setColor(0xff47628b);paint.setTextSize(u.dp(15));paint.setTextAlign(android.graphics.Paint.Align.CENTER);
    c.drawText(progress>.5?"✓":"×",u.dp(15)+progress*(getWidth()-u.dp(30)),getHeight()/2f+u.dp(5),paint);
   }
  };
  sw.setChecked(u.p.getBoolean(k,def));sw.setContentDescription(k);
  sw.setOnCheckedChangeListener((v,b)->u.p.edit().putBoolean(k,b).apply());r.addView(sw,u.dp(50),u.dp(44));
  r.setOnClickListener(v->sw.toggle());
 }
 void choice(String k,String... options){
  int n=u.p.getInt(k,k.equals("Hold time")?3:0);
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
