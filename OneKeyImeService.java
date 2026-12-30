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
 Pad pad;
 final KeyGrid.Order<Touch> order=new KeyGrid.Order<>();
 float floatingOffset;
 final Paint bubble=new Paint(Paint.ANTI_ALIAS_FLAG);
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
  for(Touch touch:order.fingers.values())touch.stop();
  order.clear();trail.reset();if(frame!=null)frame.invalidate();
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
 final TypingAssist touches=new TypingAssist();
 final java.util.concurrent.ExecutorService worker=java.util.concurrent.Executors.newSingleThreadExecutor();
 java.util.concurrent.Future<?> pending;
 volatile int revision;
 TypingAssist.Lexicon english,mixed;
 String[] secondWords={};
 final Set<String> savedWords=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
 void invalidatePrediction(){
  revision++;
  if(pending!=null){pending.cancel(false);pending=null;}
 }
 public void onDestroy(){invalidatePrediction();worker.shutdownNow();super.onDestroy();}
 void loadDictionaries(){
  savedWords.clear();
  if(!locked)savedWords.addAll(u.p.getStringSet("dictionary",Collections.emptySet()));
  String extra=u.p.getString("secondary","");
  secondWords=locked||extra.isEmpty()||extra.equals(locale)?new String[0]:
      Languages.read(this,Locale.forLanguageTag(extra).getLanguage()+".txt").split("\n");
 }
 boolean saveWord(String word){
  if(locked||word.length()<2||word.length()>40||savedWords.size()>=300)return false;
  savedWords.add(word);
  u.p.edit().putStringSet("dictionary",new HashSet<>(savedWords)).apply();
  Toast.makeText(this,"Saved to your dictionary",Toast.LENGTH_SHORT).show();
  return true;
 }
 void suggestWords(String text){
  int start=text.length();
  while(start>0){
   char c=text.charAt(start-1);
   if(!Character.isLetter(c)&&Character.getType(c)!=Character.NON_SPACING_MARK&&Character.getType(c)!=Character.COMBINING_SPACING_MARK)break;
   start--;
  }
  final String prefix=token=text.substring(start);
  final int id=revision,mode=language;
  final boolean local=nativePage,allowSpatial=on("Touch suggestions");
  final String[] primary=dictionary,secondary=secondWords;
  final Set<String> saved=new TreeSet<>(savedWords);
  final String lang=locale;
  final TypingAssist sample=touches.snapshot();
  if(prefix.isEmpty())bar(false);
  else suggestions(text,prefix,new String[]{prefix});
  pending=worker.submit(()->{
   if(id!=revision)return;
   String lower=prefix.toLowerCase(Locale.forLanguageTag(lang));
   String raw="";
   if(local){
    ArrayList<String> words=new ArrayList<>();
    if(!lower.isEmpty())for(String w:primary)if(w.startsWith(lower)&&!w.equals(lower)){words.add(w);if(words.size()==3)break;}
    raw=String.join("|",words);
   }else raw=predict(text,mode);
   if(id!=revision)return;
   String nearby="";
   if(!local&&allowSpatial&&lower.length()>=3&&lower.contentEquals(sample.typed)&&!saved.contains(prefix)){
    if(mode!=0&&english==null)english=new TypingAssist.Lexicon(Languages.read(this,"taps.txt"));
    if(mode==0&&mixed==null)mixed=new TypingAssist.Lexicon(Languages.read(this,"taps.txt")+" "+Languages.read(this,"roman.txt"));
    nearby=sample.closest(mode==0?mixed:english,lower);
   }
   String[] options=TypingAssist.compose(text,prefix,raw,nearby,local?new String[0]:TypingAssist.context(text,prefix,mode==0),secondary,saved);
   timer.post(()->{
    if(id!=revision||locked||page!=0||query!=null||strip==null||symbols||options.length==0)return;
    strip.removeAllViews();suggestions(text,prefix,options);
   });
  });
 }
 void suggestions(String context,String captured,String[] words){
  icon("Tools",()->{second=false;go(1);},true,0);
  for(int i=0;i<3;i++){
   if(i>0){View divider=new View(this);divider.setBackgroundColor(u.dark?0xff56565c:0xffb4b5be);strip.addView(divider,u.dp(1),u.dp(24));}
   String w=i<words.length?words[i]:"";
   if(!w.isEmpty()&&!captured.isEmpty()&&Character.isUpperCase(captured.charAt(0)))w=w.substring(0,1).toUpperCase(Locale.ROOT)+w.substring(1);
   final String candidate=w;
   TextView item=u.label(w,18,u.ink);item.setSingleLine();item.setAutoSizeTextTypeUniformWithConfiguration(11,18,1,android.util.TypedValue.COMPLEX_UNIT_SP);
   if(!w.isEmpty()){
    item.setOnClickListener(v->{
     InputConnection ic=getCurrentInputConnection();
     if(!locked&&ic!=null&&context.equals(String.valueOf(ic.getTextBeforeCursor(64,0)))&&android.text.TextUtils.isEmpty(ic.getSelectedText(0)))replace(captured,candidate);
    });
    if(i==0&&w.equals(captured))item.setOnLongClickListener(v->saveWord(captured));
   }
   u.add(strip,item,1,-1,2);
  }
  voiceKey();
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
 boolean password,strict;
 final Handler timer=new Handler(Looper.getMainLooper());
 final ArrayList<TextView> keys=new ArrayList<>();

 int pref(String k){return u.p.getInt(k,0);}
 boolean on(String k){return u.p.getBoolean(k,true);}
 public boolean onEvaluateFullscreenMode(){return false;}
 public View onCreateInputView(){
  frame=new FrameLayout(this){
   protected void dispatchDraw(Canvas c){
    super.dispatchDraw(c);
    if(pad!=null&&!locked)for(Touch t:order.fingers.values())t.popup(c);
    if(!trail.isEmpty()){pen.setColor(u.dark?0xe084afff:0xc6385bd6);pen.setStrokeWidth(u.dp(5));pen.setStrokeJoin(Paint.Join.ROUND);pen.setStrokeCap(Paint.Cap.ROUND);pen.setStyle(Paint.Style.STROKE);c.drawPath(trail,pen);}
   }
   public boolean dispatchTouchEvent(MotionEvent e){
    if(page==1&&!locked){
     if(e.getActionMasked()==0){startMenu=e.getX();startMenuY=e.getY();}
     if(e.getActionMasked()==1&&Math.abs(startMenu-e.getX())>Math.max(u.dp(48),Math.abs(startMenuY-e.getY())*1.4f)){
      MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(3);super.dispatchTouchEvent(cancel);cancel.recycle();turn();return true;
     }
    }
    return super.dispatchTouchEvent(e);
   }
  };
  frame.setOnApplyWindowInsetsListener((v,i)->{
   int old=v.getPaddingLeft()+v.getPaddingRight();
   v.setPadding(i.getSystemWindowInsetLeft(),0,i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());
   if(old!=v.getPaddingLeft()+v.getPaddingRight())v.post(()->{if(v==frame&&isInputViewShown())draw();});
   return i;});
  frame.addOnLayoutChangeListener((v,l,t,r,b,x,y,z,w)->{if(r-l!=z-x && isInputViewShown())v.post(()->{if(v==frame && isInputViewShown())draw();});});
  return frame;
 }
 public void onStartInputView(EditorInfo info,boolean restarting){
  super.onStartInputView(info,restarting);clearSession();
  u=new Style(this);
  int type=info.inputType,cls=type&15,var=type&4080;
  numeric=cls==2||cls==3||cls==4;
  strict=u.p.getBoolean("Strict taps",false);
  password=cls==1&&(var==128||var==144||var==224);
  locked=cls!=1 || var==128 || var==144 || var==224 || var==32 || var==208 || var==16 ||
    (type&InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)!=0 || (info.imeOptions&EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING)!=0 || u.p.getBoolean("Private mode",false);
  dictation=VoiceInput.take(info,locked);
  action=(info.imeOptions&EditorInfo.IME_FLAG_NO_ENTER_ACTION)!=0?1:info.imeOptions&255;
  shift=!locked && (type&InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)!=0 && info.initialSelStart==0;
  caps=symbols=alt=false;clearUndo();loadLanguage();loadDictionaries();page=0;lastShift=lastSpace=0;selected=token="";draw();
 }
 public void onFinishInputView(boolean finishing){
  clearSession();resetTouches();clearUndo();timer.removeCallbacksAndMessages(null);selected=token="";keys.clear();pad=null;if(frame!=null)frame.removeAllViews();strip=null;super.onFinishInputView(finishing);
 }
 void draw(){
  if(frame==null || u==null)return;
  invalidatePrediction();timer.removeCallbacksAndMessages(null);
  if(session!=null)session.cancel();
  resetTouches();pad=null;frame.removeAllViews();keys.clear();strip=null;frame.setBackgroundColor(u.bg);
  float density=getResources().getDisplayMetrics().density;
  int width=frame.getWidth()-frame.getPaddingLeft()-frame.getPaddingRight();
  if(width<=0)width=getMaxWidth();

  int height=getResources().getConfiguration().screenHeightDp;
  boolean numbers=!nativePage && !numeric && !symbols && (u.p.getBoolean("Number row",false)||password&&u.p.getBoolean("Password numbers",true));
  int count=numbers?5:4;
  boolean emojis=page==0&&!locked&&query==null&&!numeric&&u.p.getBoolean(symbols?"Emoji in symbols keyboard":"Emoji fast-access row",false);
  toolbar=u.dp(height<450?40:47);
  int extras=(emojis?u.dp(43):0)+(pref("Reach")==5?u.dp(28):0)+(inline?toolbar:0);
  rowH=KeyGrid.rowHeight(width,density,height,count,toolbar,extras,pref("Height"));
  int reach=pref("Reach");
  int span=reach==5?Math.min(width,u.dp(322)):reach==1||reach==2?Math.min(width,Math.max(u.dp(300),Math.min(u.dp(360),(int)(width*.81)))):width;
  board=u.line(true);board.setPadding(0,0,0,u.dp(3));board.setMotionEventSplittingEnabled(true);
  frame.addView(board,new FrameLayout.LayoutParams(span,-2,reach==1?Gravity.LEFT:reach==2?Gravity.RIGHT:Gravity.CENTER_HORIZONTAL));
  if(emojis)emojiRow(board);
  if(reach==5){
   board.setBackground(u.raised(u.bg,18));board.setElevation(u.dp(4));
   TextView handle=u.label("━━━━",15,u.sub);handle.setContentDescription("Move keyboard");board.addView(handle,-1,u.dp(28));
   final float limit=(width-span)*.5f;
   board.setTranslationX(limit*floatingOffset);
   handle.setOnTouchListener(new View.OnTouchListener(){
    float origin;
    public boolean onTouch(View v,MotionEvent e){
     if(e.getActionMasked()==MotionEvent.ACTION_DOWN)origin=e.getX();
     if(e.getActionMasked()==MotionEvent.ACTION_MOVE&&limit>0){
      float offset=board.getTranslationX()+e.getX()-origin;
      floatingOffset=Math.max(-1f,Math.min(1f,offset/limit));
      board.setTranslationX(limit*floatingOffset);
     }
     return true;
    }
   });
  }
  strip=u.line(false);board.addView(strip,-1,toolbar);refresh();
  if(page!=0){panel(count*rowH);return;}
  pad=new Pad();board.addView(pad,-1,-2);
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
  LinearLayout l=u.line(false);l.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
  l.setPadding(u.dp(2),0,u.dp(2),0);pad.addView(l,-1,rowH);
  String[] names=data.split(" ");
  boolean split=(pref("Reach")==4&&frame.getWidth()>u.dp(405)) || (pref("Reach")==0&&frame.getWidth()>=u.dp(595));
  
  halfPitch=Math.round((board.getLayoutParams().width-u.dp(4))/(split?24f:20f));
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
  TextView t=u.label(title,space?13:s.length()>1||title.equals("Go")?15:new int[]{22,25,19}[pref("Letters")],go?0xffffffff:space?u.sub:u.ink);
  int digit="qwertyuiop".indexOf(s);
  if(digit>=0&&on("Hold for numbers")&&!nativePage&&!symbols&&rowH>=u.dp(46)&&!(u.p.getBoolean("Number row",false)||password&&u.p.getBoolean("Password numbers",true))){
   String hint=String.valueOf((digit+1)%10);
   t=new TextView(this){
    final Paint small=new Paint(1);
    protected void onDraw(Canvas canvas){
     super.onDraw(canvas);small.setTextAlign(Paint.Align.RIGHT);small.setColor(u.sub);small.setTextSize(u.dp(10));
     canvas.drawText(hint,getScrollX()+getWidth()-u.dp(5),getScrollY()+u.dp(13),small);
    }
   };
   t.setGravity(Gravity.CENTER);t.setText(title);t.setTextColor(u.ink);t.setTextSize(new int[]{22,25,19}[pref("Letters")]);t.setIncludeFontPadding(false);
  }
  if(space&&!numeric&&!nativePage)t.setText("");
  if("⇧⌫↵☺".contains(s)){
   String icon=go?(inline?"Done":action==3?"Search":action==6?"Done":action>=2?"Next":"↵"):s;
   t=new KeyIcon(this,icon,!u.dark&&!s.equals("☺")?0xff49546c:u.ink);
  }
  if(!(t instanceof KeyIcon))t.setAutoSizeTextTypeUniformWithConfiguration(10,Math.round(t.getTextSize()/getResources().getDisplayMetrics().scaledDensity),1,android.util.TypedValue.COMPLEX_UNIT_SP);
  t.setSoundEffectsEnabled(false);t.setTag(s);t.setClickable(true);t.setFocusable(true);t.setContentDescription(space?"Space":go?"Enter":s.equals("⌫")?"Delete":s.equals("⇧")?"Shift":s);
  t.setOnClickListener(v->tap(s));
  if(s.matches("[a-z]")||nativePage&&Character.isLetter(s.charAt(0))){keys.add(t);if(shift||caps)t.setText(s.toUpperCase(Locale.ROOT));}
  if(s.equals("⇧")){keys.add(t);if(shift||caps)t.setText("▲");}
  int color=go||special||s.equals(",")||s.equals(".")?u.tint:on("Key outlines")||space?u.key:u.bg;
  int radius=numeric?30:go||s.equals("ABC")||s.equals("?123")?25:space?6:6;
  StateListDrawable surface=new StateListDrawable();
  surface.addState(new int[]{android.R.attr.state_pressed},u.box(u.dark?0xff516a99:0xffa5c6fa,radius));
  surface.addState(new int[]{},u.p.getBoolean("Raised keys",false)?u.raised(color,radius):u.box(color,radius));
  int gap=u.dp(2.2f);
  t.setBackground(new InsetDrawable(surface,gap+(w>1&&s.equals("a")?halfPitch:0),u.dp(5),gap+(w>1&&s.equals("l")?halfPitch:0),u.dp(5)));
  t.setPadding(0,0,0,0);
  u.add(l,t,w,-1,0);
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
 void go(int p){resetMedia();showingClip=false;touches.clear();if(p!=1&&p!=0)clearUndo();page=p;draw();}
 void refresh(){
  invalidatePrediction();
  if(strip==null)return;
  strip.removeAllViews();
  if(query!=null&&!locked){if(mediaSearch!=0)mediaBar();else if(inline)translateBar();else searchBar();return;}
  if(page==1&&!locked){bar(true);return;}
  if(mediaPage()&&!locked){
   tool("‹ ABC",()->go(0),1);
   TextView name=u.label(page==2?"Emoji":page==8?"GIFs":"Stickers",17,u.ink);u.add(strip,name,1.5f,-1,0);
   icon("Search",this::openSearch,true,0);
   if(page==2)icon("⌫",()->tap("⌫"),true,0);else icon("Close",()->go(0),true,0);
   return;
  }
  if(page!=0){tool("‹ ABC",()->go(0),1);strip.addView(u.label(new String[]{"","Tools","Emoji","Edit","Writing tools","Translate","Reach","Clipboard","GIFs","Stickers","More tools","Handwriting","Edit toolbar"}[page],16,u.ink),new LinearLayout.LayoutParams(0,-1,2));if(page==2)tool("⌫",()->tap("⌫"),1);else tool("⌄",this::hide,1);tool("Settings",this::studio,1);return;}
  
  TextView tools=new KeyIcon(this,"Tools",u.ink);tools.setOnClickListener(v->go(1));
  tools.setOnLongClickListener(v->{studio();return true;});strip.addView(tools,u.dp(45),toolbar);
  if(locked){
   tool("Private",this::studio,2);tool("Edit",()->go(3),1);tool("Language",this::chooseLanguage,1);tool("Settings",this::studio,1);return;
  }
  if(on("Suggestions") && glideChoices.length>1 && !inserted.isEmpty()){
   for(String candidate:glideChoices)tool(candidate,()->changeGlide(candidate),1);
   voiceKey();return;
  }
  strip.removeAllViews();
  if(dictation!=null){
   String utterance=dictation;
   TextView spoken=u.button("Insert  ·  "+utterance,()->{
    InputConnection ic=getCurrentInputConnection();
    if(!locked&&ic!=null&&utterance.equals(dictation))ic.commitText(utterance,1);
    dictation=null;refresh();
   });
   spoken.setSingleLine();spoken.setMinHeight(0);spoken.setEllipsize(android.text.TextUtils.TruncateAt.END);
   spoken.setPadding(u.dp(10),0,u.dp(10),0);u.add(strip,spoken,1,-1,3);
   icon("Close",()->{dictation=null;refresh();},true,0);
   timer.postDelayed(()->{if(utterance.equals(dictation)){dictation=null;refresh();}},20000);
   return;
  }
  if(!symbols&&offerClipboard())return;
  if(!symbols&&on("Suggestions")&&getCurrentInputConnection()!=null){
   CharSequence cs=getCurrentInputConnection().getTextBeforeCursor(64,0);
   if(cs!=null&&cs.length()!=0){suggestWords(cs.toString());return;}
  }
  bar(false);
 }
 void icon(String id,Runnable run,boolean edge,int colour){
  KeyIcon b=new KeyIcon(this,id,u.ink);b.setOnClickListener(v->run.run());
  if(colour!=0)b.setBackground(new InsetDrawable(u.box(colour,26),u.dp(6)));
  if(edge)strip.addView(b,u.dp(45),toolbar);else u.add(strip,b,1,-1,0);
  if(id.equals("Tools"))b.setOnLongClickListener(v->{studio();return true;});
 }
 void voiceKey(){if(!on("Voice typing")){icon("Settings",this::studio,true,u.key);return;}icon("Voice",this::voice,true,u.key);}
 String dictation;
 void voice(){
  if(locked)return;
  if(pref("Voice input")==1){VoiceInput.start(this,getCurrentInputEditorInfo());return;}
  InputMethodManager manager=getSystemService(InputMethodManager.class);
  if(Build.VERSION.SDK_INT>=28&&on("Voice typing")){
   for(InputMethodInfo ime:manager.getEnabledInputMethodList())
    for(InputMethodSubtype st:manager.getEnabledInputMethodSubtypeList(ime,true))
     if("voice".equals(st.getMode())){try{switchInputMethod(ime.getId(),st);return;}catch(RuntimeException ignored){break;}}
  }
  picker();
 }
 static final String[] TOOL_IDS={"Paste","Magic","Translate","Search","Edit","☺","Pencil","GIF","Sticker","Settings","Language","Undo"};
 static final String[] TOOL_NAMES={"Clipboard","Writing tools","Translate","Search","Text editing","Emoji","Handwriting","GIFs","Stickers","Settings","Languages","Undo"};
 int slot;
 int[] shortcuts(){
  int[] order={on("Paste shortcut")?0:3,1,2};
  for(int i=0;i<order.length;i++)order[i]=Math.floorMod(u.p.getInt("tool"+i,order[i]),TOOL_IDS.length);
  return order;
 }
 void shortcut(int tool){
  if(locked)return;
  switch(tool){
   case 0:go(7);break;case 1:review(false);break;case 2:review(true);break;
   case 3:query="";go(0);break;case 4:go(3);break;case 5:go(2);break;
   case 6:go(11);break;case 7:go(8);break;case 8:go(9);break;
   case 9:studio();break;case 10:chooseLanguage();break;
   case 11:undo();break;
  }
 }
 void undo(){
  InputConnection ic=getCurrentInputConnection();
  if(ic!=null&&!locked&&(after.isEmpty()||!swap(ic,after,before)))ic.performContextMenuAction(android.R.id.undo);
  clearUndo();go(0);
 }
 void customise(LinearLayout p){
  int[] arrangement=shortcuts();
  LinearLayout slots=u.line(false);p.addView(slots,-1,u.dp(45));
  for(int i=0;i<3;i++){
   final int pos=i;
   KeyIcon key=new KeyIcon(this,TOOL_IDS[arrangement[i]],u.ink);
   key.setContentDescription("Position "+(i+1)+", "+TOOL_NAMES[arrangement[i]]);
   key.setBackground(u.box(i==slot?u.tint:u.key,24));
   key.setOnClickListener(v->{slot=pos;draw();});u.add(slots,key,1,-1,3);
  }
  p.addView(u.label("Choose a position, then a shortcut",14,u.sub),-1,u.dp(26));
  ScrollView sc=new ScrollView(this);LinearLayout rows=u.line(true);sc.addView(rows);u.add(p,sc,1,0,0);
  for(int i=0;i<TOOL_IDS.length;i+=2){
   LinearLayout row=u.line(false);rows.addView(row,-1,u.dp(51));
   for(int j=0;j<2;j++){
    int tool=i+j;
    LinearLayout item=u.line(false);item.setBackground(u.box(u.key,26));
    item.addView(new KeyIcon(this,TOOL_IDS[tool],u.ink),u.dp(37),-1);
    TextView label=u.label(TOOL_NAMES[tool],15,u.ink);label.setSingleLine();
    label.setAutoSizeTextTypeUniformWithConfiguration(10,15,1,android.util.TypedValue.COMPLEX_UNIT_SP);
    u.add(item,label,1,-1,4);
    item.setOnClickListener(v->{
     for(int k=0;k<3;k++)if(arrangement[k]==tool)arrangement[k]=arrangement[slot];
     arrangement[slot]=tool;
     SharedPreferences.Editor edit=u.p.edit();
     for(int k=0;k<3;k++)edit.putInt("tool"+k,arrangement[k]);
     edit.apply();slot=(slot+1)%3;draw();
    });
    u.add(row,item,1,-1,3);
   }
  }
 }
 void writing(LinearLayout p){
  if(locked)return;
  if(selected.isEmpty()){
   u.add(p,u.label("Select up to 1,000 characters in the editor to see writing suggestions.",16,u.sub),1,0,14);
   panelRow(p,"Text editing|Back",s->go(s.equals("Back")?0:3));return;
  }
  String original=selected;
  ScrollView scroll=new ScrollView(this);LinearLayout list=u.line(true);scroll.addView(list);u.add(p,scroll,1,0,0);
  for(Map.Entry<String,String> option:Writing.options(original,predict(original,2)).entrySet()){
   String value=option.getValue();
   LinearLayout tile=u.line(true);tile.setBackground(u.box(u.key,18));
   tile.setPadding(u.dp(15),u.dp(10),u.dp(15),u.dp(12));
   TextView kind=u.label(option.getKey(),13,u.dark?u.sub:u.accent);kind.setGravity(Gravity.START);tile.addView(kind,-1,-2);
   TextView result=u.label(value,17,u.ink);result.setGravity(Gravity.START);tile.addView(result,-1,-2);
   tile.setOnClickListener(v->{
    InputConnection ic=getCurrentInputConnection();
    if(!locked&&ic!=null&&original.equals(String.valueOf(ic.getSelectedText(0)))&&ic.commitText(value,1)){
     selected="";go(0);
    }
   });u.add(list,tile,0,-2,4);
  }
 }
 int anchor=-1;
 void selectBy(int step){
  InputConnection ic=getCurrentInputConnection();if(locked||ic==null)return;
  ExtractedTextRequest req=new ExtractedTextRequest();req.hintMaxChars=4096;
  ExtractedText text=ic.getExtractedText(req,0);
  if(text==null||text.text==null||text.selectionEnd<0||text.selectionStart<0)return;
  int start=text.selectionStart,end=text.selectionEnd;
  if(end>text.text.length()||start>text.text.length())return;
  if(anchor<0||anchor!=start&&anchor!=end)anchor=start;
  int moving=anchor==start?end:start;
  if(step<0&&moving>0||step>0&&moving<text.text.length()){
   int next=Character.offsetByCodePoints(text.text,moving,step);
   ic.setSelection(text.startOffset+anchor,text.startOffset+next);
  }
 }
 void selectionButton(LinearLayout line,String label,int dir){
  TextView b=u.button(label,()->selectBy(dir));
  b.setOnTouchListener(new View.OnTouchListener(){
   boolean moved;
   float start;
   public boolean onTouch(View v,MotionEvent e){
    if(e.getActionMasked()==MotionEvent.ACTION_DOWN){start=e.getX();moved=false;v.setPressed(true);}
    else if(e.getActionMasked()==MotionEvent.ACTION_MOVE){
     int n=(int)((e.getX()-start)/u.dp(14));
     for(int i=0;i<Math.min(8,Math.abs(n));i++)selectBy(n<0?-1:1);
     if(n!=0){start+=n*u.dp(14);moved=true;}
    }else if(e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL){
     v.setPressed(false);if(!moved&&e.getActionMasked()==MotionEvent.ACTION_UP)v.performClick();
    }
    return true;
   }
  });
  b.setMinHeight(0);u.add(line,b,1,-1,3);
 }
 void bar(boolean open){
  icon(open?"Close":"Tools",()->{second=false;go(open?0:1);},true,open?u.tint:0);
  for(int item:shortcuts())icon(TOOL_IDS[item],()->shortcut(item),false,0);
  if(on("Voice typing"))voiceKey();else icon("Settings",this::studio,true,u.key);
 }
 void turn(){second=!second;draw();board.setTranslationX(u.dp(second?24:-24));board.animate().translationX(0).setDuration(155).start();}
 void replace(String was,String word){
  clearUndo();touches.clear();lastSpace=0;
  InputConnection ic=getCurrentInputConnection();if(ic==null||locked)return;
  if(!was.isEmpty()&&!was.contentEquals(String.valueOf(ic.getTextBeforeCursor(was.length(),0))))return;
  if(!was.isEmpty()&&Character.isUpperCase(was.charAt(0)))word=word.substring(0,1).toUpperCase(Locale.ROOT)+word.substring(1);
  if(was.isEmpty())ic.commitText(word+" ",1);else if(!swap(ic,was,word+" "))return;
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
  }else if(page==4&&!locked){writing(p);
  }else if(page==12&&!locked){customise(p);
  }else if(page==11&&!locked){new InkPad(u,p,s->{if(locked)return;if(s.equals("⌫"))sendDownUpKeyEvents(KEYCODE_DEL);else if(getCurrentInputConnection()!=null)getCurrentInputConnection().commitText(s,1);});
  }else if(mediaPage()){mediaPanel(p);
  }else if(page==3){
   anchor=-1;
   LinearLayout select=u.line(false);u.add(p,select,1,0,0);
   selectionButton(select,"← Select",-1);selectionButton(select,"Select →",1);
   TextView write=u.button("Write",()->review(false));write.setMinHeight(0);u.add(select,write,1,-1,3);
   for(String items:new String[]{"All|Cut|Copy|Paste","Home|↑|End","←|↓|→|⌫"})panelRow(p,items,s->{
    int n=Arrays.asList("All","Cut","Copy","Paste").indexOf(s);
    if(n>=0)getCurrentInputConnection().performContextMenuAction(new int[]{android.R.id.selectAll,android.R.id.cut,android.R.id.copy,android.R.id.paste}[n]);
    else sendDownUpKeyEvents(new int[]{122,19,123,21,20,22,67}[Arrays.asList("Home","↑","End","←","↓","→","⌫").indexOf(s)]);
   });
  }else if(page==10){
   panelRow(p,"Search|Language|Switch",s->{if(s.equals("Search")){query="";go(0);}else if(s.equals("Switch"))picker();else chooseLanguage();});
   panelRow(p,"Clipboard|Preferences",s->{if(s.equals("Clipboard"))go(7);else settings(1);});
   panelRow(p,"Handwriting|Edit toolbar",s->go(s.equals("Handwriting")?11:12));
  }else if(page==6){
   panelRow(p,"Balanced|Short|Tall",s->{u.p.edit().putInt("Height",Arrays.asList("Balanced","Short","Tall").indexOf(s)).apply();go(0);});
   for(String items:new String[]{"Auto|Full|Split","Left|Right"})panelRow(p,items,s->{u.p.edit().putInt("Reach",Arrays.asList("Auto","Left","Right","Full","Split").indexOf(s)).apply();go(0);});
  }
 }
 int mediaSearch;
 String firstEmoji="",secondEmoji="";
 int mediaSession;
 boolean rendering;
 boolean mediaPage(){return page==2||page==8||page==9;}
 void resetMedia(){
  firstEmoji=secondEmoji="";mediaSession++;rendering=false;
 }
 void openSearch(){
  if(locked||!mediaPage())return;
  mediaSearch=page;query="";page=0;symbols=alt=false;draw();
 }
 void closeSearch(){
  page=mediaSearch;mediaSearch=0;query=null;symbols=alt=false;draw();
 }
 void mediaBar(){
  icon("Close",this::closeSearch,true,0);
  if(query.isEmpty()){
   TextView field=u.label("Search by name, e.g. heart",16,u.sub);u.add(strip,field,1,-1,2);
  }else{
   TextView field=u.label(query,14,u.ink);field.setSingleLine();field.setEllipsize(android.text.TextUtils.TruncateAt.START);
   field.setBackground(u.box(u.key,18));strip.addView(field,u.dp(68),u.dp(36));
   HorizontalScrollView rail=new HorizontalScrollView(this);rail.setHorizontalScrollBarEnabled(false);
   LinearLayout results=u.line(false);rail.addView(results);u.add(strip,rail,1,-1,0);
   String needle=query.trim().toLowerCase(Locale.ROOT);
   for(String[] row:EmojiPanel.load(u)){
    if(row.length!=4||!row[3].toLowerCase(Locale.ROOT).contains(needle))continue;
    TextView face=EmojiArt.tile(u,row[2],24);face.setContentDescription(row[3]);
    face.setOnClickListener(v->{
     if(locked||mediaSearch==0)return;
     page=mediaSearch;mediaSearch=0;query=null;symbols=alt=false;
     pickMedia(row[2]);draw();
    });
    results.addView(face,u.dp(43),toolbar);
    if(results.getChildCount()==18)break;
   }
   if(results.getChildCount()==0)results.addView(u.label("No matches",14,u.sub),u.dp(110),toolbar);
  }
 }
 void pickMedia(String emoji){
  if(page==2){
   InputConnection ic=getCurrentInputConnection();if(ic!=null)ic.commitText(emoji,1);
  }else if(!locked){
   if(firstEmoji.isEmpty()||page==8){firstEmoji=emoji;secondEmoji="";}else secondEmoji=emoji;
  }
 }
 void mediaPanel(LinearLayout p){
  if(locked&&page!=2)return;
  if(page==2){EmojiPanel.open(u,p,!locked,this::pickMedia);return;}
  final boolean gif=page==8;
  if(!firstEmoji.isEmpty()&&(gif||!secondEmoji.isEmpty())){
   ImageView art=new ImageView(this);art.setContentDescription(firstEmoji+" "+secondEmoji);
   art.setImageBitmap(ReactionProvider.render(u,firstEmoji,secondEmoji,256,gif?Math.PI*.5:0));
   art.setScaleType(ImageView.ScaleType.FIT_CENTER);u.add(p,art,1,0,3);
   if(gif){
    art.animate().translationY(-u.dp(6)).setDuration(300).withEndAction(()->{
     if(art.isAttachedToWindow())art.animate().translationY(0).setDuration(300).start();
    }).start();
   }
   String combo=firstEmoji+" "+secondEmoji;
   HashSet<String> favourites=new HashSet<>(u.p.getStringSet("mixes",Collections.emptySet()));
   LinearLayout line=u.line(false);p.addView(line,-1,u.dp(49));
   TextView again=u.button("Back",()->{resetMedia();draw();});again.setMinHeight(0);u.add(line,again,1,-1,3);
   if(!gif){
    TextView fav=u.button(favourites.contains(combo)?"★ Saved":"☆ Save",()->{
     if(!favourites.remove(combo)&&favourites.size()<40)favourites.add(combo);
     u.p.edit().putStringSet("mixes",favourites).apply();draw();
    });fav.setMinHeight(0);u.add(line,fav,1,-1,3);
   }
   boolean supported=ReactionProvider.supports(getCurrentInputEditorInfo(),gif);
   TextView send=u.button(supported?"Insert":"As text",()->sendReaction(gif));
   send.setMinHeight(0);send.setBackground(u.box(u.tint,24));u.add(line,send,1,-1,3);
   return;
  }
  HorizontalScrollView rail=new HorizontalScrollView(this);
  LinearLayout row=u.line(false);rail.addView(row);p.addView(rail,-1,u.dp(38));
  String hint=gif?"Pick a face to animate":firstEmoji.isEmpty()?"Choose two emoji":firstEmoji+"   Add a second emoji";
  TextView label=u.label(hint,14,u.sub);label.setPadding(u.dp(12),0,u.dp(12),0);row.addView(label,-2,u.dp(38));
  if(!firstEmoji.isEmpty()){
   TextView reset=u.button("Clear",()->{resetMedia();draw();});reset.setMinHeight(0);row.addView(reset,u.dp(64),u.dp(35));
  }
  if(firstEmoji.isEmpty()&&!gif)for(String pair:u.p.getStringSet("mixes",Collections.emptySet())){
   String[] parts=pair.split(" ");if(parts.length!=2)continue;
   TextView saved=u.button(pair,()->{firstEmoji=parts[0];secondEmoji=parts[1];draw();});saved.setMinHeight(0);
   row.addView(saved,u.dp(76),u.dp(35));
  }
  TextView paste=u.button("Paste image",()->{
   InputConnection ic=getCurrentInputConnection();
   if(!locked&&ic!=null&&ic.performContextMenuAction(android.R.id.paste))go(0);
  });paste.setMinHeight(0);row.addView(paste,u.dp(110),u.dp(35));
  EmojiPanel.open(u,p,true,emoji->{pickMedia(emoji);draw();});
 }
 void sendReaction(boolean gif){
  if(locked||rendering||getCurrentInputConnection()==null)return;
  String a=firstEmoji,b=secondEmoji;int id=mediaSession;Style style=u;
  if(!ReactionProvider.supports(getCurrentInputEditorInfo(),gif)){
   getCurrentInputConnection().commitText(a+b,1);go(0);return;
  }
  rendering=true;
  worker.execute(()->{
   InputContentInfo result=null;
   try{result=ReactionProvider.create(style,a,b,gif);}catch(java.io.IOException|RuntimeException ignored){}
   final InputContentInfo content=result;
   timer.post(()->{
    if(locked||mediaSession!=id||page!=(gif?8:9))return;
    rendering=false;
    InputConnection ic=getCurrentInputConnection();
    try{
     if(ic!=null&&content!=null&&ic.commitContent(content,InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION,null)){go(0);return;}
    }catch(RuntimeException ignored){}
    Toast.makeText(this,"This app could not insert the image",Toast.LENGTH_SHORT).show();
   });
  });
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
 void translate(String from,String to,String text,CancellationSignal signal,java.util.function.Consumer<String> done){
  String example=Phrasebook.find(Languages.read(this,"phrases.txt"),from,to,text);
  if(!example.isEmpty()){done.accept(example);return;}
  if(Build.VERSION.SDK_INT>=31)LocalTranslation.run(this,from,to,text,signal,done);
  else done.accept("");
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
  translate(langs[from],langs[to],original,task,done);
 }
 String query=null;
 CancellationSignal session;
 ArrayList<String> clips=new ArrayList<>();
 HashMap<String,Long> expiry=new HashMap<>();
 void clearSession(){
  invalidatePrediction();touches.clear();savedWords.clear();secondWords=new String[0];
  dictation=null;resetMedia();mediaSearch=0;showingClip=false;clipChecked=false;inline=false;query=null;clips.clear();expiry.clear();
  if(session!=null)session.cancel();session=null;
 }
 void submitSearch(){
  if(locked||query==null||mediaSearch!=0||query.trim().isEmpty())return;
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
  p.setPadding(u.dp(20),u.dp(13),u.dp(20),0);
  for(int i=0;i<3;i++){
   LinearLayout line=u.line(false);u.add(p,line,1,0,0);
   for(int j=0;j<2;j++){
    String name=names[i][j],id=icons[i][j];LinearLayout tile=u.line(false);
    tile.setBackground(u.box(u.key,32));tile.setPadding(u.dp(11),0,u.dp(9),0);
    tile.addView(new KeyIcon(this,id,u.ink),u.dp(35),-1);
    TextView title=u.label(name,15,u.ink);title.setSingleLine();title.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
    title.setAutoSizeTextTypeUniformWithConfiguration(10,15,1,android.util.TypedValue.COMPLEX_UNIT_SP);
    u.add(tile,title,1,-1,5);if(!second||name.equals("Feedback"))tile.addView(u.label("›",24,u.ink));
    tile.setOnClickListener(v->{switch(name){
     case "Resize":go(6);break;
     case "One-handed":reach(pref("Reach")==2?0:2);break;
     case "Floating":reach(pref("Reach")==5?0:5);break;
     case "Share":startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,"https://github.com/xskysharma/1-key/releases/latest"),"Share 1-key").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));break;
     case "Feedback":try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://github.com/xskysharma/1-key/issues")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}catch(ActivityNotFoundException e){studio();}break;
     case "Undo":undo();break;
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
  foot.addView(edit,new FrameLayout.LayoutParams(u.dp(76),-1,Gravity.END));p.addView(foot,-1,u.dp(44));
 }
 void reach(int mode){u.p.edit().putInt("Reach",mode).apply();go(0);}
 boolean second;
 float startMenu,startMenuY;
 boolean showingClip,clipChecked;
 CharSequence safeClip(boolean recent){
  if(locked)return null;
  ClipboardManager cm=getSystemService(ClipboardManager.class);
  if(cm==null)return null;
  try{
   ClipData clip=cm.getPrimaryClip();
   if(clip==null||clip.getItemCount()==0)return null;
   ClipDescription info=clip.getDescription();
   if(info.getExtras()!=null&&info.getExtras().getBoolean("android.content.extra.IS_SENSITIVE",false))return null;
   if(recent){
    long age=System.currentTimeMillis()-info.getTimestamp();
    if(age<0||age>60000)return null;
   }
   return clip.getItemAt(0).getText();
  }catch(SecurityException ignored){return null;}
 }
 boolean offerClipboard(){
  if(locked||!u.p.getBoolean("Clipboard suggestions",false)||clipChecked&&!showingClip)return false;
  clipChecked=true;
  CharSequence value=safeClip(true);
  if(value==null||value.length()==0||value.length()>512)return false;
  String text=value.toString();showingClip=true;
  icon("Tools",()->go(1),true,0);
  TextView preview=u.button("Paste  ·  "+text,()->{
   CharSequence current=safeClip(true);showingClip=false;
   InputConnection ic=getCurrentInputConnection();
   if(ic!=null&&current!=null&&text.contentEquals(current))ic.commitText(text,1);
   refresh();
  });
  preview.setSingleLine();preview.setEllipsize(android.text.TextUtils.TruncateAt.END);
  preview.setMinHeight(0);preview.setPadding(u.dp(16),0,u.dp(16),0);u.add(strip,preview,1,-1,4);
  icon("Close",()->{showingClip=false;refresh();},true,0);
  timer.postDelayed(()->{if(showingClip){showingClip=false;refresh();}},15000);
  return true;
 }
 void clipboard(LinearLayout p){
  long now=SystemClock.elapsedRealtime();
  clips.removeIf(s->expiry.get(s)<=now);expiry.keySet().retainAll(clips);
  if(locked)return;
  CharSequence text=safeClip(false);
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
   translate(codes[from.getSelectedItemPosition()],codes[to.getSelectedItemPosition()],source,current,finish);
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
  if(strict||locked||symbols||nativePage||!on("Auto-correction"))return false;
  CharSequence left=ic.getTextBeforeCursor(48,0),right=ic.getTextAfterCursor(1,0);
  if(left==null||right!=null&&right.length()>0&&Character.isLetterOrDigit(right.charAt(0)))return false;
  String text=left.toString();String word=text.substring(Math.max(text.lastIndexOf(' '),text.lastIndexOf('\n'))+1);
  if(savedWords.contains(word)||!word.matches("[A-Za-z][a-z]{1,21}"))return false;
  if(secondWords.length>0){
   String lower=word.toLowerCase(Locale.ROOT);
   for(String other:secondWords)if(lower.equals(other))return false;
  }
  String fix=predict(word,language+8);if(fix.isEmpty())return false;
  if(Character.isUpperCase(word.charAt(0)))fix=fix.substring(0,1).toUpperCase(Locale.ROOT)+fix.substring(1);
  if(!swap(ic,word,fix+" "))return false;
  before=word;after=fix+" ";return true;
 }
 boolean fromGrid;
 float touchDX,touchDY;
 void tap(String s){
  dictation=null;showingClip=false;invalidatePrediction();
  if(!fromGrid||locked||query!=null||symbols||nativePage||s.length()!=1||s.charAt(0)<'a'||s.charAt(0)>'z')touches.clear();
  else touches.add(s.charAt(0),touchDX,touchDY);
  InputConnection ic=getCurrentInputConnection();if(ic==null)return;
  if(query!=null){
   if(locked){query=null;return;}
   if(inline&&session!=null)session.cancel();
   switch(s){
    case "⌫":if(!query.isEmpty())query=query.substring(0,query.offsetByCodePoints(query.length(),-1));break;
    case "↵":if(mediaSearch!=0)closeSearch();else if(inline)translateQuery();else submitSearch();return;
    case "⇧":shift=!shift;updateShift();return;
    case "?123":case "ABC":symbols=!symbols;draw();return;
    case "=/<":alt=!alt;draw();return;
    case "☺":case "→":return;
    default:if(query.length()<512)query+=s.equals("SPACE")?" ":shift?s.toUpperCase(Locale.ROOT):s;shift=false;updateShift();
   }
   refresh();return;
  }
  long now=SystemClock.uptimeMillis();
  if(!s.equals("⇧"))lastShift=0;
  if(s.equals("⌫")&&!after.isEmpty()&&swap(ic,after,before)){clearUndo();refresh();return;}
  clearUndo();
  if(!s.equals("SPACE"))lastSpace=0;
  switch(s){
   case "→":sheet=(sheet+1)%Math.max(1,(alphabet.length+26)/27);draw();return;
   case "⇧":if(caps){caps=shift=false;}else if(lastShift!=0&&now-lastShift<350){caps=true;shift=false;}else shift=!shift;lastShift=now;updateShift();return;
   case "?123":case "ABC":symbols=!symbols;alt=false;draw();return;
   case "=/<":alt=!alt;draw();return;
   case "☺":go(2);return;
   case "⌫":sendDownUpKeyEvents(KEYCODE_DEL);break;
   case "↵":if(action<2||!ic.performEditorAction(action))sendDownUpKeyEvents(KEYCODE_ENTER);break;
   case "SPACE":
    if(correct(ic)){lastSpace=0;break;}
    if(!locked&&on("Double-space full stop")&&now-lastSpace<340&&lastSpace!=0&&String.valueOf(ic.getTextBeforeCursor(2,0)).matches("[\\p{L}\\d] ")){
     ic.beginBatchEdit();try{if(ic.deleteSurroundingText(1,0))ic.commitText(". ",1);}finally{ic.endBatchEdit();}lastSpace=0;shift=true;updateShift();
    }else{ic.commitText(" ",1);lastSpace=now;}break;
   default:
    if(!locked&&s.length()==1&&".,!?".contains(s)&&u.p.getBoolean("Auto-space after punctuation",false)){ic.commitText(s+" ",1);break;}
    if(symbols&&s.equals("'")&&on("Auto-switch after apostrophes")){ic.commitText(s,1);symbols=alt=false;draw();return;}
    ic.commitText(shift||caps?s.toUpperCase(Locale.ROOT):s,1);if(shift){shift=false;updateShift();}
  }
  if(!locked && page==0){timer.removeCallbacks(redraw);timer.postDelayed(redraw,20);}
 }
 final Runnable redraw=this::refresh;
 // Click listeners stay on each key for accessibility. Physical input is owned
 // by one view, including when two fingers land on the same TextView.
 final class Pad extends LinearLayout {
  final ArrayList<TextView> views=new ArrayList<>();
  KeyGrid grid;
  Pad(){super(OneKeyImeService.this);setOrientation(VERTICAL);}
  protected void onLayout(boolean changed,int l,int t,int r,int b){
   super.onLayout(changed,l,t,r,b);
   views.clear();grid=new KeyGrid(getWidth(),getHeight(),u.dp(2.2f),u.dp(5));
   for(int i=0;i<getChildCount();i++){
    LinearLayout row=(LinearLayout)getChildAt(i);
    for(int j=0;j<row.getChildCount();j++){
     if(!(row.getChildAt(j) instanceof TextView))continue;
     TextView key=(TextView)row.getChildAt(j);
     int left=j==0?0:key.getLeft(),right=j==row.getChildCount()-1?getWidth():key.getRight();
     grid.add(new KeyGrid.Cell((String)key.getTag(),views.size(),left,row.getTop(),right,row.getBottom(),
       key.getLeft()-left+key.getPaddingLeft(),right-key.getRight()+key.getPaddingRight()));
     views.add(key);
    }
   }
  }
  public boolean dispatchTouchEvent(MotionEvent event){
   if(this!=pad||grid==null)return false;
   int action=event.getActionMasked(),index=event.getActionIndex();
   if(action==MotionEvent.ACTION_CANCEL){resetTouches();return true;}
   if(action==MotionEvent.ACTION_DOWN)resetTouches();
   if(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_POINTER_DOWN){
    int id=event.getPointerId(index);
    float x=event.getX(index),y=event.getY(index);
    KeyGrid.Cell cell=grid.hit(x,y);
    if(cell==null||order.fingers.containsKey(id))return true;
    boolean overlapping=!order.fingers.isEmpty();
    for(Touch prior:order.fingers.values()){
     if(prior.menu)return true;
     prior.rollover();
    }
    Touch tap=new Touch(grid,cell,views.get(cell.index),x,y,event.getEventTime());
    order.start(id,tap);
    tap.begin(overlapping);
   }else if(action==MotionEvent.ACTION_MOVE){
    for(int i=0;i<event.getPointerCount();i++){
     Touch t=order.fingers.get(event.getPointerId(i));
     if(t!=null)t.move(event,i,false);
    }
   }else if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_POINTER_UP){
    boolean cancel=Build.VERSION.SDK_INT>=33&&(event.getFlags()&MotionEvent.FLAG_CANCELED)!=0;
    Touch t=order.release(event.getPointerId(index),cancel);
    if(t!=null){
     if(!cancel)t.move(event,index,true);
     t.stop();
    }
    Touch ready;
    while((ready=order.next())!=null)ready.commit();
    if(action==MotionEvent.ACTION_UP&&!order.fingers.isEmpty())resetTouches();
   }
   return true;
  }
 }
 String symbol(String key){
  int i="qwertyuiopasdfghjklzxcvbnm".indexOf(key);
  return i<0?"":"1234567890@#$%&-+()!?/:;*=".substring(i,i+1);
 }
 final class Touch {
  final String s;
  final View view;
  final KeyGrid grid;
  final KeyGrid.Cell cell;
  final long downTime;
  float x,y,endX,endY,travel;
  long elapsed;
  boolean held,overlap,crossed;
  String label;
  Touch(KeyGrid grid,KeyGrid.Cell cell,View view,float x,float y,long time){
   this.grid=grid;this.cell=cell;this.view=view;this.s=cell.key;
   this.x=endX=x;this.y=endY=y;downTime=time;
  }
  void begin(boolean overlapping){
   overlap=overlapping;
   feedback(view,true);
   if(!locked&&on("Key pop-up")&&s.length()<=2&&Character.isLetterOrDigit(s.charAt(0))){
    label=shift||caps?s.toUpperCase(Locale.ROOT):s;frame.invalidate();
   }
   tracing=!strict&&!overlap&&query==null&&!locked&&!symbols&&!nativePage&&cell.letter()&&on("Glide typing");
   if(tracing){
    visible=on("Glide trail");previousX=x;previousY=y;
    originX=-board.getX()-pad.getX();originY=-board.getY()-pad.getY();
    trail.reset();if(visible)trail.moveTo(x-originX,y-originY);
   }
   if(on("Haptics")){
    int kind=pref("Tap feel");
    int effect=kind==1?HapticFeedbackConstants.CLOCK_TICK:kind==2?HapticFeedbackConstants.VIRTUAL_KEY:
       Build.VERSION.SDK_INT>=27?HapticFeedbackConstants.KEYBOARD_PRESS:HapticFeedbackConstants.KEYBOARD_TAP;
    view.performHapticFeedback(effect);
   }
   if(u.p.getBoolean("Sound",false)&&!locked)getSystemService(android.media.AudioManager.class).playSoundEffect(android.media.AudioManager.FX_KEYPRESS_STANDARD);
   if(!overlap)timer.postAtTime(s.equals("⌫")?repeat:hold,downTime+new int[]{300,250,500}[pref("Hold time")]);
  }
  void popup(Canvas c){
   if(label==null||held||travel>=cell.width*.5f)return;
   float w=Math.min(cell.width+u.dp(8),u.dp(48)),h=Math.min(rowH,u.dp(43));
   float cx=Math.max(w/2,Math.min(frame.getWidth()-w/2,board.getX()+pad.getX()+cell.cx));
   float bottom=board.getY()+pad.getY()+cell.top+u.dp(1);
   bubble.setColor(u.dark?0xff455c89:0xffc1d7fe);
   c.drawRoundRect(cx-w/2,bottom-h,cx+w/2,bottom,u.dp(14),u.dp(14),bubble);
   bubble.setTextAlign(Paint.Align.CENTER);bubble.setTextSize(Math.min(h*.68f,w*.7f));
   bubble.setColor(u.ink);
   c.drawText(label,cx,bottom-h*.5f-(bubble.ascent()+bubble.descent())*.5f,bubble);
  }
  void rollover(){
   overlap=true;tracing=false;timer.removeCallbacks(hold);timer.removeCallbacks(repeat);
   if(erase){dismissHints();held=true;}
   trail.reset();frame.invalidate();
  }
  void stop(){
   timer.removeCallbacks(hold);timer.removeCallbacks(repeat);
   boolean stillDown=false;
   for(Touch t:order.fingers.values())if(t!=this&&t.view==view)stillDown=true;
   feedback(view,stillDown);
   if(menu)board.setAlpha(1);
   dismissHints();
   if(tracing)trail.reset();
   frame.invalidate();
  }
  final Runnable repeat=new Runnable(){public void run(){
   if(!order.fingers.containsValue(Touch.this)||overlap||erase)return;
   held=true;tap("⌫");timer.postDelayed(this,60);
  }};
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
   lp.leftMargin=Math.max(0,Math.min(frame.getWidth()-u.dp(110),(int)(x+board.getX())-u.dp(33)-frame.getPaddingLeft()));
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
  float originX,originY;
  float previousX,previousY;
  float[] xs,ys;int count;
  void record(float a,float b){
   if(count>1&&Math.hypot(a-xs[count-1],b-ys[count-1])<u.dp(3)){count--;}
   if(count==xs.length){for(int i=1;i<count/2;i++){xs[i]=xs[i*2];ys[i]=ys[i*2];}count/=2;}
   xs[count]=a;ys[count++]=b;
  }
  String shape(){
   StringBuilder q=new StringBuilder(1100);
   for(KeyGrid.Cell k:grid.letters){if(k==null)return "";point(q,k.cx,k.cy);}
   for(int j=0;j<count;j++)point(q,xs[j],ys[j]);
   return q.toString();
  }
  void point(StringBuilder q,float a,float b){
   KeyGrid.Cell ref=grid.letters['q'-'a'];
   q.append(Math.round(100*(a-ref.cx)/ref.width)).append(',').append(Math.round(135*(b-ref.cy)/ref.height)).append(',');
  }
  void sample(float a,float b){
   travel=Math.max(travel,(float)Math.hypot(a-x,b-y));
   if(!tracing||held||travel<Math.max(u.dp(8),cell.width*.24f))return;
   timer.removeCallbacks(hold);
   if(xs==null){xs=new float[88];ys=new float[88];record(x,y);}
   record(a,b);
   KeyGrid.Cell key=grid.hit(a,b);
   if(key!=null&&key!=cell&&key.letter())crossed=true;
   if(visible&&travel>cell.width*.55f){
    trail.quadTo(previousX-originX,previousY-originY,(a+previousX)*.5f-originX,(b+previousY)*.5f-originY);
    frame.postInvalidateOnAnimation();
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
  void move(MotionEvent e,int index,boolean up){
   endX=e.getX(index);endY=e.getY(index);elapsed=e.getEventTime()-downTime;
   if(menu){highlight(endX-x>u.dp(21));return;}
   if(overlap)return;
   if(!held){
    for(int i=0;i<e.getHistorySize();i++)sample(e.getHistoricalX(index,i),e.getHistoricalY(index,i));
    sample(endX,endY);
    if(!s.equals("⌫")&&travel>u.dp(10))timer.removeCallbacks(hold);
    if(query==null&&!locked&&s.equals("⌫")&&on("Glide delete")){
     if(x-endX>u.dp(44)&&Math.abs(endY-y)<rowH){
      timer.removeCallbacks(repeat);timer.removeCallbacks(redraw);erase=true;preview(x-endX);
     }else if(erase){dismissHints();deletion="";}
    }
   }
   if(!up&&query==null&&(!held||dragging)&&s.equals("SPACE")&&on("Glide cursor control")){
    int step=u.dp(new int[]{13,8,20}[pref("Cursor speed")]);
    if(!dragging&&Math.abs(endX-x)<Math.max(step,halfPitch)&&Math.abs(endY-y)<u.dp(30))return;
    int dx=(int)((endX-x)/step),dy=(int)((endY-y)/u.dp(26));
    if(dx!=0||dy!=0){
     dragging=held=true;timer.removeCallbacks(hold);
     for(int i=0;i<Math.min(8,Math.abs(dx));i++)sendDownUpKeyEvents(dx<0?21:22);
     if(dy!=0)sendDownUpKeyEvents(dy<0?19:20);
     x+=dx*step;y+=dy*u.dp(26);
    }
   }
  }
  void commit(){
   if(menu){
    if(Math.abs(endX-x)<u.dp(100)&&Math.abs(endY-y)<rowH*2){
     if(oneHand)reach(pref("Reach")==2?0:2);else studio();
    }
    return;
   }
   if(held)return;
   if(erase){if(deletion.isEmpty())refresh();else deleteWord();return;}
   if(!strict&&!overlap&&!nativePage&&!symbols&&cell.letter()&&u.p.getBoolean("Flick symbols",false)
      &&endY-y>u.dp(new int[]{32,23,42}[pref("Flick sensitivity")])&&Math.abs(endX-x)<halfPitch&&travel<rowH*1.35f){
    tap(symbol(s));return;
   }
   if(tracing&&KeyGrid.glide(travel,cell.width,count,elapsed,crossed)){
    String result=predict(shape(),language+16);
    if(!result.isEmpty()){
     InputConnection ic=getCurrentInputConnection();if(ic==null)return;
     clearUndo();touches.clear();glideChoices=result.split("[|]");String w=glideChoices[0];
     inserted=(caps?w.toUpperCase(Locale.ROOT):shift?w.substring(0,1).toUpperCase(Locale.ROOT)+w.substring(1):w)+" ";
     ic.commitText(inserted,1);shift=false;updateShift();refresh();return;
    }
   }
   if(!overlap&&(endY < -rowH || endY > grid.height+rowH || endX < -cell.width || endX > grid.width+cell.width))return;
   KeyGrid.Cell target=strict||overlap||nativePage?cell:grid.settle(cell,x,y,endX,endY,travel);
   fromGrid=true;touchDX=(x-target.cx)/target.width;touchDY=(y-target.cy)/target.height;
   try{if(target==cell)view.performClick();else tap(target.key);}finally{fromGrid=false;touchDX=touchDY=0;}
  }
 }
}
