package app.pulsecore.mobile;
import android.content.*;
import android.net.Uri;
import android.util.Base64;
import android.widget.EditText;
import android.app.AlertDialog;
import java.security.*;
import okhttp3.*;
import org.json.JSONObject;
final class Auth {
 static final String URI="app.pulsecore.mobile://oauth/callback";
 static String proof,state,id;
 static long expires;
 static String encode(byte[] b){return Base64.encodeToString(b,11);}
 static String random(){byte[] b=new byte[32];new SecureRandom().nextBytes(b);return encode(b);}
 static void setup(Home h){
  EditText f=new EditText(h);f.setInputType(2);f.setHint("Application ID");f.setText(h.prefs.getString("oauth_id",""));
  new AlertDialog.Builder(h).setTitle("Discord OAuth2").setMessage("Только публичный Application ID. Не вводи пароль или токен. Адрес возврата:\n"+URI).setView(f).setPositiveButton("Сохранить",(d,i)->{
   String s=f.getText().toString().trim();if(!s.matches("[0-9]{15,21}")){h.toast("Нужен числовой Application ID");return;}
   h.prefs.edit().putString("oauth_id",s).apply();start(h);
  }).setNegativeButton("Назад",null).show();
 }
 static void start(Home h){
  id=h.prefs.getString("oauth_id","");
  if(id.isEmpty()){setup(h);return;}
  try{
   state=random();proof=random();expires=android.os.SystemClock.elapsedRealtime()+600000;
   String hash=encode(MessageDigest.getInstance("SHA-256").digest(proof.getBytes("US-ASCII")));
   Uri u=Uri.parse("https://discord.com/oauth2/authorize?client_id="+id+"&response_type=code&scope=identify&code_challenge_method=S256&code_challenge="+hash+"&state="+state+"&redirect_uri="+Uri.encode(URI));
   h.startActivity(new Intent(Intent.ACTION_VIEW,u));
  }catch(Exception e){state=proof=null;h.toast("Не удалось открыть браузер");}
 }
 static void receive(Home h,Intent i){
  Uri u=i.getData();if(u==null||!u.isHierarchical()||!URI.equals(u.buildUpon().clearQuery().fragment(null).build().toString()))return;
  h.setIntent(new Intent(h,Home.class));
  if(state==null||!state.equals(u.getQueryParameter("state"))||android.os.SystemClock.elapsedRealtime()>expires){h.toast("Начни вход заново");return;}
  String code=u.getQueryParameter("code"),verifier=proof,client=id;state=proof=null;
  if(code==null){h.toast("Вход отменён");return;}
  int attempt=++h.attempt;
  new Thread(()->{
   try{
    OkHttpClient http=new OkHttpClient.Builder().followRedirects(false).build();
    RequestBody form=new FormBody.Builder().add("grant_type","authorization_code").add("client_id",client).add("code_verifier",verifier).add("code",code).add("redirect_uri",URI).build();
    String access;
    try(Response r=http.newCall(new Request.Builder().url("https://discord.com/api/oauth2/token").post(form).build()).execute()){
     if(!r.isSuccessful())throw new Exception();access=new JSONObject(r.body().string()).getString("access_token");
    }
    try(Response r=http.newCall(new Request.Builder().url("https://discord.com/api/v10/users/@me").header("Authorization","Bearer "+access).build()).execute()){
     if(!r.isSuccessful())throw new Exception();String name=new JSONObject(r.body().string()).getString("username");
     h.runOnUiThread(()->{if(!h.isDestroyed()&&attempt==h.attempt)h.begin("@"+name);});
    }
   }catch(Exception e){h.runOnUiThread(()->{if(!h.isDestroyed()&&attempt==h.attempt)h.toast("Проверь настройки OAuth2 и адрес возврата.");});}
  }).start();
 }
}
