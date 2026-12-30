package com.onewave.onekey.service;

import java.util.*;

/** A bounded memory of this word only. The spatial model never commits text. */
final class TypingAssist {
 static final int MAX=25;
 private static final String ABC="qwertyuiopasdfghjklzxcvbnm";
 final StringBuilder typed=new StringBuilder(MAX);
 final float[] x=new float[MAX],y=new float[MAX];
 static float x(char c){
  int i=ABC.indexOf(c);return i<10?i:i<19?i-9.5f:i-17.5f;
 }
 static float y(char c){
  int i=ABC.indexOf(c);return i<10?0:i<19?1:2;
 }
 void add(char c,float dx,float dy){
  if(ABC.indexOf(c)<0||typed.length()==MAX)clear();
  if(ABC.indexOf(c)<0)return;
  int n=typed.length();
  typed.append(c);
  x[n]=x(c)+Math.max(-.5f,Math.min(.5f,dx));
  y[n]=y(c)+Math.max(-.5f,Math.min(.5f,dy));
 }
 void clear(){typed.setLength(0);Arrays.fill(x,0);Arrays.fill(y,0);}
 TypingAssist snapshot(){
  TypingAssist copy=new TypingAssist();
  copy.typed.append(typed);System.arraycopy(x,0,copy.x,0,MAX);System.arraycopy(y,0,copy.y,0,MAX);
  return copy;
 }
 float penalty(int index,char alternative){
  if(typed.charAt(index)==alternative)return 0;
  float dx=x[index]-x(alternative),dy=y[index]-y(alternative);
  return Math.min(1.65f,.14f+.63f*(dx*dx+dy*dy));
 }
 // Banded Damerau-Levenshtein for single-key slips, extra letters and transpositions.
 float score(String word){
  int m=word.length(),n=typed.length();
  if(Math.abs(m-n)>1||n<2||m>MAX)return 99;
  float[][] rows=scratch;
  Arrays.fill(rows[0],99);rows[0][0]=0;rows[0][1]=1;
  for(int i=1;i<=n;i++){
   float[] row=rows[i%3],prev=rows[(i+2)%3],older=rows[(i+1)%3];
   row[0]=i;
   int start=Math.max(1,i-1),end=Math.min(m,i+1);
   if(start>1)row[start-1]=99;
   row[end+1]=99;
   for(int j=start;j<=end;j++){
    float missing=j>1&&word.charAt(j-1)==word.charAt(j-2)?.61f:1f;
    float cost=Math.min(prev[j]+.99f,Math.min(row[j-1]+missing,prev[j-1]+penalty(i-1,word.charAt(j-1))));
    if(i>1&&j>1&&typed.charAt(i-2)==word.charAt(j-1)&&typed.charAt(i-1)==word.charAt(j-2))
      cost=Math.min(cost,older[j-2]+.68f);
    row[j]=cost;
   }
  }
  return rows[n%3][m];
 }
 private final float[][] scratch=new float[3][MAX+2];

 static final class Lexicon {
  final HashSet<String> known=new HashSet<>();
  final ArrayList<ArrayList<String>> lengths=new ArrayList<>();
  Lexicon(String words){
   for(int i=0;i<=MAX;i++)lengths.add(new ArrayList<>());
   for(String word:words.split("\\s+")){
    int n=word.length();
    if(n<2||n>MAX||!known.add(word))continue;
    lengths.get(n).add(word);
   }
  }
 }
 String closest(Lexicon dict,String word){
  if(!word.contentEquals(typed)||word.length()<3||dict.known.contains(word))return "";
  float best=word.length()>5?1.58f:1.24f;
  String result="";
  for(int n=word.length()-1;n<=Math.min(word.length()+1,MAX);n++){
   int rank=0;
   for(String candidate:dict.lengths.get(n)){
    rank++;
    if(candidate.charAt(0)!=word.charAt(0)&&candidate.charAt(n-1)!=word.charAt(word.length()-1))continue;
    float cost=score(candidate)+(n==2?.25f:0)+Math.min(rank,2500)*.00008f;
    if(cost<best){best=cost;result=candidate;}
   }
  }
  return result;
 }
 static String[] compose(String token,String nativeList,String spatial,String[] context,
                         String[] secondary,Set<String> personal){
  String lower=token.toLowerCase(Locale.ROOT);
  LinkedHashSet<String> out=new LinkedHashSet<>();
  if(!token.isEmpty())out.add(token);
  if(!lower.isEmpty()){
   for(String w:personal)if(w.toLowerCase(Locale.ROOT).startsWith(lower)&&!w.equalsIgnoreCase(token))out.add(w);
  }
  for(String w:context)if(w.startsWith(lower)&&!w.equals(lower))out.add(w);
  if(!spatial.isEmpty())out.add(spatial);
  String[] nativeWords=nativeList.split("[|]");
  if(nativeWords.length>0&&!nativeWords[0].isEmpty()&&!nativeWords[0].equals(lower))out.add(nativeWords[0]);
  if(!lower.isEmpty()){
   for(String w:secondary)if(w.startsWith(lower)&&!w.equals(lower)){out.add(w);break;}
  }
  for(String word:nativeWords)if(!word.isEmpty()&&!word.equals(lower))out.add(word);
  String[] result=new String[Math.min(out.size(),3)];
  int i=0;
  for(String value:out){
   if(i>=result.length)break;
   result[i++]=value;
  }
  return result;
 }
 static String[] context(String text,String token,boolean mixed){
  String left=text.substring(0,text.length()-token.length()).toLowerCase(Locale.ROOT).trim();
  int last=left.lastIndexOf(' ');
  String prev=left.substring(last+1);
  String words="";
  if(left.equals("how are")||left.endsWith(" how are"))words="you we things";
  else if(left.endsWith("thank you"))words="so very for";
  else if(left.endsWith("i am"))words="fine going here";
  else if(left.endsWith("see you"))words="soon tomorrow later";
  else if(left.endsWith("on my"))words="way phone own";
  else if(left.endsWith("what are"))words="you we they";
  else if(left.endsWith("how is"))words="your it everything";
  else if(left.endsWith("where are"))words="you we they";
  else if(mixed&&left.endsWith("kya kar"))words="rahe rahi raha";
  else switch(prev){
   case "hi":case "hello":case "hey":words="how ho there";break;
   case "how":words="are about much";break;
   case "good":words="morning night evening";break;
   case "please":words="send check let";break;
   case "let":words="me us it";break;
   case "happy":words="birthday new anniversary";break;
   case "thank":words="you everyone";break;
   case "see":words="you the this";break;
   case "call":words="me you back";break;
   case "can":words="you we i";break;
   case "kaise":case "kaisi":if(mixed)words="ho hain hai";break;
   case "aap":if(mixed)words="kaise kahan kya";break;
   case "kya":if(mixed)words="kar hua hai";break;
   case "main":if(mixed)words="hoon abhi ghar";break;
   case "kar":if(mixed)words="rahe raha rahi";break;
   case "theek":if(mixed)words="hai hoon hain";break;
   case "mujhe":if(mixed)words="bhi nahi batao";break;
   case "kal":if(mixed)words="milte subah shaam";break;
   case "raha":case "rahi":if(mixed)words="hoon hai thi";break;
   case "rahe":if(mixed)words="ho hain the";break;
  }
  return words.isEmpty()?new String[0]:words.split(" ");
 }
}
