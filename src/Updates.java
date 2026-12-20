package app.pulsecore.mobile;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import okhttp3.*;
import org.json.*;
final class Updates {
 static final String repo="firuva/PulseCore",api="https://api.github.com/repos/"+repo+"/releases?per_page=15";
 static final ExecutorService queue=Executors.newSingleThreadExecutor();
 static final OkHttpClient net=new OkHttpClient.Builder().followSslRedirects(false).callTimeout(45,TimeUnit.SECONDS).build();
 final Home a;
 final SharedPreferences prefs;
 final String current;
 final TextView label;
 final Button check,install,later;
 boolean busy;
 String tag,hash;
 Updates(Home home,LinearLayout root){
  a=home;prefs=a.getSharedPreferences("updates",0);
  try{current=a.getPackageManager().getPackageInfo(a.getPackageName(),0).versionName;}catch(Exception e){throw new IllegalStateException(e);}
  label=a.text("",15,Home.mint);a.col.removeView(label);root.addView(label,1);
  install=button("Установить",Home.mint,v->download());
  later=button("Позже",Home.card,v->{prefs.edit().putString("skip",tag).putLong("until",System.currentTimeMillis()+86400000L).apply();hide();});
  check=button("Обновления  ·  "+current,Home.card,v->refresh(true));
  a.col.removeView(install);a.col.removeView(later);root.addView(install,2);root.addView(later,3);
  hide();show(prefs.getString("tag",""),prefs.getString("hash",""),false);
 }
 Button button(String t,int c,View.OnClickListener l){a.button(t,c,l);return (Button)a.col.getChildAt(a.col.getChildCount()-1);}
 void hide(){for(View v:new View[]{label,install,later})v.setVisibility(View.GONE);}
 void show(String t,String digest,boolean manual){
  hide();
  if(Version.score(t)<=Version.score(current)||!digest.matches("sha256:[0-9a-f]{64}")){if(manual)a.toast("Установлена последняя версия");return;}
  if(!manual&&prefs.getString("skip","").equals(t)&&System.currentTimeMillis()<prefs.getLong("until",0))return;
  tag=t;hash=digest;label.setText("Доступно обновление "+tag);
  for(View v:new View[]{label,install,later})v.setVisibility(View.VISIBLE);
 }
 void lock(boolean b){busy=b;install.setEnabled(!b);check.setEnabled(!b);later.setEnabled(!b);}
 static String url(String t){return "https://github.com/"+repo+"/releases/download/"+t+"/PulseCore.apk";}
 static Response get(String u)throws IOException{
  Response r=net.newCall(new Request.Builder().url(u).header("User-Agent","PulseCore-Android").build()).execute();
  if(!r.isSuccessful()){r.close();throw new IOException();}return r;
 }
 void refresh(boolean manual){
  if(busy)return;
  long now=System.currentTimeMillis(),delta=now-prefs.getLong("checked",0);
  if(!manual&&delta>=0&&delta<12*3600000L)return;
  lock(true);if(manual)check.setText("Проверяю…");
  queue.execute(()->{
   try(Response r=get(api)){
    JSONArray releases=new JSONArray(r.body().string());String best="",digest="";
    for(int i=0;i<releases.length();i++){
     JSONObject release=releases.getJSONObject(i);String t=release.optString("tag_name");
     if(release.optBoolean("draft")||release.optBoolean("prerelease")||Version.score(t)<=Version.score(best))continue;
     JSONArray assets=release.getJSONArray("assets");
     for(int j=0;j<assets.length();j++){
      JSONObject x=assets.getJSONObject(j);String d=x.optString("digest");
      if(url(t).equals(x.optString("browser_download_url"))&&d.matches("sha256:[0-9a-f]{64}")){best=t;digest=d;}
     }
    }
    final String t=best,d=digest;
    prefs.edit().putLong("checked",now).putString("tag",t).putString("hash",d).apply();
    a.runOnUiThread(()->show(t,d,manual));
   }catch(Exception e){if(manual)a.runOnUiThread(()->a.toast("Не удалось проверить GitHub"));}
   finally{a.runOnUiThread(()->{lock(false);check.setText("Обновления  ·  "+current);});}
  });
 }
 void download(){
  if(busy)return;
  if(!a.getPackageManager().canRequestPackageInstalls()){
   try{a.toast("Разреши установку для PulseCore и нажми «Установить» ещё раз");a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())));}catch(Exception e){a.toast("Разреши установку из PulseCore в настройках");}return;
  }
  lock(true);install.setText("Загрузка…");
  queue.execute(()->{
   File tmp=new File(a.getCacheDir(),"upgrade-part.apk");
   try{
    MessageDigest md=MessageDigest.getInstance("SHA-256");
    try(Response r=get(url(tag));InputStream in=r.body().byteStream();OutputStream out=new FileOutputStream(tmp)){
     byte[] b=new byte[16384];int total=0,n;
     while((n=in.read(b))!=-1){total+=n;if(total>50*1024*1024)throw new IOException();md.update(b,0,n);out.write(b,0,n);}
    }
    StringBuilder hex=new StringBuilder("sha256:");for(byte b:md.digest())hex.append(String.format(Locale.ROOT,"%02x",b&255));
    if(!hash.equals(hex.toString()))throw new IOException();
    PackageManager pm=a.getPackageManager();PackageInfo old=pm.getPackageInfo(a.getPackageName(),64),next=pm.getPackageArchiveInfo(tmp.getPath(),64);
    if(next==null||!old.packageName.equals(next.packageName)||next.versionCode<=old.versionCode||Version.score(next.versionName)!=Version.score(tag)||next.signatures==null||next.signatures.length==0||!Arrays.equals(old.signatures,next.signatures)||!tmp.renameTo(Apk.file(a)))throw new IOException();
    a.runOnUiThread(()->{if(a.isDestroyed()||a.isFinishing())return;try{a.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(Apk.URI,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));}catch(Exception e){a.toast("Не удалось открыть установщик");}});
   }catch(Exception e){tmp.delete();a.runOnUiThread(()->a.toast("Ошибка загрузки или проверки APK"));}
   finally{a.runOnUiThread(()->{lock(false);install.setText("Установить");});}
  });
 }
}
