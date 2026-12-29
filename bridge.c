#include <jni.h>
#include <stdint.h>
#include <stddef.h>
extern size_t predict(const uint16_t*,size_t,int,uint16_t*,size_t);
JNIEXPORT jstring JNICALL Java_com_onewave_onekey_service_OneKeyImeService_predict(JNIEnv *env,jobject self,jstring input,jint mode){
    jsize count=(*env)->GetStringLength(env,input);
    const jchar *p=(*env)->GetStringChars(env,input,NULL);
    if(!p) return NULL;
    jchar result[4096];
    size_t n=predict(p,count,mode,result,4096);
    (*env)->ReleaseStringChars(env,input,p);
    return (*env)->NewString(env,result,(jsize)n);
}
