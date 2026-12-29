package com.onewave.onekey.translate;
import android.app.*;
import android.os.*;
import android.content.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import org.json.*;
public class Translate extends Activity {
 EditText source,key,region;Spinner provider,target;TextView result;Button send,use;
 String[] names={"Proton","DeepL","Google Cloud","Microsoft Azure"};
 String[] codes={"hi","en","ru","fr","de","es","it","ja","ko","ar","pt","zh"};
 LinearLayout body;
 int dp(int v){return Math.round(getResources().getDisplayMetrics().density*v);}
 void add(View v){body.addView(v,-1,-2);v.setMinimumHeight(dp(50));}
 EditText field(String hint){EditText e=new EditText(this);e.setHint(hint);e.setSaveEnabled(false);e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);add(e);return e;}
 Spinner menu(String... choices){Spinner s=new Spinner(this);s.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,choices));add(s);return s;}
 public void onCreate(Bundle b){
  super.onCreate(b);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  ScrollView scroll=new ScrollView(this);body=new LinearLayout(this);body.setOrientation(1);body.setGravity(Gravity.CENTER_HORIZONTAL);body.setPadding(dp(22),dp(48),dp(22),dp(60));scroll.setBackgroundColor(0xffeaf0f4);scroll.addView(body);setContentView(scroll);
  ImageView logo=new ImageView(this);logo.setImageResource(getResources().getIdentifier("premium","mipmap",getPackageName()));body.addView(logo,dp(90),dp(90));
  TextView title=new TextView(this);title.setText("Online translation");title.setTextSize(25);add(title);
  Button updates=new Button(this);updates.setText("1-key updates");add(updates);updates.setOnClickListener(v->startActivity(new Intent(this,Updates.class)));
  TextView notice=new TextView(this);notice.setText("Review the text first. Send shares it with the selected provider. Your API plan may charge for use. Keys stay in memory for this screen.");add(notice);
  source=field("Text to translate");source.setFilters(new InputFilter[]{new InputFilter.LengthFilter(1500)});
  CharSequence text=getIntent().getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT);if(text!=null)source.setText(text.toString());
  provider=menu(names);target=menu("To Hindi","To English","To Russian","To French","To German","To Spanish","To Italian","To Japanese","To Korean","To Arabic","To Portuguese","To Chinese");
  key=field("Provider API key");key.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
  region=field("Azure region, if required");region.setVisibility(View.GONE);
  provider.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
   public void onNothingSelected(AdapterView<?> p){}
   public void onItemSelected(AdapterView<?> p,View v,int n,long id){key.setText("");region.setVisibility(n==3?View.VISIBLE:View.GONE);}
  });
  send=new Button(this);send.setBackgroundColor(0xff23e0b4);send.setText("Send to provider");add(send);send.setOnClickListener(v->submit());
  result=new TextView(this);result.setTextSize(19);result.setTextIsSelectable(true);add(result);
  boolean read=getIntent().getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY,true);
  use=new Button(this);use.setText(read?"Copy and return":"Replace selection");use.setEnabled(false);add(use);
  use.setOnClickListener(v->{if(read)getSystemService(android.content.ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Translation",result.getText()));else setResult(RESULT_OK,new Intent().putExtra(Intent.EXTRA_PROCESS_TEXT,result.getText()));finish();});
 }
 void submit(){
  int n=provider.getSelectedItemPosition();String code=codes[target.getSelectedItemPosition()],api=key.getText().toString().trim(),r=region.getText().toString().trim(),s=source.getText().toString();
  use.setEnabled(false);
  if(api.isEmpty()||s.trim().isEmpty()){result.setText("Enter text and an API key.");return;}
  send.setEnabled(false);result.setText("Translating with "+names[n]+"…");
  new Thread(()->{
   try{String answer=request(n,code,api,r,s);runOnUiThread(()->{result.setText(answer);use.setEnabled(true);});}
   catch(Exception e){runOnUiThread(()->result.setText("Translation failed. Check the language, connection, credentials and quota."));}
   finally{runOnUiThread(()->send.setEnabled(true));}
  }).start();
 }
 static String request(int n,String lang,String key,String region,String text)throws Exception{
  String[] urls={"https://translate-api.proton.me/v2/translate","https://api"+(key.endsWith(":fx")?"-free":"")+".deepl.com/v2/translate","https://translation.googleapis.com/language/translate/v2","https://api.cognitive.microsofttranslator.com/translate?api-version=3.0&to="+lang};
  HttpURLConnection c=(HttpURLConnection)new URL(urls[n]).openConnection();
  try{
   c.setInstanceFollowRedirects(false);c.setRequestMethod("POST");c.setConnectTimeout(10000);c.setReadTimeout(15000);c.setDoOutput(true);c.setUseCaches(false);c.setRequestProperty("Content-Type","application/json; charset=UTF-8");
   Object data;
   if(n<2){
    c.setRequestProperty("Authorization","DeepL-Auth-Key "+key);
    data=new JSONObject().put("text",new JSONArray().put(text)).put("target_lang",lang.toUpperCase(java.util.Locale.ROOT));
   }else if(n==2){
    c.setRequestProperty("X-Goog-Api-Key",key);data=new JSONObject().put("q",text).put("target",lang).put("format","text");
   }else{
    c.setRequestProperty("Ocp-Apim-Subscription-Key",key);if(!region.isEmpty())c.setRequestProperty("Ocp-Apim-Subscription-Region",region);
    data=new JSONArray().put(new JSONObject().put("Text",text));
   }
   try(OutputStream os=c.getOutputStream()){os.write(data.toString().getBytes(StandardCharsets.UTF_8));}
   if(c.getResponseCode()!=200)throw new IOException();
   StringBuilder b=new StringBuilder();
   try(Reader reader=new InputStreamReader(c.getInputStream(),StandardCharsets.UTF_8)){
    char[] buf=new char[1024];int len;
    while((len=reader.read(buf))!=-1){b.append(buf,0,len);if(b.length()>65536)throw new IOException();}
   }
   JSONObject root=n==3?new JSONArray(b.toString()).getJSONObject(0):new JSONObject(b.toString());
   if(n==2)root=root.getJSONObject("data");
   return root.getJSONArray("translations").getJSONObject(0).getString(n==2?"translatedText":"text");
  }finally{c.disconnect();}
 }
}
