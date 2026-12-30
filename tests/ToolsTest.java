package com.onewave.onekey.service;
import java.util.*;
public class ToolsTest {
 static void check(boolean yes){if(!yes)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  for(int i=0;i<26;i++)check(BlockLetters.rank(BlockLetters.template(BlockLetters.FORMS[i])).charAt(0)=='A'+i);
  check(BlockLetters.rank(BlockLetters.feature(Collections.emptyList())).isEmpty());
  List<float[]> draw=Arrays.asList(new float[]{10,70,11,13},new float[]{32,45,13,44},new float[]{32,15,33,72});
  check(BlockLetters.rank(BlockLetters.feature(draw)).startsWith("H"));
  check(BlockLetters.rank(BlockLetters.feature(Arrays.asList(new float[]{20,55,18,205,142,206}))).startsWith("L"));
  check(Writing.options("send it","send it").get("Polite").equals("Could you please send it?"));
  check(Writing.options("I can't wait","I can't wait").get("Formal").equals("I cannot wait"));
  check(Writing.options("happy birthday","happy birthday").get("Add emoji").endsWith("🎉"));
  check(Writing.options("I is","I am").get("Proofread").equals("I am"));
  String data=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("phrases.txt")),"UTF-8");
  check(Phrasebook.find(data,"en","hi","How Are You?").equals("आप कैसे हैं"));
  check(Phrasebook.find(data,"hi","en","namaste").equals("hello"));
  check(Phrasebook.find(data,"hi","en","धन्यवाद।").equals("thank you"));
  check(Phrasebook.find(data,"es","en","namaste").isEmpty());
  System.out.println("Writing and block-letter template tests passed");
 }
}
