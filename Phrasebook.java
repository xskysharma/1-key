package com.onewave.onekey.service;
import java.util.Locale;
final class Phrasebook {
 static String find(String data,String from,String to,String input){
  if(from.equals(to))return input;
  boolean hindi=from.equals("hi")&&to.equals("en");
  if(!hindi&&!(from.equals("en")&&to.equals("hi")))return "";
  String query=input.trim().toLowerCase(Locale.ROOT).replaceAll("[.!?।]+$","").trim().replaceAll("\\s+"," ");
  if(query.isEmpty())return "";
  for(String item:data.split("\n")){
   String[] parts=item.split("[|]");
   if(parts.length!=3)continue;
   if(hindi&&(query.equals(parts[1])||query.equals(parts[2])))return parts[0];
   if(!hindi&&query.equals(parts[0]))return parts[2];
  }
  return "";
 }
}
