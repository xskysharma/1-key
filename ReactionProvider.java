package com.onewave.onekey;

import android.content.*;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.graphics.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.view.inputmethod.*;
import java.io.*;
import java.util.*;

/** Only generated reactions can be read, via a per-item URI grant. */
public final class ReactionProvider extends ContentProvider {
 private static File folder(Context c){return new File(c.getCacheDir(),"reactions");}
 private File resolve(Uri uri){
  if(uri==null||uri.getPathSegments().size()!=1)return null;
  String name=uri.getLastPathSegment();
  if(name==null||!name.matches("[a-f0-9-]{36}[.](gif|png)"))return null;
  File f=new File(folder(getContext()),name);
  return f.isFile()?f:null;
 }
 public boolean onCreate(){return true;}
 public String getType(Uri uri){
  File file=resolve(uri);return file==null?null:file.getName().endsWith(".gif")?"image/gif":"image/png";
 }
 public Cursor query(Uri uri,String[] columns,String filter,String[] args,String order){
  File file=resolve(uri);if(file==null)return null;
  if(columns==null)columns=new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE};
  MatrixCursor c=new MatrixCursor(columns,1);Object[] row=new Object[columns.length];
  for(int i=0;i<row.length;i++){
   if(OpenableColumns.DISPLAY_NAME.equals(columns[i]))row[i]=file.getName();
   if(OpenableColumns.SIZE.equals(columns[i]))row[i]=file.length();
  }
  c.addRow(row);return c;
 }
 public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
  File file=resolve(uri);if(!"r".equals(mode)||file==null)throw new FileNotFoundException();
  return ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY);
 }
 public int delete(Uri uri,String where,String[] args){throw new UnsupportedOperationException();}
 public int update(Uri uri,ContentValues values,String where,String[] args){throw new UnsupportedOperationException();}
 public Uri insert(Uri uri,ContentValues values){throw new UnsupportedOperationException();}
 public static boolean supports(EditorInfo info,boolean gif){
  if(info==null||info.contentMimeTypes==null)return false;
  for(String type:info.contentMimeTypes)if(type!=null&&ClipDescription.compareMimeTypes(gif?"image/gif":"image/png",type))return true;
  return false;
 }
 static void stamp(Style style,Canvas canvas,String emoji,float cx,float cy,float side){
  Bitmap b=EmojiArt.glyph(style,emoji);
  Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
  if(b!=null){
   float scale=side/Math.max(b.getWidth(),b.getHeight());
   float w=b.getWidth()*scale*.5f,h=b.getHeight()*scale*.5f;
   canvas.drawBitmap(b,null,new RectF(cx-w,cy-h,cx+w,cy+h),paint);
  }else{
   paint.setTextSize(side*.83f);paint.setTextAlign(Paint.Align.CENTER);
   canvas.drawText(emoji,cx,cy-(paint.ascent()+paint.descent())*.5f,paint);
  }
 }
 public static Bitmap render(Style style,String first,String other,int size,double phase){
  Bitmap b=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);
  if(!other.isEmpty()){
   stamp(style,c,first,.44f*size,.48f*size,.84f*size);
   Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(Color.WHITE);c.drawCircle(.76f*size,.73f*size,.225f*size,p);
   stamp(style,c,other,.76f*size,.73f*size,.42f*size);
  }else{
   float lift=(float)(.5-.5*Math.cos(phase));
   float y=(.60f-.20f*lift)*size;
   c.rotate((float)Math.sin(phase)*11,size*.5f,y);
   stamp(style,c,first,.5f*size,y,size*(.66f+.095f*lift));
  }
  return b;
 }
 public static InputContentInfo create(Style style,String first,String other,boolean gif)throws IOException{
  Context c=style.c;File dir=folder(c);
  if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException();
  File[] files=dir.listFiles();
  if(files!=null){
   Arrays.sort(files,Comparator.comparingLong(File::lastModified));
   for(int i=0;i<files.length;i++)if(i<files.length-31||System.currentTimeMillis()-files[i].lastModified()>86400000L)files[i].delete();
  }
  File file=new File(dir,UUID.randomUUID().toString()+(gif?".gif":".png"));
  try(OutputStream out=new BufferedOutputStream(new FileOutputStream(file))){
   if(gif){
    int size=144;int[] pixels=new int[size*size];
    GifWriter writer=new GifWriter(out,size);
    for(int i=0;i<12;i++){
     Bitmap b=render(style,first,"",size,Math.PI*i/6);
     b.getPixels(pixels,0,size,0,0,size,size);writer.frame(pixels,7);b.recycle();
    }
    writer.finish();
   }else if(!render(style,first,other,320,0).compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException();
  }catch(IOException failure){file.delete();throw failure;}
  Uri uri=new Uri.Builder().scheme("content").authority(c.getPackageName()+".reactions").appendPath(file.getName()).build();
  return new InputContentInfo(uri,new ClipDescription("1-key reaction",new String[]{gif?"image/gif":"image/png"}),null);
 }
}
