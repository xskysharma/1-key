package com.onewave.onekey;
import android.graphics.*;
import android.widget.*;
import android.util.LruCache;
import java.nio.*;
import java.nio.channels.FileChannel;
import java.io.*;
import java.util.*;
public class EmojiArt {
 private static final LruCache<String,Bitmap> cache=new LruCache<>(120);
 private static final HashMap<String,int[]> index=new HashMap<>();
 private static ByteBuffer pack;
 static synchronized Bitmap glyph(Style u,String text){
  Bitmap hit=cache.get(text);if(hit!=null)return hit;
  try{
   if(pack==null){
    String[] rows=Languages.read(u.c,"emoji.idx").split("\n");
    String[][] all=EmojiPanel.load(u);
    for(int i=0;i<rows.length;i++){
     String[] p=rows[i].split(" ");
     index.put(all[i][2],new int[]{Integer.parseInt(p[0]),Integer.parseInt(p[1])});
    }
    try(android.content.res.AssetFileDescriptor a=u.c.getAssets().openFd("emoji.bin");
        FileInputStream f=new FileInputStream(a.getFileDescriptor())){
     pack=f.getChannel().map(FileChannel.MapMode.READ_ONLY,a.getStartOffset(),a.getLength());
    }
   }
   int[] range=index.get(text);if(range==null||range[0]<0)return null;
   byte[] bytes=new byte[range[1]];pack.position(range[0]);pack.get(bytes);
   hit=BitmapFactory.decodeByteArray(bytes,0,bytes.length);
   if(hit!=null)cache.put(text,hit);
   return hit;
  }catch(Exception ex){return null;}
 }
 public static TextView tile(Style u,String text,int size){
  TextView t=u.label("",size,u.ink);bind(t,u,text,size);return t;
 }
 static void bind(TextView t,Style u,String text,int size){
  Bitmap image=glyph(u,text);t.setText(image==null?text:"");t.setContentDescription(text);
  if(image==null){t.setCompoundDrawables(null,null,null,null);return;}
  android.graphics.drawable.BitmapDrawable d=new android.graphics.drawable.BitmapDrawable(u.c.getResources(),image);
  int w=u.dp(size+4);d.setBounds(0,0,w,w*image.getHeight()/image.getWidth());
  t.setCompoundDrawables(null,d,null,null);t.setGravity(android.view.Gravity.CENTER);t.setTextSize(0);
 }
}
