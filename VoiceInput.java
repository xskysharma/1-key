package com.onewave.onekey;

import android.app.Activity;
import android.content.*;
import android.os.*;
import android.speech.RecognizerIntent;
import android.view.inputmethod.EditorInfo;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.UUID;

/** Optional system speech UI. Never send the host field to an external recogniser.
 * Results live in this process until offered once to the original editor. */
public final class VoiceInput extends Activity {
 private static String request,owner,words;
 private static int field;
 private static final Handler main=new Handler(Looper.getMainLooper());
 private static final Runnable expiry=VoiceInput::clear;
 static void clear(){
  main.removeCallbacks(expiry);
  words=request=owner=null;field=0;
 }
 public static void start(Context c,EditorInfo info){
  if(info==null||info.packageName==null)return;
  clear();request=UUID.randomUUID().toString();owner=info.packageName;field=info.fieldId;
  main.postDelayed(expiry,90000);
  try{c.startActivity(new Intent(c,VoiceInput.class).putExtra("request",request).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS));}
  catch(RuntimeException e){clear();Toast.makeText(c,"Speech input unavailable",Toast.LENGTH_SHORT).show();}
 }
 public static String take(EditorInfo info,boolean locked){
  if(words==null)return null;
  String value=!locked&&info!=null&&owner.equals(info.packageName)&&field==info.fieldId?words:null;
  clear();return value;
 }
 private boolean valid(){
  return request!=null&&request.equals(getIntent().getStringExtra("request"));
 }
 protected void onCreate(Bundle state){
  super.onCreate(state);
  if(!valid()){finish();return;}
  if(state!=null)return;
  Intent intent=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
    .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true)
    .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1);
  try{startActivityForResult(intent,1);}
  catch(ActivityNotFoundException|SecurityException e){
   clear();Toast.makeText(this,"No speech recogniser is available",Toast.LENGTH_SHORT).show();finish();
  }
 }
 protected void onActivityResult(int code,int result,Intent data){
  super.onActivityResult(code,result,data);
  if(valid()){
   ArrayList<String> choices=null;
   if(code==1&&result==RESULT_OK&&data!=null){
    try{choices=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);}catch(RuntimeException ignored){}
   }
   if(choices==null||choices.isEmpty()||choices.get(0)==null||choices.get(0).trim().isEmpty())clear();
   else{
    String value=choices.get(0).trim();
    words=value.substring(0,Math.min(value.length(),2000));
    main.removeCallbacks(expiry);main.postDelayed(expiry,20000);
   }
  }
  finish();
 }
}
