package com.onewave.onekey.service;
import java.util.*;
public class TypingAssistTest {
 static void check(boolean value){if(!value)throw new AssertionError();}
 static String[] strip(String text,String token,String raw){
  return TypingAssist.compose(token,raw,"",TypingAssist.context(text,token,true),new String[0],Collections.emptySet());
 }
 public static void main(String[] args){
  TypingAssist t=new TypingAssist();
  TypingAssist.Lexicon vocab=new TypingAssist.Lexicon("good food hood how are you hello hi world keyboard kya nahi hk god help wrongly detecting not no kaise kaiser");
  for(char c:"giod".toCharArray())t.add(c,c=='i'?.45f:0,0);
  check("good".equals(t.closest(vocab,"giod")));
  check(t.score("good")<t.score("hood"));
  check(t.closest(vocab,"different").isEmpty());
  TypingAssist copy=t.snapshot();t.clear();check(copy.score("good")<.6f&&t.typed.length()==0);
  for(String[] pair:new String[][]{{"ksya","kya"},{"helo","hello"},{"wrold","world"},{"keybaord","keyboard"},{"good",""},{"wronglg","wrongly"},{"dstecting","detecting"},{"noy","not"},{"hkw","how"},{"kaisr","kaise"}}){
   t.clear();for(char c:pair[0].toCharArray())t.add(c,0,0);
   check(t.closest(vocab,pair[0]).equals(pair[1]));
  }
  check(Arrays.equals(strip("Hi h","h","h|hi|how"),new String[]{"h","how","ho"}));
  check(strip("hi how a","a","a|and|any")[1].equals("are"));
  check(strip("hi how are ","","")[0].equals("you"));
  check(strip("aap kaise h","h","h|hi|how")[1].equals("ho"));
  check(strip("kya kar r","r","")[1].equals("rahe"));
  check(strip("kaise","kaise","कैसे|kaise ho|kaise hain")[1].equals("कैसे"));
  check(TypingAssist.compose("hel","hello|help","","".split(" "),new String[]{"helado"},Collections.emptySet())[2].equals("helado"));
  System.out.println("Typing, spatial ranking and bilingual context tests passed");
 }
}
