package com.onewave.onekey.updater;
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
import static com.onewave.onekey.updater.UpdateRules.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

public final class Updates extends Activity {
 static String keyboard(Context c){
  return c.getPackageName().endsWith(".preview.updater")?KEYBOARD+".preview":KEYBOARD;
 }
 static File ready(Context c,Release r){return new File(c.getCacheDir(),r.hash.substring(7)+".verified.apk");}
 static Uri uri(Context c,Release r){return new Uri.Builder().scheme("content").authority(c.getPackageName()+".verified").appendPath(ready(c,r).getName()).build();}
 static final ExecutorService IO=Executors.newSingleThreadExecutor();
 static final int JOB=106;
 static final class Release {
  String name,hash,url;
  int size;
  Release(JSONObject json)throws Exception{
   String tag=json.getString("tag_name");
   if(!tag.matches("v[0-9]{1,6}([.][0-9]{1,6}){2}")||json.getBoolean("draft")||json.getBoolean("prerelease"))throw new IOException();
   name=tag.substring(1);if(!version(name))throw new IOException();
   String file="1-key-"+name+".apk";
   JSONArray items=json.getJSONArray("assets");
   for(int i=0;i<items.length();i++){
    JSONObject a=items.getJSONObject(i);
    if(!a.getString("name").equals(file))continue;
    url=REPO+"/releases/download/"+tag+"/"+file;
    if(!url.equals(a.getString("browser_download_url")))throw new IOException();
    long length=a.getLong("size");hash=a.getString("digest");
    if(!asset(name,url,length,hash))throw new IOException();
    size=(int)length;
    return;
   }
   throw new IOException();
  }
 }
 static HttpURLConnection open(String address,long offset)throws IOException{
  URL u=new URL(address);
  for(int i=0;i<5;i++){
   if(!allowed(u))throw new IOException();
   HttpURLConnection c=(HttpURLConnection)u.openConnection();
   c.setInstanceFollowRedirects(false);c.setUseCaches(false);c.setConnectTimeout(12000);c.setReadTimeout(20000);
   c.setRequestProperty("User-Agent","OneKey-Update");c.setRequestProperty("Accept-Encoding","identity");
   if(offset>0)c.setRequestProperty("Range","bytes="+offset+"-");
   int code=c.getResponseCode();
   if(code==200)return c;
   if(code==206&&offset>0){
    String range=c.getHeaderField("Content-Range");
    if(range!=null&&range.startsWith("bytes "+offset+"-"))return c;
    c.disconnect();throw new IOException();
   }
   String next=c.getHeaderField("Location");c.disconnect();
   if(code<300||code>=400||next==null)throw new IOException();
   u=new URL(u,next);
  }
  throw new IOException();
 }
 static Release latest()throws Exception{
  HttpURLConnection c=open(LATEST,0);
  try(InputStream in=c.getInputStream()){
   ByteArrayOutputStream body=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;
   while((n=in.read(buf))!=-1){if(body.size()+n>524288)throw new IOException();body.write(buf,0,n);}
   return new Release(new JSONObject(body.toString("UTF-8")));
  }finally{c.disconnect();}
 }
 static int flags(){return Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;}
 static android.content.pm.Signature[] signers(PackageInfo info){
  if(Build.VERSION.SDK_INT>=28)return info.signingInfo==null?null:info.signingInfo.getApkContentsSigners();
  return info.signatures;
 }
 static long code(PackageInfo info){return Build.VERSION.SDK_INT>=28?info.getLongVersionCode():info.versionCode;}
 static PackageInfo installed(Context c)throws Exception{
  PackageManager pm=c.getPackageManager();
  if(pm.checkSignatures(keyboard(c),c.getPackageName())!=PackageManager.SIGNATURE_MATCH)throw new IOException();
  return pm.getPackageInfo(keyboard(c),flags());
 }
 static boolean valid(Context c,File f,Release r)throws Exception{
  if(!matches(f,r.size,r.hash))return false;
  PackageInfo old=installed(c),info=c.getPackageManager().getPackageArchiveInfo(f.getPath(),flags());
  if(info==null||!old.packageName.equals(info.packageName))return false;
  android.content.pm.Signature[] current=signers(old);
  boolean same=current!=null&&current.length==1&&Arrays.equals(current,signers(info));
  return upgrade(info.packageName,r.name,info.versionName,code(old),code(info),old.versionName,same);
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
  label("1-key updates",26,-1).setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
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
   prefs(this).edit().putBoolean("configured",true).apply();
   if(!on){jobs.cancel(JOB);getSystemService(NotificationManager.class).cancel(JOB);return;}
   JobInfo job=new JobInfo.Builder(JOB,new ComponentName(this,Poll.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(43200000L).setPersisted(true).build();
   try{if(jobs.schedule(job)!=JobScheduler.RESULT_SUCCESS)throw new IllegalStateException();}
   catch(RuntimeException e){auto.setChecked(false);detail.setText("Could not schedule checks.");return;}
   if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},1);
   if(release==null&&next.isEnabled())check();
  });
  label("When enabled, 1-key Updates checks GitHub about twice a day. Android may delay checks. Allow notifications for alerts. You decide when to download and install. No typing data is shared.",14,0xffc4d1cf);
  if(!keyboard(this).equals(KEYBOARD))label("Preview build · Production APKs cannot replace the preview.",14,0xffffd996);
  if(!prefs(this).getBoolean("configured",false)){
   new AlertDialog.Builder(this).setTitle("Enable OTA update checks?")
    .setMessage("Check for stable 1-key releases on GitHub about twice a day. You approve each download and installation.")
    .setPositiveButton("Enable",(d,i)->auto.setChecked(true))
    .setNegativeButton("Manual only",(d,i)->prefs(this).edit().putBoolean("configured",true).apply()).show();
  }
  label("Back",16,-1).setOnClickListener(v->finish());
 }
 void check(){
  button("Checking…",null);IO.execute(()->{
   try{
    Release r=latest();String installed=installed(this).versionName;remember(this,r);
    post(()->{
     if(compare(r.name,installed)<=0){state.setText("You’re up to date");detail.setText("Installed  ·  "+installed);button("Check again",this::check);return;}
     if(!keyboard(this).equals(KEYBOARD)){state.setText("Stable release "+r.name);detail.setText("Install the official edition from Releases to receive OTA upgrades.");button("Check again",this::check);return;}
     release=r;state.setText(r.name+" is available");detail.setText("Installed "+installed+"  ·  "+(r.size/1024)+" KB");button("Download",this::fetch);
    });
   }catch(Exception e){post(()->{detail.setText("Could not check GitHub. Check your connection and try again.");button("Retry",this::check);});}
  });
 }
 void fetch(){
  paused=false;progress.setVisibility(View.VISIBLE);button("Pause",()->paused=true);
  IO.execute(()->{
   Release r=release;File part=new File(getCacheDir(),r.hash.substring(7)+".part");
   File[] cache=getCacheDir().listFiles();
   if(cache!=null)for(File other:cache)
    if(other.getName().matches("[0-9a-f]{64}[.](part|verified[.]apk)")&&!other.equals(part)&&!other.equals(ready(this,r)))other.delete();
   try{
    if(!valid(this,ready(this,r),r)){
     if(!matches(part,r.size,r.hash)&&part.length()>=r.size)part.delete();
     if(part.length()<r.size){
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
     }
     if(!valid(this,part,r)){part.delete();throw new IOException();}
     if(!part.renameTo(ready(this,r)))throw new IOException();
    }
    post(()->{progress.setProgress(100);detail.setText("Verified  ·  Ready to install");button("Install",this::install);});
   }catch(Exception e){post(()->{detail.setText("Download or verification failed. Nothing installed.");button("Retry",this::fetch);});}
  });
 }
 void install(){
  final Release r=release;
  button("Verifying…",null);
  IO.execute(()->{
   try{
    if(!valid(this,ready(this,r),r))throw new IOException();
    post(()->openInstaller(r));
   }catch(Exception e){post(()->{detail.setText("Could not verify this update again.");button("Check again",this::check);});}
  });
 }
 void openInstaller(Release r){
  button("Install",this::install);
  try{
   if(!getPackageManager().canRequestPackageInstalls()){
    detail.setText("Allow 1-key Updates to install this APK, then tap Install again.");
    startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));return;
   }
   startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri(this,r),"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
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
      if(compare(r.name,current)>0&&!r.name.equals(prefs(this).getString("notified",""))){
       NotificationManager m=getSystemService(NotificationManager.class);
       m.createNotificationChannel(new NotificationChannel("updates","App updates",NotificationManager.IMPORTANCE_DEFAULT));
       PendingIntent pi=PendingIntent.getActivity(this,0,new Intent(this,Updates.class),PendingIntent.FLAG_IMMUTABLE);
       if(m.areNotificationsEnabled()){m.notify(JOB,new Notification.Builder(this,"updates").setSmallIcon(android.R.drawable.stat_sys_download_done).setContentTitle("1-key "+r.name+" available").setContentText("Review the update").setContentIntent(pi).setAutoCancel(true).build());prefs(this).edit().putString("notified",r.name).apply();}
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
   if(!"r".equals(mode)||uri.getPathSegments().size()!=1||!uri.getLastPathSegment().matches("[a-f0-9]{64}[.]verified[.]apk"))
    throw new FileNotFoundException();
   return ParcelFileDescriptor.open(new File(getContext().getCacheDir(),uri.getLastPathSegment()),ParcelFileDescriptor.MODE_READ_ONLY);
  }
  public Cursor query(Uri u,String[] a,String b,String[] c,String d){return null;}
  public Uri insert(Uri u,ContentValues values){throw new UnsupportedOperationException();}
  public int update(Uri u,ContentValues values,String s,String[] a){throw new UnsupportedOperationException();}
  public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
 }
}
