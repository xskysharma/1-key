package com.onewave.onekey.service;
import java.util.*;

/** Offline block-print recogniser. Compare distance fields so direction, stroke
 * order and the number of motion events do not determine the answer. */
final class BlockLetters {
 static final String ABC="ABCDEFGHIJKLMNOPQRSTUVWXYZ";
 static final String[] FORMS={
   "095099/2474", "0900508173430383955909", "90100306192979", "0900508195985909",
   "90000999/0484", "900009/0484", "90100306192979989454", "0009/9099/0494",
   "0090/5059/0999", "0090/70771808", "0009/900499", "000999", "0900559099",
   "09009990", "208093968919060320", "09007091937404", "208093968919060320/5699",
   "09007091937404/4499", "9010021475968919", "0090/5059", "000719798790",
   "005990", "0029557990", "0099/9009", "005590/5559", "00900999"
 };
 static final int SIDE=18;
 static final List<float[]> templates=new ArrayList<>();
 static final String aliases=ABC+"AIYBGJF";
 static {
  for(String letters:FORMS)templates.add(template(letters));
  for(String other:new String[]{"0950/5099/2474","5059","005590/5509","0900/0060826404/0464866909","901003061929899454","70773909","0009/0090/0474"})
   templates.add(template(other));
 }
 static float[] template(String data){
  List<float[]> lines=new ArrayList<>();
  for(String segment:data.split("/")){
   float[] line=new float[segment.length()];
   for(int i=0;i<line.length;i++)line[i]=segment.charAt(i)-'0';
   lines.add(line);
  }
  return feature(lines);
 }
 static float[] feature(List<float[]> ink){
  float left=Float.MAX_VALUE,top=Float.MAX_VALUE,right=-Float.MAX_VALUE,bottom=-Float.MAX_VALUE;
  for(float[] stroke:ink)for(int i=0;i+1<stroke.length;i+=2){
   left=Math.min(left,stroke[i]);right=Math.max(right,stroke[i]);
   top=Math.min(top,stroke[i+1]);bottom=Math.max(bottom,stroke[i+1]);
  }
  float span=Math.max(right-left,bottom-top);
  if(span<.01f)return null;
  float sx=(SIDE-3)/Math.max(right-left,span*.32f),sy=(SIDE-3)/Math.max(bottom-top,span*.32f);
  float[] f=new float[SIDE*SIDE];Arrays.fill(f,6);
  for(float[] stroke:ink){
   float x=0,y=0;
   for(int i=0;i+1<stroke.length;i+=2){
    float nx=(stroke[i]-(right+left)/2)*sx+(SIDE-1)*.5f;
    float ny=(stroke[i+1]-(top+bottom)/2)*sy+(SIDE-1)*.5f;
    if(i==0){x=nx;y=ny;}
    int steps=Math.max(1,(int)Math.ceil(Math.hypot(nx-x,ny-y)*2));
    for(int step=0;step<=steps;step++){
     int a=Math.round(x+(nx-x)*step/steps),b=Math.round(y+(ny-y)*step/steps);
     f[a+SIDE*b]=0;
    }
    x=nx;y=ny;
   }
  }
  for(int i=0;i<f.length;i++){
   if(i%SIDE>0)f[i]=Math.min(f[i],f[i-1]+1);
   if(i>=SIDE)f[i]=Math.min(f[i],f[i-SIDE]+1);
  }
  for(int i=f.length-1;i>=0;i--){
   if(i%SIDE<SIDE-1)f[i]=Math.min(f[i],f[i+1]+1);
   if(i<f.length-SIDE)f[i]=Math.min(f[i],f[i+SIDE]+1);
  }
  return f;
 }
 static String rank(float[] ink){
  if(ink==null)return "";
  float[] scores=new float[26];Arrays.fill(scores,Float.MAX_VALUE);
  for(int i=0;i<templates.size();i++){
   float[] sample=templates.get(i);float error=0;
   for(int j=0;j<ink.length;j++){float d=ink[j]-sample[j];error+=d*d;}
   int idx=aliases.charAt(i)-'A';scores[idx]=Math.min(scores[idx],error);
  }
  StringBuilder out=new StringBuilder();
  for(int j=0;j<4;j++){
   int best=0;for(int i=1;i<scores.length;i++)if(scores[i]<scores[best])best=i;
   out.append(ABC.charAt(best));scores[best]=Float.MAX_VALUE;
  }
  return out.toString();
 }
}
