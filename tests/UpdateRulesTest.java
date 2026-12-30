package com.onewave.onekey.updater;
import java.net.URL;
import java.nio.file.*;
public final class UpdateRulesTest {
 static void check(boolean value){if(!value)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  String ver="1.0.10",base=UpdateRules.REPO+"/releases/download/v1.0.10/1-key-1.0.10.apk";
  String hash="sha256:ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
  check(UpdateRules.compare("1.0.10","1.0.9")>0);
  check(UpdateRules.compare(ver,ver)==0);
  check(UpdateRules.compare("1.1.0",ver)>0);
  check(!UpdateRules.version("01.1.0")&&!UpdateRules.version("1.1.0-beta"));
  check(UpdateRules.allowed(new URL("https://release-assets.githubusercontent.com/file")));
  for(String u:new String[]{"http://github.com/a","https://github.com.evil.invalid/","https://name@github.com/a","https://github.com:3000/a"})check(!UpdateRules.allowed(new URL(u)));
  check(UpdateRules.asset(ver,base,3,hash));
  check(!UpdateRules.asset(ver,base+"?fake",3,hash));
  check(!UpdateRules.asset(ver,base,Long.MAX_VALUE,hash));
  check(!UpdateRules.asset(ver,base,3,""));
  Path file=Files.createTempFile("update-test",".bin");
  try{
   Files.write(file,new byte[]{97,98,99});check(UpdateRules.matches(file.toFile(),3,hash));
   Files.write(file,new byte[]{97,98,100});check(!UpdateRules.matches(file.toFile(),3,hash));
   check(!UpdateRules.matches(file.toFile(),5,hash));
  }finally{Files.deleteIfExists(file);}
  String key=UpdateRules.KEYBOARD;
  check(UpdateRules.upgrade(key,ver,ver,10,11,"1.0.9",true));
  check(!UpdateRules.upgrade(key,ver,ver,10,11,"1.0.9",false));
  check(!UpdateRules.upgrade(key,ver,ver,11,11,"1.0.9",true));
  check(!UpdateRules.upgrade(key,ver,ver,10,11,"1.2.0",true));
  check(!UpdateRules.upgrade(key,"1.2.0",ver,10,11,"1.0.9",true));
  check(!UpdateRules.upgrade(key+".other",ver,ver,10,11,"1.0.9",true));
  System.out.println("OTA metadata, integrity, version, source and identity checks passed");
 }
}
