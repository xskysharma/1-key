package com.onewave.onekey.service;

import java.util.Locale;
import java.util.LinkedHashMap;

/** Small, deterministic edits. Every change is presented for explicit acceptance. */
final class Writing {
 static String replace(String s,String from,String to){
  return s.replaceAll("(?iu)\\b(?:"+from+")\\b",to);
 }
 static String capital(String s){
  return s.isEmpty()?s:s.substring(0,1).toUpperCase(Locale.ROOT)+s.substring(1);
 }
 static String reaction(String s){
  String text=s.toLowerCase(Locale.ROOT);
  if(text.matches("(?s).*\\b(birthday|celebrate|congratulations|congrats|party)\\b.*"))return "🎉";
  if(text.matches("(?s).*\\b(sorry|thank|thanks|please|shukriya|dhanyavaad)\\b.*"))return "🙏";
  if(text.matches("(?s).*\\b(love|pyaar|miss you)\\b.*"))return "❤️";
  if(text.matches("(?s).*\\b(hello|hi|bye|namaste)\\b.*"))return "👋";
  if(text.matches("(?s).*\\b(coffee|chai|tea)\\b.*"))return "☕";
  if(text.matches("(?s).*\\b(laugh|haha|lol)\\b.*"))return "😂";
  if(text.matches("(?s).*\\b(night|sleep|dreams)\\b.*"))return "🌙";
  if(text.matches("(?s).*\\b(great|awesome|amazing|perfect)\\b.*"))return "🙌";
  return "🙂";
 }
 static LinkedHashMap<String,String> options(String raw,String proof){
  LinkedHashMap<String,String> out=new LinkedHashMap<>();
  String s=proof.trim();
  if(s.isEmpty())return out;
  if(!raw.equals(proof))out.put("Proofread",proof);
  String shortText=replace(s,"in order to","to");
  shortText=replace(shortText,"at this point in time|at the present time","now");
  shortText=replace(shortText,"due to the fact that","because");
  shortText=replace(shortText,"a large number of","many");
  shortText=replace(shortText,"as soon as possible","soon");
  if(!shortText.equals(s))out.put("Shorter",capital(shortText));
  String polite=s.replaceFirst("(?i)^(?:can you|could you|will you) (?!please )","Could you please ");
  if(s.matches("(?is)^(send|share|check|give|call|let|tell|wait|confirm|reply|help)\\b.*"))
   polite="Could you please "+s.substring(0,1).toLowerCase(Locale.ROOT)+s.substring(1).replaceFirst("[.!]$","")+'?';
  if(!polite.equals(s))out.put("Polite",polite);
  String formal=replace(s,"thanks","thank you");
  String[][] pairs={{"can't|can’t","cannot"},{"i'm|i’m","I am"},{"won't|won’t","will not"},{"don't|don’t","do not"},{"asap","as soon as possible"},{"gonna","going to"},{"pls|plz","please"},{"wanna","want to"}};
  for(String[] p:pairs)formal=replace(formal,p[0],p[1]);
  formal=capital(formal);
  if(!formal.equals(s))out.put("Formal",formal);
  String friend=replace(s,"thank you","thanks").replaceFirst("(?i)^hello\\b","Hi");
  friend=replace(friend,"let me know","keep me posted");
  friend=replace(friend,"I am","I’m");
  if(!friend.equals(s))out.put("Friendly",capital(friend));
  out.put("Add emoji",s+" "+reaction(s));
  if(!s.equals(s.toLowerCase(Locale.ROOT)))out.put("Lowercase",s.toLowerCase(Locale.ROOT));
  if(!s.equals(s.toUpperCase(Locale.ROOT)))out.put("Uppercase",s.toUpperCase(Locale.ROOT));
  return out;
 }
}
