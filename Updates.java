package com.onewave.onekey.translate;
import android.app.*;
import android.app.job.*;
import android.content.*;
import android.content.pm.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.graphics.drawable.GradientDrawable;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

public final class Updates extends Activity {
 static final String PKG="com.onewave.onekey", REPO="https://github.com/xskysharma/1-key";
 static final Uri URI=Uri.parse("content://com.onewave.onekey.translate.verified/update.apk");
 static final ExecutorService IO=Executors.newSingleThreadExecutor();
 static final int JOB=106;
 static final class Release {
  String name,hash,url;
  int size;
  Release(JSONObject json)throws Exception{
   String tag=json.getString("tag_name");
   if(!tag.matches("v[0-9]{1,6}([.][0-9]{1,6}){2}")||json.getBoolean("draft")||json.getBoolean("prerelease"))throw new IOException();
   name=tag.substring(1);
   String file="1-key-"+name+".apk";
   JSONArray items=json.getJSONArray("assets");
   for(int i=0;i<items.length();i++){
    JSONObject a=items.getJSONObject(i);
    if(!a.getString("name").equals(file))continue;
    url=REPO+"/releases/download/"+tag+"/"+file;
    if(!url.equals(a.getString("browser_download_url")))throw new IOException();
    size=a.getInt("size");hash=a.getString("digest");
    if(size<=0||size>67108864||!hash.matches("sha256:[a-f0-9]{64}"))throw new IOException();
    return;
   }
   throw new IOException();
  }
 }
 static int compare(String a,String b){
  String[] x=a.split("[.]"),y=b.split("[.]");
  for(int i=0;i<3;i++){int d=Integer.compare(Integer.parseInt(x[i]),Integer.parseInt(y[i]));if(d!=0)return d;}
  return 0;
 }
 static HttpURLConnection open(String address,long offset)throws IOException{
  URL u=new URL(address);
  for(int i=0;i<5;i++){
   String host=u.getHost();
   if(!u.getProtocol().equals("https")||!(host.equals("api.github.com")||host.equals("github.com")||host.equals("release-assets.githubusercontent.com")||host.equals("objects.githubusercontent.com")))throw new IOException();
   HttpURLConnection c=(HttpURLConnection)u.openConnection();
   c.setInstanceFollowRedirects(false);c.setUseCaches(false);c.setConnectTimeout(12000);c.setReadTimeout(20000);
   c.setRequestProperty("User-Agent","OneKey-Update");c.setRequestProperty("Accept-Encoding","identity");
   if(offset>0)c.setRequestProperty("Range","bytes="+offset+"-");
   int code=c.getResponseCode();
   if(code==200||code==206&&offset>0)return c;
   String next=c.getHeaderField("Location");c.disconnect();
   if(code<300||code>=400||next==null)throw new IOException();
   u=new URL(u,next);
  }
  throw new IOException();
 }
 static Release latest()throws Exception{
  HttpURLConnection c=open("https://api.github.com/repos/xskysharma/1-key/releases/latest",0);
  try(InputStream in=c.getInputStream()){
   ByteArrayOutputStream body=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;
   while((n=in.read(buf))!=-1){if(body.size()+n>524288)throw new IOException();body.write(buf,0,n);}
   return new Release(new JSONObject(body.toString("UTF-8")));
  }finally{c.disconnect();}
 }
 static PackageInfo installed(Context c)throws Exception{
  PackageManager pm=c.getPackageManager();
  if(pm.checkSignatures(PKG,c.getPackageName())!=PackageManager.SIGNATURE_MATCH)throw new IOException();
  return pm.getPackageInfo(PKG,PackageManager.GET_SIGNATURES);
 }
 static File ready(Context c){return new File(c.getCacheDir(),"verified.apk");}
 static boolean valid(Context c,File f,Release r)throws Exception{
  if(f.length()!=r.size)return false;
  MessageDigest sha=MessageDigest.getInstance("SHA-256");
  try(InputStream in=new FileInputStream(f)){byte[] buf=new byte[32768];int n;while((n=in.read(buf))!=-1)sha.update(buf,0,n);}
  StringBuilder digest=new StringBuilder("sha256:");
  for(byte b:sha.digest())digest.append(String.format(Locale.ROOT,"%02x",b&255));
  if(!r.hash.contentEquals(digest))return false;
  PackageInfo old=installed(c),info=c.getPackageManager().getPackageArchiveInfo(f.getPath(),PackageManager.GET_SIGNATURES);
  return info!=null&&PKG.equals(info.packageName)&&r.name.equals(info.versionName)&&info.versionCode>old.versionCode&&
   old.signatures!=null&&old.signatures.length==1&&Arrays.equals(old.signatures,info.signatures);
 }
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("releases",0);}
 static void remember(Context c,Release r){prefs(c).edit().putLong("time",System.currentTimeMillis()).putString("latest",r.name).apply();}
 TextView state,detail,next;
 ProgressBar progress;
 volatile boolean paused;
 Release release;
 int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
 LinearLayout column;
 TextView label(String s,int size,int color){
  TextView t=new TextView(this);t.setGravity(Gravity.CENTER);t.setText(s);t.setTextColor(color);t.setTextSize(size);t.setPadding(dp(12),dp(10),dp(12),dp(10));column.addView(t,-1,-2);return t;
 }
 void button(String text,Runnable action){
  next.setText(text);next.setEnabled(action!=null);next.setOnClickListener(action==null?null:v->action.run());
 }
 void post(Runnable r){runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())r.run();});}
 public void onCreate(Bundle b){
  super.onCreate(b);ScrollView sc=new ScrollView(this);sc.setBackgroundColor(0xff101718);
  column=new LinearLayout(this);column.setOrientation(1);column.setGravity(Gravity.CENTER_HORIZONTAL);column.setPadding(dp(22),dp(54),dp(22),dp(48));sc.addView(column);setContentView(sc);
  ImageView logo=new ImageView(this);logo.setImageResource(getResources().getIdentifier("premium","mipmap",getPackageName()));column.addView(logo,dp(108),dp(108));
  label("App updates",26,-1).setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
  String current;
  try{current=installed(this).versionName;}catch(Exception ex){label("Install the matching 1-key keyboard first.",16,-1);return;}
  state=label("Installed  ·  "+current,18,0xff73ebcb);
  detail=label("",15,0xffc4d1cf);
  long when=prefs(this).getLong("time",0);
  detail.setText(when==0?"Check GitHub for a stable release.":"Last checked "+java.text.DateFormat.getDateTimeInstance(2,3).format(new Date(when))+"\nLatest known version  "+prefs(this).getString("latest",""));
  progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setVisibility(View.GONE);column.addView(progress,-1,dp(18));
  next=label("",17,0xff05261e);next.setMinimumHeight(dp(52));GradientDrawable pill=new GradientDrawable();pill.setCornerRadius(dp(28));pill.setColor(0xff69e9c8);next.setBackground(pill);
  button("Check now",this::check);
  label("What’s new  ↗",16,0xff98bfff).setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(REPO+"/releases/latest")));}catch(ActivityNotFoundException ignored){}});
  Switch auto=new Switch(this);auto.setText("Check automatically");auto.setTextColor(-1);auto.setTextSize(17);auto.setMinimumHeight(dp(60));column.addView(auto,-1,-2);
  JobScheduler jobs=getSystemService(JobScheduler.class);auto.setChecked(jobs.getPendingJob(JOB)!=null);
  auto.setOnCheckedChangeListener((v,on)->{
   if(!on){jobs.cancel(JOB);getSystemService(NotificationManager.class).cancel(JOB);return;}
   JobInfo job=new JobInfo.Builder(JOB,new ComponentName(this,Poll.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(43200000L).setPersisted(true).build();
   if(jobs.schedule(job)!=JobScheduler.RESULT_SUCCESS){auto.setChecked(false);detail.setText("Could not schedule checks.");return;}
   if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},1);
   if(release==null&&next.isEnabled())check();
  });
  label("The companion checks GitHub about twice a day when enabled. Android may delay checks. Allow notifications for alerts. No typing data is sent. You choose when to download and install.",14,0xffc4d1cf);
  label("Back",16,-1).setOnClickListener(v->finish());
 }
 void check(){
  button("Checking…",null);IO.execute(()->{
   try{
    Release r=latest();String installed=installed(this).versionName;remember(this,r);
    post(()->{
     if(compare(r.name,installed)<=0){state.setText("You’re up to date");detail.setText("Installed  ·  "+installed);button("Check again",this::check);return;}
     release=r;state.setText(r.name+" is available");detail.setText("Installed "+installed+"  ·  "+(r.size/1024)+" KB");button("Download",this::fetch);
    });
   }catch(Exception e){post(()->{detail.setText("Could not check GitHub. Check your connection and try again.");button("Retry",this::check);});}
  });
 }
 void fetch(){
  paused=false;progress.setVisibility(View.VISIBLE);button("Pause",()->paused=true);
  IO.execute(()->{
   Release r=release;File part=new File(getCacheDir(),r.hash.substring(7)+".apk");
   try{
    if(!valid(this,ready(this),r)){
     if(part.length()>=r.size)part.delete();
     HttpURLConnection c=open(r.url,part.length());
     try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(part,c.getResponseCode()==206)){
      byte[] buf=new byte[32768];int n,last=-1;long total=part.length();
      while((n=in.read(buf))!=-1){
       if(paused){post(()->{detail.setText("Paused");button("Resume",this::fetch);});return;}
       total+=n;if(total>r.size){part.delete();throw new IOException();}
       out.write(buf,0,n);int pct=(int)(100*total/r.size);
       if(pct!=last){last=pct;post(()->{progress.setProgress(pct);detail.setText("Downloading  ·  "+pct+"%");});}
      }
     }finally{c.disconnect();}
     if(!valid(this,part,r)){part.delete();throw new IOException();}
     if(!part.renameTo(ready(this)))throw new IOException();
    }
    post(()->{progress.setProgress(100);detail.setText("Verified  ·  Ready to install");button("Install",this::install);});
   }catch(Exception e){post(()->{detail.setText("Download or verification failed. Nothing installed.");button("Retry",this::fetch);});}
  });
 }
 void install(){
  try{
   if(!getPackageManager().canRequestPackageInstalls()){
    detail.setText("Allow installs from this companion, then tap Install again.");
    startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));return;
   }
   startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(URI,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
  }catch(RuntimeException e){detail.setText("Android could not open the installer.");}
 }
 protected void onDestroy(){paused=true;super.onDestroy();}
 public static final class Poll extends JobService {
  volatile boolean stopped;
  public boolean onStartJob(JobParameters p){
   stopped=false;IO.execute(()->{
    try{
     Release r=latest();String current=installed(this).versionName;
     if(!stopped){remember(this,r);
      if(compare(r.name,current)>0){
       NotificationManager m=getSystemService(NotificationManager.class);
       m.createNotificationChannel(new NotificationChannel("updates","App updates",NotificationManager.IMPORTANCE_DEFAULT));
       PendingIntent pi=PendingIntent.getActivity(this,0,new Intent(this,Updates.class),PendingIntent.FLAG_IMMUTABLE);
       if(m.areNotificationsEnabled())m.notify(JOB,new Notification.Builder(this,"updates").setSmallIcon(android.R.drawable.stat_sys_download_done).setContentTitle("1-key "+r.name+" available").setContentText("Review the update").setContentIntent(pi).setAutoCancel(true).build());
      }
     }
    }catch(Exception ignored){}finally{if(!stopped)jobFinished(p,false);}
   });return true;
  }
  public boolean onStopJob(JobParameters p){stopped=true;return false;}
 }
 public static final class Apk extends ContentProvider{
  public boolean onCreate(){return true;}
  public String getType(Uri uri){return "application/vnd.android.package-archive";}
  public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
   if(!URI.equals(uri)||!"r".equals(mode))throw new FileNotFoundException();
   return ParcelFileDescriptor.open(ready(getContext()),ParcelFileDescriptor.MODE_READ_ONLY);
  }
  public Cursor query(Uri u,String[] a,String b,String[] c,String d){return null;}
  public Uri insert(Uri u,ContentValues values){throw new UnsupportedOperationException();}
  public int update(Uri u,ContentValues values,String s,String[] a){throw new UnsupportedOperationException();}
  public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
 }
}
