package com.onewave.onekey;
import android.content.*;
import java.util.*;
import java.io.*;
import org.json.*;
public final class Languages {
 public static String read(Context c,String name){
  try(BufferedReader b=new BufferedReader(new InputStreamReader(c.getAssets().open(name),"UTF-8"))){
   StringBuilder s=new StringBuilder();String line;
   while((line=b.readLine())!=null)s.append(line).append('\n');
   return s.toString();
  }catch(IOException e){return "";}
 }
 static JSONObject data;
 public static synchronized JSONObject all(Context c){
  if(data==null)try{data=new JSONObject(read(c,"languages.json"));}catch(Exception e){data=new JSONObject();}
  return data;
 }
 public static String[] codes(Context c){
  ArrayList<String> codes=new ArrayList<>();
  Iterator<String> it=all(c).keys();
  while(it.hasNext()){String item=it.next();if(!item.equals("en"))codes.add(item);}
  Collections.sort(codes,(a,b)->name(a).compareToIgnoreCase(name(b)));
  codes.remove("hi");codes.add(0,"hi");codes.add(0,"en");codes.add(0,"mix");
  return codes.toArray(new String[0]);
 }
 public static String name(String id){
  if(id.equals("mix"))return "English + Hinglish";
  Locale l=Locale.forLanguageTag(id);
  return l.getDisplayName(Locale.ENGLISH)+"  ·  "+l.getDisplayName(l);
 }
 public static String[] rows(Context c,String tag){
  String lang=Locale.forLanguageTag(tag).getLanguage();
  String chars=all(c).optString(tag,"");
  if(lang.equals("hi"))chars="क ख ग घ ङ च छ ज झ ञ ट ठ ड ढ ण त थ द ध न प फ ब भ म य र ल व श ष स ह ा ि ी ु ू े ै ो ौ ् ं ँ ः ृ अ आ इ ई उ ऊ ऋ ए ऐ ओ औ क्ष त्र ज्ञ श्र ़ ।";
  if(lang.equals("ru"))chars="й ц у к е н г ш щ з х ъ ф ы в а п р о л д ж э я ч с м и т ь б ю ё";
  if(lang.equals("ar"))chars="ض ص ث ق ف غ ع ه خ ح ج د ش س ي ب ل ا ت ن م ك ط ئ ء ؤ ر لا ى ة و ز ظ ذ أ إ آ َ ِ ُ ّ ْ";
  LinkedHashSet<String> letters=new LinkedHashSet<>();
  if(chars.contains("a ")&&chars.contains("e "))for(char a:"qwertyuiopasdfghjklzxcvbnm".toCharArray())letters.add(String.valueOf(a));
  for(String s:chars.split(" "))if(!s.isEmpty()&&!s.contains("-")&&!s.contains("\\"))letters.add(s);
  return letters.toArray(new String[0]);
 }
}
