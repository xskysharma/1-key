package com.onewave.onekey;
import android.content.ComponentName;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.Locale;

/** A repeatable phone check. No raw coordinates, history or network traffic. */
final class TapCheck {
 static final String SEQUENCE="qazwsxedcrfvtgbyhnujmikolp"+"lloo"+"hi"+"how"+"are"+"you";
 static void show(Style u,LinearLayout parent){
  InputMethodManager manager=u.c.getSystemService(InputMethodManager.class);
  String id=Settings.Secure.getString(u.c.getContentResolver(),Settings.Secure.DEFAULT_INPUT_METHOD);
  ComponentName ime=id==null?null:ComponentName.unflattenFromString(id);
  if(ime==null||!ime.getPackageName().equals(u.c.getPackageName())){
   u.add(parent,u.label("Choose 1-key, then reopen this check.",17,u.ink),0,-2,14);
   u.add(parent,u.button("Choose keyboard",manager::showInputMethodPicker),0,-2,8);return;
  }
  TextView status=u.label("",16,u.sub);
  TextView target=u.label("",36,u.ink);target.setBackground(u.box(u.tint,24));
  TextView feedback=u.label("",16,u.ink);
  EditText input=new EditText(u.c);
  input.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING|EditorInfo.IME_ACTION_DONE);
  input.setSingleLine(true);input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
  input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(SEQUENCE.length())});
  input.setSaveEnabled(false);input.setHint("Tap the highlighted letter");input.setTextColor(u.ink);input.setHintTextColor(u.sub);
  input.setBackground(u.box(u.key,18));input.setPadding(u.dp(12),0,u.dp(12),0);
  u.add(parent,status,0,u.dp(30),3);u.add(parent,target,0,u.dp(72),4);
  u.add(parent,feedback,0,u.dp(42),2);u.add(parent,input,0,u.dp(49),4);
  u.add(parent,u.button("Start again",()->{input.setText("");input.requestFocus();manager.showSoftInput(input,0);}),0,u.dp(48),4);
  input.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int start,int count,int after){}
   public void onTextChanged(CharSequence s,int start,int before,int count){}
   public void afterTextChanged(Editable value){
    int n=value.length(),hits=0;
    for(int i=0;i<n;i++)if(SEQUENCE.charAt(i)==Character.toLowerCase(value.charAt(i)))hits++;
    status.setText(n+" of "+SEQUENCE.length()+" presses    ·    "+hits+" correct");
    target.setText(n==SEQUENCE.length()?hits+" / "+n:String.valueOf(SEQUENCE.charAt(n)).toUpperCase(Locale.ROOT));
    if(n==0)feedback.setText("Type one letter at a time. No spaces.");
    else{
     char expected=SEQUENCE.charAt(n-1),actual=Character.toLowerCase(value.charAt(n-1));
     feedback.setText(actual==expected?"✓  "+expected:"Expected "+expected+"   ·   Received "+actual);
    }
   }
  });
  input.setText("");input.post(()->{input.requestFocus();manager.showSoftInput(input,0);});
 }
}
