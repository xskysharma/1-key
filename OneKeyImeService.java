package com.onewave.onekey.service;
import android.inputmethodservice.InputMethodService;
import android.os.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import android.text.InputType;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import com.onewave.onekey.*;
import java.util.*;
import static android.view.KeyEvent.*;
public class OneKeyImeService extends InputMethodService {
 static {System.loadLibrary("keys");}
 private native String predict(String s,int mode);
 Style u;
 FrameLayout frame;
 LinearLayout board,strip;
 boolean locked,numeric,caps,shift,symbols,alt;
 int page,action,rowH,toolbar,language;
 long lastShift,lastSpace;
 String token="",selected="",locale="mix",before="",after="";
 String[] alphabet={},dictionary={};
 int sheet;
 boolean nativePage;
 final ArrayList<Touch> active=new ArrayList<>();
 final Path trail=new Path();
 final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
 long lastUpdate;
 String[] glideChoices={};
 String inserted="";
 void clearUndo(){before=after=inserted="";glideChoices=new String[0];}
 void chooseLanguage(){
  startActivity(new Intent(this,Studio.class).putExtra("languages",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP));
 }
 void resetTouches(){
  for(Touch touch:active){touch.held=true;timer.removeCallbacks(touch.hold);timer.removeCallbacks(touch.repeat);}
  active.clear();trail.reset();if(frame!=null)frame.invalidate();
 }
 void loadLanguage(){
  locale=u.p.getString("locale",pref("Language")==1?"en":"mix");
  language=locale.equals("mix")?0:4;
  nativePage=!locale.equals("en")&&!locale.equals("mix");
  sheet=0;
  alphabet=nativePage?Languages.rows(this,locale):new String[0];
  if(alphabet.length==0)nativePage=false;
  dictionary=nativePage?Languages.read(this,Locale.forLanguageTag(locale).getLanguage()+".txt").split("\n"):new String[0];
 }
 String localWords(String text){
  if(token.length()<2)return "";
  String lower=token.toLowerCase(Locale.forLanguageTag(locale));
  ArrayList<String> hit=new ArrayList<>();
  for(String w:dictionary)if(w.startsWith(lower)&&!w.equals(lower)){hit.add(w);if(hit.size()==3)break;}
  return android.text.TextUtils.join("|",hit);
 }
 void alphabetRows(){
  int offset=sheet*27;
  for(int r=0;r<3;r++){
   int width=new int[]{10,9,8}[r];
   StringBuilder row=new StringBuilder();
   for(int j=0;j<width;j++,offset++){
    if(j>0)row.append(' ');
    row.append(alphabet[offset%alphabet.length]);
   }
   if(r==2)row.append(" ⌫");
   row(row.toString());
  }
  row("?123 ⇧ "+(alphabet.length>27?"→":"☺")+" SPACE . ↵");
 }
 void feedback(View v,boolean down){
  v.setPressed(down && on("Press feedback"));
 }
 int halfPitch;
 boolean strict(){return pref("Touch response")==2;}
 boolean steady(){return pref("Touch response")==1;}
 // Raw-input editors and some custom fields only accept key events.
 void typeText(InputConnection ic,String value){
  EditorInfo info=getCurrentInputEditorInfo();
  boolean raw=info!=null&&info.inputType==InputType.TYPE_NULL;
  if(!raw&&ic.commitText(value,1))return;
  KeyEvent[] events=KeyCharacterMap.load(KeyCharacterMap.VIRTUAL_KEYBOARD).getEvents(value.toCharArray());
  if(events!=null){for(KeyEvent event:events)ic.sendKeyEvent(event);}
  else if(raw)ic.commitText(value,1);
 }
 boolean password;
 final Handler timer=new Handler(Looper.getMainLooper());
 final ArrayList<TextView> keys=new ArrayList<>();
 final int[] location=new int[2];
 int pref(String k){return u.p.getInt(k,0);}
 boolean on(String k){return u.p.getBoolean(k,true);}
 public boolean onEvaluateFullscreenMode(){return false;}
 public View onCreateInputView(){
  frame=new FrameLayout(this){
   protected void dispatchDraw(Canvas c){
    super.dispatchDraw(c);
    if(!trail.isEmpty()){pen.setColor(u.dark?Style.mix(u.accent,0xffffffff,50):u.accent);pen.setStrokeWidth(u.dp(5));pen.setStrokeJoin(Paint.Join.ROUND);pen.setStrokeCap(Paint.Cap.ROUND);pen.setStyle(Paint.Style.STROKE);c.drawPath(trail,pen);}
   }
   public boolean dispatchTouchEvent(MotionEvent e){
    if(page==1&&!locked){
     if(e.getActionMasked()==0){startMenu=e.getX();startMenuY=e.getY();}
     if(e.getActionMasked()==1&&Math.abs(startMenu-e.getX())>Math.max(u.dp(48),Math.abs(startMenuY-e.getY())*1.4f)){
      MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(3);super.dispatchTouchEvent(cancel);cancel.recycle();turn();return true;
     }
    }
    if(e.getActionMasked()==MotionEvent.ACTION_POINTER_DOWN){
     for(Touch t:new ArrayList<>(active))t.flush();
    }
    return super.dispatchTouchEvent(e);
   }
  };
  frame.setOnApplyWindowInsetsListener((v,i)->{
   v.setPadding(i.getSystemWindowInsetLeft(),0,i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
  frame.addOnLayoutChangeListener((v,l,t,r,b,x,y,z,w)->{if(r-l!=z-x && isInputViewShown())v.post(()->{if(v==frame && isInputViewShown())draw();});});
  return frame;
 }
 public void onStartInputView(EditorInfo info,boolean restarting){
  super.onStartInputView(info,restarting);
  timer.removeCallbacks(redraw);
  clearSession();
  u=new Style(this);
  int type=info.inputType,cls=type&15,var=type&4080;
  numeric=cls==2||cls==3||cls==4;
  password=cls==1&&(var==128||var==144||var==224);
  locked=cls!=1 || var==128 || var==144 || var==224 || var==32 || var==208 || var==16 ||
    (type&InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)!=0 || (info.imeOptions&EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING)!=0 || u.p.getBoolean("Private mode",false);
  action=(info.imeOptions&EditorInfo.IME_FLAG_NO_ENTER_ACTION)!=0?1:info.imeOptions&255;
  shift=!locked && (type&InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)!=0 && info.initialSelStart==0;
  caps=symbols=alt=false;clearUndo();loadLanguage();page=0;lastShift=lastSpace=0;selected=token="";draw();
 }
 public void onFinishInputView(boolean finishing){
  clearSession();resetTouches();clearUndo();timer.removeCallbacksAndMessages(null);selected=token="";keys.clear();if(frame!=null)frame.removeAllViews();strip=null;super.onFinishInputView(finishing);
 }
 void draw(){
  if(frame==null || u==null)return;
  timer.removeCallbacksAndMessages(null);
  if(session!=null)session.cancel();
  resetTouches();frame.removeAllViews();keys.clear();strip=null;frame.setBackgroundColor(u.bg);
  float density=getResources().getDisplayMetrics().density;
  int width=frame.getWidth()-frame.getPaddingLeft()-frame.getPaddingRight();
  if(width<=0)width=getMaxWidth();
  float dp=width/density;
  int height=getResources().getConfiguration().screenHeightDp;
  boolean numbers=!nativePage && !numeric && !symbols && (u.p.getBoolean("Number row",false)||password&&u.p.getBoolean("Password numbers",true));
  int count=numbers?5:4;
  toolbar=u.dp(height<450?40:49);
  rowH=Math.min(u.dp(steady()?66:new int[]{57,49,64}[pref("Height")]),Math.max(u.dp(30),(u.dp(height*(height<480?.59f:.44f))-toolbar)/count));
  int reach=pref("Reach");
  int span=reach==5?Math.min(width,u.dp(322)):reach==1||reach==2?Math.min(width,Math.max(u.dp(300),Math.min(u.dp(360),(int)(width*.81)))):width;
  mapped=false;board=u.line(true);board.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->mapped=false);board.setPadding(0,0,0,0);board.setMotionEventSplittingEnabled(true);
  frame.addView(board,new FrameLayout.LayoutParams(span,-2,reach==1?Gravity.LEFT:reach==2?Gravity.RIGHT:Gravity.CENTER_HORIZONTAL));
  if(page==0&&!locked&&query==null&&!numeric&&u.p.getBoolean(symbols?"Emoji in symbols keyboard":"Emoji fast-access row",false))emojiRow(board);
  if(reach==5){
   board.setBackground(u.raised(u.bg,18));board.setElevation(u.dp(4));
   TextView handle=u.label("━━━━",15,u.sub);handle.setContentDescription("Move keyboard");board.addView(handle,-1,u.dp(28));
   handle.setOnTouchListener(new View.OnTouchListener(){float origin;public boolean onTouch(View v,MotionEvent e){if(e.getActionMasked()==0)origin=e.getRawX()-board.getTranslationX();float limit=(frame.getWidth()-board.getWidth())/2f;mapped=false;board.setTranslationX(Math.max(-limit,Math.min(limit,e.getRawX()-origin)));return true;}});
  }
  strip=u.line(false);board.addView(strip,-1,toolbar);refresh();
  if(page!=0){panel(count*rowH);return;}
  if(numeric){row("1 2 3 -");row("4 5 6 SPACE");row("7 8 9 ⌫");row(", 0 . ↵");return;}
  if(nativePage&&!symbols){alphabetRows();return;}
  if(numbers)row("1 2 3 4 5 6 7 8 9 0");
  if(symbols){
   row(alt?"~ ` | • √ π ÷ × ¶ Δ":"1 2 3 4 5 6 7 8 9 0");
   row(alt?"£ € ¥ ¢ ° ^ _ { } \\":"@ # ₹ $ % & - + ( )");
   row(alt?"=/< [ ] < > © ® ™ ⌫":"=/< * \" ' : ; ! ? ⌫");
  }else{
   row("q w e r t y u i o p");row("a s d f g h j k l");row("⇧ z x c v b n m ⌫");
  }
  row((symbols?"ABC":"?123")+(on("Comma key")?" ,":"")+(on("Emoji key")?" ☺":"")+" SPACE"+(on("Full stop key")?" .":"")+" ↵");
 }
 void row(String data){
  LinearLayout l=u.line(false);l.setMotionEventSplittingEnabled(true);board.addView(l,-1,rowH);
  String[] names=data.split(" ");
  boolean split=(pref("Reach")==4&&frame.getWidth()>u.dp(405)) || (pref("Reach")==0&&frame.getWidth()>=u.dp(595));
  
  halfPitch=Math.round((board.getLayoutParams().width)/(split?24f:20f));
  for(int i=0;i<names.length;i++){
   String s=names[i];
   if(split && i==names.length/2 && !data.contains("SPACE"))u.add(l,new View(this),2,-1,0);
   if(split && s.equals("SPACE")){cell(l,s,1.65f);u.add(l,new View(this),2,-1,0);cell(l,s,1.65f);continue;}
   boolean edge=data.startsWith("a ")&&(i==0||i==names.length-1);
   cell(l,s,numeric?1:edge?1.5f:s.equals("SPACE")?4:s.equals("⌫")||s.equals("⇧")||s.equals("↵")||s.equals("ABC")||s.equals("?123")||s.equals("=/<")?1.5f:1);
   if(edge){View v=l.getChildAt(l.getChildCount()-1);v.setPadding(i==0?halfPitch:0,0,i==0?0:halfPitch,0);}
  }
  
 }
 String enter(){switch(action){case 2:return "Go";case 3:return "Go";case 4:return "➤";case 5:return "⇥";case 6:return "✓";case 7:return "⇤";default:return "↲";}}
 void cell(LinearLayout l,String s,float w){
  boolean space=s.equals("SPACE"),go=s.equals("↵"),special=!space&&w>1&&!s.equals("a")&&!s.equals("l");
  String title=numeric&&space?"␣":s.equals("☺")?"☺︎":space?(nativePage?locale.toUpperCase(Locale.ROOT)+"   "+(sheet+1)+"/"+((alphabet.length+26)/27):language==0?"EN  ·  हि":"English"):go?enter():s.equals("⇧")&&caps?"⇪":s;
  TextView t=u.label(title,space?13:s.length()>1||title.equals("Go")?15:new int[]{steady()?27:24,27,21}[pref("Letters")],go?0xffffffff:space?u.sub:u.ink);
  int digit="qwertyuiop".indexOf(s);
  if(digit>=0&&on("Hold for numbers")&&!nativePage&&!symbols&&rowH>=u.dp(46)&&!(u.p.getBoolean("Number row",false)||password&&u.p.getBoolean("Password numbers",true))){
   String hint=String.valueOf((digit+1)%10);
   t=new TextView(this){
    final Paint small=new Paint(1);
    protected void onDraw(Canvas canvas){
     super.onDraw(canvas);small.setTextAlign(Paint.Align.RIGHT);small.setColor(u.sub);small.setTextSize(u.dp(11));
     canvas.drawText(hint,getScrollX()+getWidth()-u.dp(5),getScrollY()+u.dp(13),small);
    }
   };
   t.setGravity(Gravity.CENTER);t.setText(title);t.setTextColor(u.ink);t.setTextSize(new int[]{steady()?27:24,27,21}[pref("Letters")]);t.setIncludeFontPadding(false);
  }
  if(space&&!numeric&&!nativePage)t.setText("");
  if("⇧⌫↵☺".contains(s)){
   String icon=go?(inline?"Done":action==3?"Search":action==6?"Done":action>=2?"Next":"↵"):s;
   t=new KeyIcon(this,icon,go&&!u.dark?0xff46516b:u.ink);
  }
  if(!(t instanceof KeyIcon))t.setAutoSizeTextTypeUniformWithConfiguration(10,Math.round(t.getTextSize()/getResources().getDisplayMetrics().scaledDensity),1,android.util.TypedValue.COMPLEX_UNIT_SP);
  t.setSoundEffectsEnabled(false);t.setTag(s);t.setClickable(true);t.setFocusable(true);t.setContentDescription(space?"Space":go?"Enter":s.equals("⌫")?"Delete":s.equals("⇧")?"Shift":s);
  t.setOnClickListener(v->tap(s));
  if(s.matches("[a-z]")||nativePage&&Character.isLetter(s.charAt(0))){keys.add(t);if(shift||caps)t.setText(s.toUpperCase(Locale.ROOT));}
  if(s.equals("⇧")){keys.add(t);if(shift||caps)t.setText("▲");}
  int color=go||special||s.equals(",")||s.equals(".")?u.tint:on("Key outlines")||space?u.key:u.bg;
  int radius=numeric?30:go||s.equals("ABC")||s.equals("?123")?25:space?6:6;
  StateListDrawable surface=new StateListDrawable();
  surface.addState(new int[]{android.R.attr.state_pressed},u.box(u.dark?u.accent:Style.mix(u.accent,0xffffffff,63),radius));
  surface.addState(new int[]{},on("Raised keys")?u.raised(color,radius):u.box(color,radius));
  int gap=u.dp(steady()?1.6f:2.35f);
  t.setBackground(new InsetDrawable(surface,gap+(w>1&&s.equals("a")?halfPitch:0),u.dp(5),gap+(w>1&&s.equals("l")?halfPitch:0),u.dp(5)));
  t.setPadding(0,0,0,0);
  t.setOnTouchListener(new Touch(s));u.add(l,t,w,-1,0);
 }
 void updateShift(){
  for(TextView t:keys){String s=(String)t.getTag();t.setText(s.equals("⇧")?(caps?"⇪":shift?"▲":"⇧"):shift||caps?s.toUpperCase(Locale.ROOT):s);}
 }
 void tool(String s,Runnable f,float weight){
  if(s.equals("Settings")){
   KeyIcon gear=new KeyIcon(this,"Settings",u.ink);
   gear.setBackground(new InsetDrawable(u.box(u.key,28),u.dp(6)));
   gear.setOnClickListener(v->studio());strip.addView(gear,u.dp(48),toolbar);return;
  }
  TextView t=u.button(s,f);
  if(Arrays.asList("Settings","Tools","Search","Proofread","Paste","⌫","Edit","Language","☺").contains(s)){
   t=new KeyIcon(this,s,u.ink);t.setOnClickListener(v->f.run());
  }t.setMinHeight(0);t.setBackground(null);t.setTextSize(16);t.setSingleLine();t.setEllipsize(android.text.TextUtils.TruncateAt.END);u.add(strip,t,weight,-1,1);
 }
 void go(int p){if(p!=1&&p!=0)clearUndo();page=p;draw();}
 void refresh(){
  if(strip==null)return;
  strip.removeAllViews();
  if(query!=null&&!locked){if(inline)translateBar();else searchBar();return;}
  if(page==1&&!locked){bar(true);return;}
  if(page!=0){tool("‹ ABC",()->go(0),1);strip.addView(u.label(new String[]{"","Tools","Emoji","Edit","Proofread","Translate","Reach","Clipboard","GIF","Sticker","More tools"}[page],16,u.ink),new LinearLayout.LayoutParams(0,-1,2));if(page==2)tool("⌫",()->tap("⌫"),1);else tool("⌄",this::hide,1);tool("Settings",this::studio,1);return;}
  
  TextView tools=new KeyIcon(this,"Tools",u.ink);tools.setOnClickListener(v->go(1));
  tools.setOnLongClickListener(v->{studio();return true;});strip.addView(tools,toolbar,toolbar);
  if(locked){
   tool("Private",this::studio,2);tool("Edit",()->go(3),1);tool("Language",this::chooseLanguage,1);tool("Settings",this::studio,1);return;
  }
  if(on("Suggestions") && glideChoices.length>1 && !inserted.isEmpty()){
   for(String candidate:glideChoices)tool(candidate,()->changeGlide(candidate),1);
   voiceKey();return;
  }
  String[] words={};
  if(!symbols && on("Suggestions") && getCurrentInputConnection()!=null){
   CharSequence cs=getCurrentInputConnection().getTextBeforeCursor(64,0);
   if(cs!=null){
    String text=cs.toString();int start=text.length();
    while(start>0&&(Character.isLetter(text.charAt(start-1))||Character.getType(text.charAt(start-1))==Character.NON_SPACING_MARK||Character.getType(text.charAt(start-1))==Character.COMBINING_SPACING_MARK))start--;
    token=text.substring(start);String result=nativePage?localWords(text):predict(text,language);
    if(!result.isEmpty())words=result.split("[|]");
   }
  }
  if(words.length==0){strip.removeAllViews();bar(false);return;}
  final String captured=token;
  for(int i=0;i<3;i++){
   if(i>0){View divider=new View(this);divider.setBackgroundColor(u.dark?0xff56565c:0xffb4b5be);strip.addView(divider,u.dp(1),u.dp(26));}
   String w=i<words.length?words[i]:"";
   if(!w.isEmpty()&&!captured.isEmpty()&&Character.isUpperCase(captured.charAt(0)))w=w.substring(0,1).toUpperCase(Locale.ROOT)+w.substring(1);
   final String candidate=w;
   TextView item=u.label(w,19,u.ink);item.setSingleLine();item.setAutoSizeTextTypeUniformWithConfiguration(11,19,1,android.util.TypedValue.COMPLEX_UNIT_SP);
   if(!w.isEmpty())item.setOnClickListener(v->replace(captured,candidate));
   u.add(strip,item,1,-1,2);
  }
  voiceKey();
 }
 void icon(String id,Runnable run,boolean edge,int colour){
  KeyIcon b=new KeyIcon(this,id,u.ink);b.setOnClickListener(v->run.run());
  if(colour!=0)b.setBackground(new InsetDrawable(u.box(colour,26),u.dp(6)));
  if(edge)strip.addView(b,toolbar,toolbar);else u.add(strip,b,1,-1,0);
  if(id.equals("Tools"))b.setOnLongClickListener(v->{studio();return true;});
 }
 void voiceKey(){if(!on("Voice typing")){icon("Settings",this::studio,true,u.key);return;}icon("Voice",this::voice,true,u.key);}
 void voice(){
  if(locked)return;
  InputMethodManager manager=getSystemService(InputMethodManager.class);
  if(Build.VERSION.SDK_INT>=28&&on("Voice typing")){
   for(InputMethodInfo ime:manager.getEnabledInputMethodList())
    for(InputMethodSubtype st:manager.getEnabledInputMethodSubtypeList(ime,true))
     if("voice".equals(st.getMode())){try{switchInputMethod(ime.getId(),st);return;}catch(RuntimeException ignored){break;}}
  }
  picker();
 }
 void bar(boolean open){
  icon(open?"Close":"Tools",()->{second=false;go(open?0:1);},true,open?u.tint:0);
  if(on("Paste shortcut"))icon("Paste",()->go(7),false,0);else icon("Search",()->{query="";go(0);},false,0);
  icon("Magic",()->review(false),false,0);icon("Translate",()->review(true),false,0);
  if(on("Voice typing"))voiceKey();else icon("Settings",this::studio,true,u.key);
 }
 void turn(){second=!second;draw();board.setTranslationX(u.dp(second?24:-24));board.animate().translationX(0).setDuration(155).start();}
 void replace(String was,String word){
  clearUndo();
  InputConnection ic=getCurrentInputConnection();if(ic==null||locked)return;
  if(!was.isEmpty()&&!was.contentEquals(String.valueOf(ic.getTextBeforeCursor(was.length(),0))))return;
  if(was.isEmpty()&&!android.text.TextUtils.isEmpty(ic.getSelectedText(0)))return;
  if(!was.isEmpty()&&Character.isUpperCase(was.charAt(0)))word=word.substring(0,1).toUpperCase(Locale.ROOT)+word.substring(1);
  ic.beginBatchEdit();try{if(was.isEmpty())typeText(ic,word+" ");else if(ic.deleteSurroundingText(was.length(),0)&&!ic.commitText(word+" ",1))ic.commitText(was,1);}finally{ic.endBatchEdit();}
  shift=false;updateShift();refresh();
 }
 void picker(){getSystemService(InputMethodManager.class).showInputMethodPicker();}
 void studio(){settings(5);}
 void settings(int section){hide();startActivity(new Intent(this,Studio.class).putExtra("section",section).putExtra("preferences",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP));}
 void hide(){requestHideSelf(0);}
 void panelRow(LinearLayout parent,String items,java.util.function.Consumer<String> handler){
  LinearLayout r=u.line(false);u.add(parent,r,1,0,0);
  for(String s:items.split("[|]")){TextView t=u.button(s,()->handler.accept(s));t.setMinHeight(0);t.setTextSize(page==2?22:14);u.add(r,t,1,-1,3);}
 }
 void review(boolean translation){
  if(locked||getCurrentInputConnection()==null)return;
  CharSequence s=getCurrentInputConnection().getSelectedText(0);
  if(translation&&android.text.TextUtils.isEmpty(s)){inline=true;query="";go(0);return;}
  selected=s==null||s.length()>1000?"":s.toString();go(translation?5:4);
 }
 void panel(int height){
  LinearLayout p=u.line(true);board.addView(p,-1,height);
  if(locked && (page==1||page==3)){
   panelRow(p,"Emoji|Settings|Switch",s->{if(s.equals("Emoji"))go(2);else if(s.equals("Settings"))studio();else picker();});
   panelRow(p,"←|↑|↓|→|⌫",s->sendDownUpKeyEvents(new int[]{21,19,20,22,67}[Arrays.asList("←","↑","↓","→","⌫").indexOf(s)]));
   panelRow(p,"ABC|Hide",s->{if(s.equals("ABC"))go(0);else hide();});
  }else if(page==1){
   grid(p);
  }else if(page==7&&!locked){clipboard(p);
  }else if(page==5&&!locked){translation(p);
  }else if(page==8||page==9){
   u.add(p,u.label("Copy a "+(page==8?"GIF":"sticker")+" to the system clipboard, then paste it into a compatible editor.",16,u.sub),1,0,16);
   panelRow(p,"Paste|Back",s->{if(s.equals("Paste")&&!locked)getCurrentInputConnection().performContextMenuAction(android.R.id.paste);go(0);});
  }else if(page==2){
   EmojiPanel.open(u,p,emoji->{InputConnection ic=getCurrentInputConnection();if(ic!=null)ic.commitText(emoji,1);});
  }else if(page==3){
   for(String items:new String[]{"All|Cut|Copy|Paste","Home|↑|End","←|↓|→|⌫"})panelRow(p,items,s->{
    int n=Arrays.asList("All","Cut","Copy","Paste").indexOf(s);
    if(n>=0)getCurrentInputConnection().performContextMenuAction(new int[]{android.R.id.selectAll,android.R.id.cut,android.R.id.copy,android.R.id.paste}[n]);
    else sendDownUpKeyEvents(new int[]{122,19,123,21,20,22,67}[Arrays.asList("Home","↑","End","←","↓","→","⌫").indexOf(s)]);
   });
  }else if(page==10){
   panelRow(p,"Search|Language|Switch",s->{if(s.equals("Search")){query="";go(0);}else if(s.equals("Switch"))picker();else chooseLanguage();});
   panelRow(p,"Clipboard|Preferences",s->{if(s.equals("Clipboard"))go(7);else settings(1);});
   panelRow(p,"Customise toolbar",s->settings(5));
  }else if(page==6){
   panelRow(p,"Balanced|Short|Tall",s->{u.p.edit().putInt("Height",Arrays.asList("Balanced","Short","Tall").indexOf(s)).apply();go(0);});
   for(String items:new String[]{"Auto|Full|Split","Left|Right"})panelRow(p,items,s->{u.p.edit().putInt("Reach",Arrays.asList("Auto","Left","Right","Full","Split").indexOf(s)).apply();go(0);});
  }else{
   String result=selected.isEmpty()?"":predict(selected,page==4?2:3);
   if(result.isEmpty()||result.equals(selected))u.add(p,u.label(selected.isEmpty()?"Select up to 1,000 characters first.":page==4?"No change suggested":"No offline phrase found",16,u.sub),1,0,4);
   else for(String text:page==4?new String[]{result}:result.split("[|]")){
    TextView t=u.button(text,()->{InputConnection ic=getCurrentInputConnection();if(ic!=null&&selected.equals(String.valueOf(ic.getSelectedText(0))))ic.commitText(text,1);selected="";go(0);});
    t.setEllipsize(android.text.TextUtils.TruncateAt.END);t.setMaxLines(3);u.add(p,t,1,0,4);
   }
  }
 }
 boolean inline;
 int sourceLang=0,targetLang=1;
 String[] langs={"en","hi","ru","fr","es","de","it","pt","ja","ko","ar","bn","zh","tr","ur"};
 void translateBar(){
  strip.setOrientation(LinearLayout.VERTICAL);
  strip.getLayoutParams().height=toolbar*2;
  LinearLayout top=u.line(false);strip.addView(top,-1,toolbar);
  top.addView(u.button("←",()->{inline=false;query=null;draw();}),toolbar,toolbar);
  for(int j=0;j<2;j++){
   boolean left=j==0;
   String label=new Locale(langs[left?sourceLang:targetLang]).getDisplayLanguage();
   TextView b=u.button(label,()->{if(left)sourceLang=(sourceLang+1)%langs.length;else targetLang=(targetLang+1)%langs.length;refresh();});
   b.setBackground(u.raised(u.tint,24));b.setSingleLine();u.add(top,b,1,-1,3);
   if(left)top.addView(u.button("⇄",()->{int a=sourceLang;sourceLang=targetLang;targetLang=a;refresh();}),toolbar,toolbar);
  }
  TextView input=u.button(query.isEmpty()?"Type to translate · Enter to insert":query,this::translateQuery);
  input.setSingleLine();input.setEllipsize(android.text.TextUtils.TruncateAt.START);
  input.setPadding(u.dp(14),0,u.dp(14),0);input.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
  GradientDrawable edge=u.box(u.key,25);edge.setStroke(u.dp(1),u.accent);input.setBackground(edge);strip.addView(input,-1,toolbar);
 }
 void translateQuery(){
  if(locked||!inline||query==null||query.trim().isEmpty())return;
  if(session!=null)session.cancel();
  CancellationSignal task=session=new CancellationSignal();
  String original=query;int from=sourceLang,to=targetLang;
  java.util.function.Consumer<String> done=value->{
   if(task.isCanceled()||locked||!inline||!original.equals(query)||from!=sourceLang||to!=targetLang)return;
   task.cancel();
   if(value.isEmpty()){Toast.makeText(this,"On-device translation unavailable for this pair",Toast.LENGTH_SHORT).show();return;}
   InputConnection ic=getCurrentInputConnection();if(ic!=null&&ic.commitText(value,1)){query=null;inline=false;go(0);}
  };
  timer.postDelayed(()->done.accept(""),10000);
  if(Build.VERSION.SDK_INT>=31)LocalTranslation.run(this,langs[from],langs[to],original,task,done);else done.accept("");
 }
 String query=null;
 CancellationSignal session;
 ArrayList<String> clips=new ArrayList<>();
 HashMap<String,Long> expiry=new HashMap<>();
 void clearSession(){
  inline=false;query=null;clips.clear();expiry.clear();
  if(session!=null)session.cancel();session=null;
 }
 void submitSearch(){
  if(locked||query==null||query.trim().isEmpty())return;
  android.net.Uri link=android.net.Uri.parse("https://duckduckgo.com/").buildUpon().appendQueryParameter("q",query.trim()).build();
  query=null;go(0);
  try{startActivity(new Intent(Intent.ACTION_VIEW,link).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}
  catch(ActivityNotFoundException e){Toast.makeText(this,"No browser available",Toast.LENGTH_SHORT).show();}
 }
 void searchBar(){
  tool("×",()->{query=null;go(0);},.6f);
  TextView q=u.label(query.isEmpty()?"Search DuckDuckGo":query,15,u.ink);
  q.setBackground(u.raised(u.key,22));q.setSingleLine();q.setEllipsize(android.text.TextUtils.TruncateAt.START);
  u.add(strip,q,4,-1,4);tool("Search",this::submitSearch,1);
 }
 void emojiRow(LinearLayout parent){
  HorizontalScrollView scroll=new HorizontalScrollView(this);scroll.setHorizontalScrollBarEnabled(false);
  LinearLayout line=u.line(false);
  for(String face:"😂 😘 😀 ❤️ 😭 😍 😁 👌 🕊️ 🙏 🔥 🎉 👍 😎".split(" ")){
   TextView t=EmojiArt.tile(u,face,23);t.setOnClickListener(v->{if(getCurrentInputConnection()!=null)getCurrentInputConnection().commitText(face,1);});
   line.addView(t,Math.max(u.dp(36),getMaxWidth()/10),u.dp(42));
  }
  scroll.addView(line);parent.addView(scroll,-1,u.dp(43));
 }
 void grid(LinearLayout p){
  String[][] names=second?new String[][]{{"Resize","One-handed"},{"Floating","Share"},{"Undo","Feedback"}}:
    new String[][]{{"Settings","GIF"},{"Sticker","Emoji"},{"Theme","Editing"}};
  String[][] icons=second?new String[][]{{"Resize","Hand"},{"Keys","Share"},{"Undo","Info"}}:
    new String[][]{{"Settings","GIF"},{"Sticker","☺"},{"Display","Edit"}};
  p.setPadding(u.dp(19),u.dp(15),u.dp(19),0);
  for(int i=0;i<3;i++){
   LinearLayout line=u.line(false);u.add(p,line,1,0,0);
   for(int j=0;j<2;j++){
    String name=names[i][j],id=icons[i][j];LinearLayout tile=u.line(false);
    tile.setBackground(u.raised(u.key,32));tile.setPadding(u.dp(11),0,u.dp(9),0);
    tile.addView(id.equals("GIF")?u.label("GIF",15,u.ink):new KeyIcon(this,id,u.ink),u.dp(32),-1);
    TextView title=u.label(name,15,u.ink);title.setSingleLine();title.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
    title.setAutoSizeTextTypeUniformWithConfiguration(10,15,1,android.util.TypedValue.COMPLEX_UNIT_SP);
    u.add(tile,title,1,-1,5);if(!second||name.equals("Feedback"))tile.addView(u.label("›",24,u.ink));
    tile.setOnClickListener(v->{switch(name){
     case "Resize":go(6);break;
     case "One-handed":reach(pref("Reach")==2?0:2);break;
     case "Floating":reach(pref("Reach")==5?0:5);break;
     case "Share":startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,"https://github.com/xskysharma/1-key/releases/latest"),"Share 1-key").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));break;
     case "Feedback":try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://github.com/xskysharma/1-key/issues")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}catch(ActivityNotFoundException e){studio();}break;
     case "Undo":InputConnection ic=getCurrentInputConnection();if(ic!=null&&!locked&&(!after.isEmpty()? !swap(ic,after,before):true))ic.performContextMenuAction(android.R.id.undo);clearUndo();go(0);break;
     case "Settings":studio();break;case "Theme":settings(6);break;
     case "Emoji":go(2);break;case "Editing":go(3);break;case "Clipboard":go(7);break;
     case "Search":query="";go(0);break;case "Proofread":review(false);break;
     case "Translate":review(true);break;case "Switch":picker();break;case "Layout":go(6);break;
     case "GIF":case "Sticker":go(name.equals("GIF")?8:9);break;
    }});u.add(line,tile,1,-1,4);
   }
  }
  FrameLayout foot=new FrameLayout(this);
  TextView dots=u.label(second?"●   ⬤":"⬤   ●",9,u.sub);
  dots.setContentDescription("Change tools page");dots.setOnClickListener(v->turn());foot.addView(dots,-1,-1);
  KeyIcon edit=new KeyIcon(this,"Pencil",u.sub);edit.setContentDescription("More tools");
  GradientDrawable outline=u.box(Color.TRANSPARENT,24);outline.setStroke(u.dp(1),u.sub);
  edit.setBackground(new InsetDrawable(outline,0,u.dp(4),0,u.dp(4)));edit.setOnClickListener(v->go(10));
  if(!locked){
   TextView updates=u.button("Updates",()->{hide();startActivity(new Intent(this,Updates.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));});
   updates.setTextSize(14);updates.setMinHeight(0);
   foot.addView(updates,new FrameLayout.LayoutParams(u.dp(81),u.dp(38),Gravity.START|Gravity.CENTER_VERTICAL));
  }
  foot.addView(edit,new FrameLayout.LayoutParams(u.dp(76),-1,Gravity.END));p.addView(foot,-1,u.dp(44));
 }
 void reach(int mode){u.p.edit().putInt("Reach",mode).apply();go(0);}
 boolean second;
 float startMenu,startMenuY;
 void clipboard(LinearLayout p){
  long now=SystemClock.elapsedRealtime();
  clips.removeIf(s->expiry.get(s)<=now);expiry.keySet().retainAll(clips);
  if(locked)return;
  ClipboardManager cm=getSystemService(ClipboardManager.class);
  ClipData clip=cm.getPrimaryClip();
  boolean secret=clip!=null&&clip.getDescription().getExtras()!=null&&clip.getDescription().getExtras().getBoolean("android.content.extra.IS_SENSITIVE",false);
  CharSequence text=clip!=null&&!secret&&clip.getItemCount()>0?clip.getItemAt(0).getText():null;
  ArrayList<String> visible=new ArrayList<>(clips);
  if(text!=null&&text.length()>0&&text.length()<=4096){
   String value=text.toString();visible.remove(value);visible.add(0,value);
   if(u.p.getBoolean("Session clips",false)&&!expiry.containsKey(value)){
    clips.add(0,value);expiry.put(value,now+60000L*new int[]{60,5,15,30}[pref("Keep clips for")]);
    if(clips.size()>10)expiry.remove(clips.remove(10));
   }
  }
  ScrollView scroll=new ScrollView(this);LinearLayout items=u.line(true);scroll.addView(items);u.add(p,scroll,1,0,3);
  if(visible.isEmpty())u.add(items,u.label("Copy text, then open Clipboard to paste it here.",15,u.sub),0,-2,16);
  for(String value:visible){
   TextView tile=u.button(value,()->{if(!locked&&getCurrentInputConnection()!=null)getCurrentInputConnection().commitText(value,1);go(0);});
   tile.setMaxLines(3);tile.setPadding(u.dp(12),u.dp(9),u.dp(12),u.dp(9));u.add(items,tile,0,-2,4);
  }
  TextView clear=u.button("Clear session",()->{clips.clear();expiry.clear();go(0);});p.addView(clear,-1,u.dp(46));
 }
 void translation(LinearLayout p){
  if(selected.isEmpty()){u.add(p,u.label("Select text in the editor first.",16,u.sub),1,0,4);return;}
  String[] codes={"en","hi","fr","es","de","ru","it","pt","ja","ko","ar","bn","zh","tr","ur"};
  String[] names=new String[codes.length];for(int i=0;i<codes.length;i++)names[i]=new Locale(codes[i]).getDisplayLanguage();
  LinearLayout line=u.line(false);
  Spinner from=new Spinner(this),to=new Spinner(this);
  for(Spinner sp:new Spinner[]{from,to}){
   sp.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,names){
    public View getView(int i,View v,ViewGroup parent){return u.label(names[i],15,u.ink);}
   });sp.setBackground(u.raised(u.tint,22));u.add(line,sp,1,-1,4);
  }
  to.setSelection(1);p.addView(line,-1,u.dp(50));
  TextView result=u.label("Use the on-device translator. Tap the result to replace your selection.",15,u.ink);
  result.setMaxLines(4);u.add(p,result,1,0,6);
  TextView run=u.button("Translate on device",()->{
   if(session!=null)session.cancel();
   CancellationSignal current=session=new CancellationSignal();
   String source=selected;
   result.setOnClickListener(null);result.setText("Translating…");
   java.util.function.Consumer<String> finish=value->{
    if(current.isCanceled()||locked||page!=5)return;
    current.cancel();
    if(value.isEmpty()){result.setText("This language pair is unavailable on this phone.");return;}
    result.setText(value);result.setOnClickListener(v->{InputConnection ic=getCurrentInputConnection();
     if(!locked&&ic!=null&&source.equals(String.valueOf(ic.getSelectedText(0))))ic.commitText(value,1);go(0);});
   };
   timer.postDelayed(()->finish.accept(""),10000);
   if(Build.VERSION.SDK_INT>=31)LocalTranslation.run(this,codes[from.getSelectedItemPosition()],codes[to.getSelectedItemPosition()],source,current,finish);
   else finish.accept("");
  });p.addView(run,-1,u.dp(46));
 }
 boolean swap(InputConnection ic,String was,String now){
  if(locked||ic==null||was.isEmpty()||ic.getSelectedText(0)!=null&&!android.text.TextUtils.isEmpty(ic.getSelectedText(0)))return false;
  if(!was.equals(String.valueOf(ic.getTextBeforeCursor(was.length(),0))))return false;
  ic.beginBatchEdit();
  try{
   if(!ic.deleteSurroundingText(was.length(),0))return false;
   if(ic.commitText(now,1))return true;
   ic.commitText(was,1);return false;
  }finally{ic.endBatchEdit();}
 }
 void changeGlide(String w){
  if(!w.isEmpty())swap(getCurrentInputConnection(),inserted,w+" ");
  clearUndo();refresh();
 }
 boolean correct(InputConnection ic){
  if(strict()||locked||symbols||nativePage||!on("Auto-correction"))return false;
  CharSequence left=ic.getTextBeforeCursor(48,0),right=ic.getTextAfterCursor(1,0);
  if(left==null||right!=null&&right.length()>0&&Character.isLetterOrDigit(right.charAt(0)))return false;
  String text=left.toString();String word=text.substring(Math.max(text.lastIndexOf(' '),text.lastIndexOf('\n'))+1);
  if(!word.matches("[A-Za-z][a-z]{1,21}"))return false;
  String fix=predict(word,language+8);if(fix.isEmpty())return false;
  if(Character.isUpperCase(word.charAt(0)))fix=fix.substring(0,1).toUpperCase(Locale.ROOT)+fix.substring(1);
  if(!swap(ic,word,fix+" "))return false;
  before=word;after=fix+" ";return true;
 }
 void tap(String s){
  InputConnection ic=getCurrentInputConnection();if(ic==null)return;
  if(query!=null){
   if(locked){query=null;return;}
   if(inline&&session!=null)session.cancel();
   switch(s){
    case "⌫":if(!query.isEmpty())query=query.substring(0,query.offsetByCodePoints(query.length(),-1));break;
    case "↵":if(inline)translateQuery();else submitSearch();return;
    case "⇧":shift=!shift;updateShift();return;
    case "?123":case "ABC":symbols=!symbols;draw();return;
    case "=/<":alt=!alt;draw();return;
    case "☺":case "→":return;
    default:if(query.length()<512)query+=s.equals("SPACE")?" ":shift?s.toUpperCase(Locale.ROOT):s;shift=false;updateShift();
   }
   refresh();return;
  }
  long now=SystemClock.uptimeMillis();
  if(s.equals("⌫")&&!after.isEmpty()&&swap(ic,after,before)){clearUndo();refresh();return;}
  clearUndo();
  if(!s.equals("SPACE"))lastSpace=0;
  switch(s){
   case "→":sheet=(sheet+1)%Math.max(1,(alphabet.length+26)/27);draw();return;
   case "⇧":if(caps){caps=shift=false;}else if(now-lastShift<350){caps=true;shift=false;}else shift=!shift;lastShift=now;updateShift();return;
   case "?123":case "ABC":symbols=!symbols;alt=false;draw();return;
   case "=/<":alt=!alt;draw();return;
   case "☺":go(2);return;
   case "⌫":sendDownUpKeyEvents(KEYCODE_DEL);break;
   case "↵":if(action<2||!ic.performEditorAction(action))sendDownUpKeyEvents(KEYCODE_ENTER);break;
   case "SPACE":
    if(correct(ic)){lastSpace=0;break;}
    if(!locked&&!strict()&&on("Double-space full stop")&&now-lastSpace<340&&lastSpace!=0&&String.valueOf(ic.getTextBeforeCursor(2,0)).matches("[\\p{L}\\d] ")){
     ic.beginBatchEdit();try{if(ic.deleteSurroundingText(1,0))ic.commitText(". ",1);}finally{ic.endBatchEdit();}lastSpace=0;shift=true;updateShift();
    }else{typeText(ic," ");lastSpace=now;}break;
   default:
    if(!locked&&!strict()&&s.length()==1&&".,!?".contains(s)&&u.p.getBoolean("Auto-space after punctuation",false)){ic.commitText(s+" ",1);break;}
    if(symbols&&s.equals("'")&&on("Auto-switch after apostrophes")){ic.commitText(s,1);symbols=alt=false;draw();return;}
    typeText(ic,shift||caps?s.toUpperCase(Locale.ROOT):s);if(shift){shift=false;updateShift();}
  }
  if(!locked && page==0){timer.removeCallbacks(redraw);timer.postDelayed(redraw,32);}
 }
 final Runnable redraw=new Runnable(){
  public void run(){
   if(frame==null||strip==null||page!=0||locked)return;
   if(!active.isEmpty()){timer.postDelayed(this,24);return;}
   refresh();
  }
 };
 Rect[] bounds;
 final int[] centres=new int[52];
 boolean mapped;
 void measureTargets(){
  if(bounds==null||bounds.length!=keys.size()){
   bounds=new Rect[keys.size()];for(int j=0;j<keys.size();j++)bounds[j]=new Rect();
  }
  for(int j=0;j<keys.size();j++){
   View key=keys.get(j);key.getLocationOnScreen(location);
   Rect r=bounds[j];r.set(location[0],location[1],location[0]+key.getWidth(),location[1]+key.getHeight());
   String tag=(String)key.getTag();int index=tag.charAt(0)-'a';
   if(index<0||index>=26)continue;
   centres[2*index]=r.centerX()+(tag.equals("a")?halfPitch/2:tag.equals("l")?-halfPitch/2:0);
   centres[2*index+1]=r.centerY();
  }
 }

 String symbol(String key){
  int i="qwertyuiopasdfghjklzxcvbnm".indexOf(key);
  return i<0?"":"1234567890@#$%&-+()!?/:;*=".substring(i,i+1);
 }
 final class Touch implements View.OnTouchListener {
  final String s;boolean held;float x,y;String path;View view;long downTime;float travel;
  void flush(){
   if(erase){dismissHints();timer.removeCallbacks(repeat);held=true;return;}
   if(menu)return;
   if(held||view==null||!(s.length()==1&&!s.equals("☺")&&!s.equals("→")||s.equals("SPACE")||s.equals("⇧")||s.equals("⌫")||s.length()==1&&Character.isLetterOrDigit(s.charAt(0))))return;
   held=true;timer.removeCallbacks(hold);timer.removeCallbacks(repeat);trail.reset();frame.invalidate();view.performClick();
  }
  Touch(String s){this.s=s;}
  final Runnable repeat=new Runnable(){public void run(){held=true;tap("⌫");timer.postDelayed(this,60);}};
  final Runnable hold=()->longPress();
  boolean menu,oneHand;
  KeyIcon gear,phone;
  void highlight(boolean right){
   oneHand=right;
   gear.setBackground(u.box(right?u.key:u.accent,32));phone.setBackground(u.box(right?u.accent:u.key,32));
   gear.setTextColor(right?u.ink:Color.WHITE);phone.setTextColor(right?Color.WHITE:u.ink);
  }
  void shortcut(){
   menu=held=true;board.setAlpha(.32f);
   hints=u.line(false);hints.setBackground(u.raised(u.key,35));hints.setElevation(u.dp(5));
   gear=new KeyIcon(OneKeyImeService.this,"Settings",Color.WHITE);phone=new KeyIcon(OneKeyImeService.this,"Hand",u.ink);
   hints.addView(gear,u.dp(44),u.dp(44));hints.addView(phone,u.dp(44),u.dp(44));highlight(false);
   FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(u.dp(110),u.dp(66),Gravity.LEFT|Gravity.BOTTOM);
   frame.getLocationOnScreen(location);lp.leftMargin=Math.max(0,Math.min(frame.getWidth()-u.dp(110),(int)(x-location[0])-u.dp(33)-frame.getPaddingLeft()));
   lp.bottomMargin=rowH+u.dp(4);frame.addView(hints,lp);
   view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
  }
  void longPress(){
   if(s.equals(",")&&!symbols&&!numeric&&query==null){shortcut();return;}
   if(!symbols&&u.p.getBoolean("Hold for symbols",false)&&"asdfghjklzxcvbnm".contains(s)&&s.length()==1){held=true;tap(symbol(s));return;}

   int n="qwertyuiop".indexOf(s);if(n>=0&&!symbols&&!nativePage&&on("Hold for numbers")){held=true;tap("1234567890".substring(n,n+1));}
   else if(query==null&&s.equals("SPACE")){held=true;chooseLanguage();}
  }
  boolean tracing,visible,erase,dragging;
  int originX,originY;
  float previousX,previousY;
  final float[] xs=new float[88],ys=new float[88];int count;
  void record(float a,float b){
   if(count>1&&Math.hypot(a-xs[count-1],b-ys[count-1])<u.dp(3)){count--;}
   if(count==xs.length){for(int i=1;i<count/2;i++){xs[i]=xs[i*2];ys[i]=ys[i*2];}count/=2;}
   xs[count]=a;ys[count++]=b;
  }
  String shape(){
   StringBuilder q=new StringBuilder(1100);
   for(int j=0;j<26;j++)point(q,centres[2*j],centres[2*j+1]);
   for(int j=0;j<count;j++)point(q,xs[j],ys[j]);
   return q.toString();
  }
  void point(StringBuilder q,float a,float b){
   q.append(Math.round(50*(a-centres[32])/Math.max(1,halfPitch))).append(',').append(Math.round(135*(b-centres[33])/Math.max(1,rowH))).append(',');
  }
  void finishTap(View v,float a,float b){
   // Retarget only an edge landing which settles well inside the adjacent letter.
   if(!strict()&&!steady()&&!nativePage&&s.length()==1&&s.charAt(0)>='a'&&s.charAt(0)<='z'&&travel<u.dp(44)){
    int i=(s.charAt(0)-'a')*2;
    float dx=Math.abs(x-centres[i]),dy=Math.abs(y-centres[i+1]);
    if(dx>=halfPitch*.79f||dy>=rowH*.41f){
     for(int j=0;j<26;j++){
      if(Math.abs(a-centres[j*2])<halfPitch*.68f&&Math.abs(b-centres[2*j+1])<rowH*.34f&&Math.hypot(a-x,b-y)<u.dp(36)){
       tap(String.valueOf((char)('a'+j)));return;
      }
     }
    }
   }
   v.performClick();
  }
  void sample(float a,float b){
   if(!tracing||held)return;
   travel=Math.max(travel,(float)Math.hypot(a-x,b-y));
   if(travel<u.dp(steady()?16:11))return;
   timer.removeCallbacks(hold);record(a,b);
   if(visible){
    trail.quadTo(previousX-originX,previousY-originY,(a+previousX)*.5f-originX,(b+previousY)*.5f-originY);
    frame.postInvalidateOnAnimation();
   }
   int steps=Math.min(24,1+(int)(Math.hypot(a-previousX,b-previousY)/Math.max(1,halfPitch)));
   for(int i=1;i<=steps;i++){
    float px=previousX+(a-previousX)*i/steps,py=previousY+(b-previousY)*i/steps;
    for(int j=0;j<keys.size();j++){
     if(!bounds[j].contains((int)px,(int)py))continue;
     String k=(String)keys.get(j).getTag();
     if(!k.equals("⇧")&&!path.endsWith(k)&&path.length()<64)path+=k;
     break;
    }
   }
   previousX=a;previousY=b;
  }
  String deletion="";
  LinearLayout hints;
  int lastWords;
  void dismissHints(){
   if(hints!=null){frame.removeView(hints);hints=null;}
   lastWords=0;
  }
  void preview(float distance){
   int words=Math.max(1,Math.min(12,(int)(distance/u.dp(80))));
   if(lastWords==words)return;
   dismissHints();deletion="";lastWords=words;
   InputConnection ic=getCurrentInputConnection();if(ic==null||locked)return;
   CharSequence raw=ic.getTextBeforeCursor(512,0);if(raw==null)return;
   String text=raw.toString();int i=text.length();
   hints=u.line(true);hints.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
   for(int k=1;k<=Math.max(words,3)&&i>0;k++){
    while(i>0&&Character.isWhitespace(text.charAt(i-1)))i--;
    while(i>0&&!Character.isWhitespace(text.charAt(i-1)))i--;
    if(i==0&&text.length()==512)break;
    if(k<=words)deletion=text.substring(i);
    if(k<Math.max(1,words-2))continue;
    String label=text.substring(i).trim();
    if(label.isEmpty())continue;
    TextView v=u.label(label,14,k==words?0xffffffff:u.ink);
    v.setPadding(u.dp(14),0,u.dp(14),0);v.setSingleLine();v.setMaxWidth(u.dp(236));
    v.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);v.setBackground(u.raised(k==words?u.accent:u.key,15));v.setElevation(u.dp(3));
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,Math.min(rowH-u.dp(6),u.dp(42)));lp.setMargins(0,0,0,u.dp(5));hints.addView(v,0,lp);
   }
   FrameLayout.LayoutParams overlay=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.RIGHT);
   overlay.setMargins(0,0,Math.max(u.dp(18),halfPitch*3),rowH+u.dp(8));frame.addView(hints,overlay);
  }
  void deleteWord(){
   if(swap(getCurrentInputConnection(),deletion,"")){clearUndo();String restore=deletion;strip.removeAllViews();
    tool("Undo deletion",()->{InputConnection ic=getCurrentInputConnection();if(ic!=null&&!locked)ic.commitText(restore,1);refresh();},1);
    tool("Settings",()->studio(),1);
   }else refresh();
   deletion="";
  }
  public boolean onTouch(View v,MotionEvent e){
   v.getLocationOnScreen(location);float a=e.getX()+location[0],b=e.getY()+location[1];
   if(menu){
    if(e.getActionMasked()==MotionEvent.ACTION_MOVE)highlight(a-x>u.dp(21));
    if(e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL){
     menu=false;dismissHints();board.setAlpha(1);feedback(v,false);active.remove(this);
     if(e.getActionMasked()==MotionEvent.ACTION_UP&&Math.abs(a-x)<u.dp(100)&&Math.abs(b-y)<rowH*2){
      if(oneHand)reach(pref("Reach")==2?0:2);else studio();
     }
    }return true;
   }
   if(e.getActionMasked()==MotionEvent.ACTION_MOVE||e.getActionMasked()==MotionEvent.ACTION_UP){
    int ox=location[0],oy=location[1];
    if(tracing&&!held){
     for(int i=0;i<e.getHistorySize();i++)sample(ox+e.getHistoricalX(i),oy+e.getHistoricalY(i));
     sample(a,b);
    }
    if(!strict()&&query==null&&!held&&!locked&&s.equals("⌫")&&on("Glide delete")&&x-a>u.dp(44)){
     timer.removeCallbacks(repeat);timer.removeCallbacks(redraw);erase=true;preview(x-a);
    }
   }
   if(erase&&x-a<=u.dp(44))dismissHints();
   switch(e.getActionMasked()){
    case MotionEvent.ACTION_POINTER_DOWN:
     if(held&&(s.equals("SPACE")||s.length()==1&&Character.isLetterOrDigit(s.charAt(0))))tap(s);break;
    case MotionEvent.ACTION_DOWN:
     held=false;x=a;y=b;path=s;feedback(v,true);view=v;active.add(this);travel=0;downTime=e.getEventTime();
     deletion="";dragging=erase=false;tracing=!strict()&&!symbols&&query==null&&!locked&&!nativePage&&s.length()==1&&s.charAt(0)>='a'&&s.charAt(0)<='z'&&on("Glide typing");
     if(tracing){
      visible=on("Glide trail");previousX=a;previousY=b;
      frame.getLocationOnScreen(location);originX=location[0];originY=location[1];
      trail.reset();if(visible)trail.moveTo(a-originX,b-originY);
      count=0;record(a,b);
     }
     if(!nativePage&&s.length()==1&&s.charAt(0)>='a'&&s.charAt(0)<='z'&&!mapped){measureTargets();mapped=true;}
     if(on("Haptics")){
      int kind=pref("Tap feel");
      int effect=kind==1?HapticFeedbackConstants.CLOCK_TICK:kind==2?HapticFeedbackConstants.VIRTUAL_KEY:Build.VERSION.SDK_INT>=27?HapticFeedbackConstants.KEYBOARD_PRESS:HapticFeedbackConstants.KEYBOARD_TAP;
      v.performHapticFeedback(effect);
     }
     if(u.p.getBoolean("Sound",false)&&!locked)getSystemService(android.media.AudioManager.class).playSoundEffect(android.media.AudioManager.FX_KEYPRESS_STANDARD);
     int delay=u.p.contains("Hold time")?new int[]{300,250,500,420}[pref("Hold time")]:420;
     if(!strict()||s.equals("⌫")||s.equals(",")||s.equals("SPACE"))
      timer.postDelayed(s.equals("⌫")?repeat:hold,steady()||strict()?Math.max(600,delay):delay);break;
    case MotionEvent.ACTION_MOVE:
     if(!strict()&&query==null&&(!held||dragging)&&s.equals("SPACE")&&on("Glide cursor control")){
      int step=u.dp(new int[]{13,8,20}[pref("Cursor speed")]);
      if(!dragging && (Math.abs(a-x)<Math.max(step,u.dp(steady()?32:21))||Math.abs(a-x)<Math.abs(b-y)*1.4f))break;
      int dx=(int)((a-x)/step),dy=(int)((b-y)/u.dp(26));
      if(dx!=0||dy!=0){
       dragging=held=true;timer.removeCallbacks(hold);
       for(int i=0;i<Math.min(8,Math.abs(dx));i++)sendDownUpKeyEvents(dx<0?21:22);
       if(dy!=0)sendDownUpKeyEvents(dy<0?19:20);
       x+=dx*step;y+=dy*u.dp(26);
      }
     }break;
    case MotionEvent.ACTION_CANCEL:case MotionEvent.ACTION_UP:
     timer.removeCallbacks(hold);timer.removeCallbacks(repeat);feedback(v,false);active.remove(this);if(active.isEmpty()){trail.reset();frame.invalidate();}
     if(erase)dismissHints();
     if(erase&&(e.getActionMasked()==MotionEvent.ACTION_CANCEL||x-a<=u.dp(44))){deletion="";refresh();break;}
     if(!held&&e.getActionMasked()==MotionEvent.ACTION_UP){
      if(!strict()&&!nativePage&&!symbols&&s.length()==1&&!symbol(s).isEmpty()&&u.p.getBoolean("Flick symbols",false)&&b-y>u.dp(new int[]{32,23,42}[pref("Flick sensitivity")])&&Math.abs(a-x)<halfPitch&&travel<rowH*1.35f){tap(symbol(s));break;}
      if(erase&&x-a>u.dp(44)){deleteWord();break;}
      if(tracing&&path.length()>=2&&travel>=Math.max(u.dp(steady()?65:46),halfPitch*(steady()?3.6f:2.65f))&&e.getEventTime()-downTime>=(steady()?130:82)){
       String result=predict(shape(),language+16);
       if(!result.isEmpty()){String w=result.split("[|]")[0];InputConnection ic=getCurrentInputConnection();if(ic==null)break;
        clearUndo();glideChoices=result.split("[|]");inserted=(caps?w.toUpperCase(Locale.ROOT):shift?w.substring(0,1).toUpperCase(Locale.ROOT)+w.substring(1):w)+" ";
        ic.commitText(inserted,1);shift=false;updateShift();refresh();}
       else v.performClick();
      }else finishTap(v,a,b);
     }path="";break;
   }return true;
  }
 }
}
