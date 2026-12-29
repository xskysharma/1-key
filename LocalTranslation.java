package com.onewave.onekey;
import android.view.translation.*;
import android.icu.util.ULocale;
import android.content.Context;
import android.os.CancellationSignal;
import java.util.*;
import java.util.function.Consumer;
public final class LocalTranslation {
 public static void run(Context c,String src,String dst,String text,CancellationSignal cancel,Consumer<String> done){
  try{
   TranslationManager manager=c.getSystemService(TranslationManager.class);
   if(manager==null){done.accept("");return;}
   TranslationContext context=new TranslationContext.Builder(new TranslationSpec(new ULocale(src),1),new TranslationSpec(new ULocale(dst),1)).build();
   manager.createOnDeviceTranslator(context,c.getMainExecutor(),translator->{
    if(translator==null){done.accept("");return;}
    if(cancel.isCanceled()){translator.destroy();return;}
    cancel.setOnCancelListener(()->c.getMainExecutor().execute(()->{if(!translator.isDestroyed())translator.destroy();}));
    try{
     TranslationRequest req=new TranslationRequest.Builder().setTranslationRequestValues(Collections.singletonList(TranslationRequestValue.forText(text))).build();
     translator.translate(req,null,c.getMainExecutor(),res->{
      if(cancel.isCanceled())return;
      String answer="";
      try{
       TranslationResponseValue value=res.getTranslationResponseValues().get(0);
       if(value!=null&&value.getText()!=null)answer=value.getText().toString();
      }finally{translator.destroy();}
      done.accept(answer);
     });
    }catch(RuntimeException e){translator.destroy();done.accept("");}
   });
  }catch(RuntimeException e){done.accept("");}
 }
}
