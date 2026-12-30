package com.onewave.onekey.updater;

import java.io.*;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;

final class UpdateRules {
 static final String REPO="https://github.com/xskysharma/1-key";
 static final String LATEST="https://api.github.com/repos/xskysharma/1-key/releases/latest";
 static final String KEYBOARD="com.onewave.onekey";
 static final int LIMIT=64*1024*1024;
 static boolean version(String s){
  return s!=null&&s.matches("(0|[1-9][0-9]{0,5})([.](0|[1-9][0-9]{0,5})){2}");
 }
 static int compare(String a,String b){
  if(!version(a)||!version(b))throw new IllegalArgumentException("Invalid version");
  String[] x=a.split("[.]"),y=b.split("[.]");
  for(int i=0;i<3;i++){
   int d=Integer.compare(Integer.parseInt(x[i]),Integer.parseInt(y[i]));if(d!=0)return d;
  }
  return 0;
 }
 static boolean allowed(URL u){
  String host=u.getHost();
  return u.getProtocol().equals("https")&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)&&
   (host.equals("api.github.com")||host.equals("github.com")||
    host.equals("release-assets.githubusercontent.com")||host.equals("objects.githubusercontent.com"));
 }
 static boolean asset(String name,String url,long size,String digest){
  return version(name)&&size>0&&size<=LIMIT&&digest!=null&&digest.matches("sha256:[a-f0-9]{64}")&&
    (REPO+"/releases/download/v"+name+"/1-key-"+name+".apk").equals(url);
 }
 static boolean matches(File f,long size,String digest)throws Exception{
  if(!f.isFile()||f.length()!=size||size<=0||size>LIMIT)return false;
  MessageDigest sha=MessageDigest.getInstance("SHA-256");
  try(InputStream in=new FileInputStream(f)){
   byte[] buf=new byte[32768];int n;while((n=in.read(buf))!=-1)sha.update(buf,0,n);
  }
  StringBuilder actual=new StringBuilder("sha256:");
  for(byte b:sha.digest())actual.append(String.format(Locale.ROOT,"%02x",b&255));
  return actual.toString().equals(digest);
 }
 static boolean upgrade(String pkg,String release,String candidate,long currentCode,long newCode,
                         String current,boolean sameSigner){
  return KEYBOARD.equals(pkg)&&version(candidate)&&candidate.equals(release)&&version(current)&&
         compare(candidate,current)>0&&newCode>currentCode&&sameSigner;
 }
}
