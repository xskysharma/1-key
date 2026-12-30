package com.onewave.onekey;

import java.io.*;

/** Small GIF89a encoder for the offline reaction picker. RGB332 + transparent
 * index 0. Reset before the first code-width change to bound working memory. */
public final class GifWriter {
 private final OutputStream out;
 private final int size;
 private int bits,pending;
 public GifWriter(OutputStream stream,int side)throws IOException{
  out=stream;size=side;
  out.write("GIF89a".getBytes("US-ASCII"));
  word(side);word(side);out.write(0xf7);out.write(0);out.write(0);
  for(int i=0;i<256;i++){
   out.write((i>>5)*255/7);out.write(((i>>2)&7)*255/7);out.write((i&3)*255/3);
  }
  out.write(new byte[]{33,(byte)255,11});out.write("NETSCAPE2.0".getBytes("US-ASCII"));
  out.write(new byte[]{3,1,0,0,0});
 }
 void word(int n)throws IOException{out.write(n&255);out.write(n>>8);}
 private final byte[] buffer=new byte[255];
 private int n;
 void flush()throws IOException{if(n>0){out.write(n);out.write(buffer,0,n);n=0;}}
 void put(int code)throws IOException{
  pending|=code<<bits;bits+=9;
  while(bits>=8){buffer[n++]=(byte)pending;if(n==255)flush();pending>>>=8;bits-=8;}
 }
 public void frame(int[] rgba,int delay)throws IOException{
  if(rgba.length!=size*size)throw new IllegalArgumentException();
  out.write(new byte[]{33,(byte)249,4,9});word(delay);out.write(0);out.write(0);
  out.write(44);word(0);word(0);word(size);word(size);out.write(0);out.write(8);
  for(int i=0;i<rgba.length;i++){
   if(i%245==0)put(256);
   int p=rgba[i];
   int idx=((p>>>16)&224)|((p>>>11)&28)|((p>>>6)&3);
   put((p>>>24)<100?0:idx==0?4:idx);
  }
  put(257);if(bits>0)buffer[n++]=(byte)pending;
  flush();bits=pending=0;out.write(0);
 }
 public void finish()throws IOException{out.write(59);out.flush();}
}
