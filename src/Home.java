package app.pulsecore.mobile;
import android.app.*;
import android.os.*;
import android.content.*;
import android.content.pm.*;
import android.widget.*;
import android.view.*;
import android.graphics.drawable.*;
import android.provider.Settings;
import java.util.*;

public class Home extends Activity {
 LinearLayout col;
 TextView info;
 EditText token;
 SharedPreferences prefs;
 Handler h=new Handler(Looper.getMainLooper());
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 TextView text(String label,int size,int color){
  TextView v=new TextView(this);v.setText(label);v.setTextSize(size);v.setTextColor(color);v.setPadding(0,dp(8),0,dp(8));col.addView(v);return v;
 }
 void button(String label,int color,View.OnClickListener fn){
  Button b=new Button(this);b.setAllCaps(false);b.setText(label);b.setTextColor(color==mint?bg:0xffffffff);b.setOnClickListener(fn);
  GradientDrawable d=new GradientDrawable();d.setCornerRadius(dp(14));d.setColor(color);b.setBackground(d);
  LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(48));p.setMargins(0,dp(6),0,dp(4));col.addView(b,p);
 }
 static final int mint=0xff61eac8,bg=0xff101827,gray=0xffb2c0d9,card=0xff23334c;
 void settings(String action){try{startActivity(new Intent(action));}catch(Exception e){toast("Открой специальные разрешения в настройках телефона");}}
 void toast(String t){Toast.makeText(this,t,Toast.LENGTH_LONG).show();}
 public void onCreate(Bundle state){
  super.onCreate(state);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
  prefs=getSharedPreferences("selection",0);
  ScrollView sc=new ScrollView(this);sc.setBackgroundColor(bg);col=new LinearLayout(this);col.setOrientation(1);col.setPadding(dp(18),dp(16),dp(18),dp(36));sc.addView(col);setContentView(sc);
  text("PULSE   /   CORE     •     0.1",13,mint);
  text("Моя активность",27,-1);
  info=text("",16,gray);
  button("Выбрать приложения",card,v->select());
  button("Музыка и видео  ›  Доступ к уведомлениям",card,v->settings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
  button("Приложения  ›  Статистика использования",card,v->settings(Settings.ACTION_USAGE_ACCESS_SETTINGS));
  text("Выбери, чем делиться. Музыка и видео определяются по медиасеансу. На Android Go доступ к нему может быть отключён системой.",14,gray);
  button("Предпросмотр без входа",card,v->begin(""));
  text("Discord",21,-1);
  text("Неофициальное подключение. За автоматизацию личного аккаунта Discord может его заблокировать. Токен даёт доступ к аккаунту. Вводи только свой. Он не сохраняется на диск.",14,gray);
  token=new EditText(this);token.setHint("Личный токен");token.setSingleLine();token.setInputType(129);token.setSaveEnabled(false);token.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);col.addView(token);
  button("Показывать в Discord",mint,v->{String t=token.getText().toString().trim();if(t.isEmpty()){toast("Введи токен или выбери предпросмотр");return;}token.setText("");begin(t);});
  button("Остановить и выйти",card,v->{token.setText("");stopService(new Intent(this,Pulse.class));});
 }
 void begin(String t){
  if(prefs.getStringSet("apps",Collections.emptySet()).isEmpty()){select();return;}
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},1);
  Pulse.pending=t;startForegroundService(new Intent(this,Pulse.class));
 }
 void select(){
  PackageManager pm=getPackageManager();TreeMap<String,String> names=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
  for(ResolveInfo r:pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)){
   String p=r.activityInfo.packageName;if(!p.equals(getPackageName()))names.put(r.loadLabel(pm)+"\n"+p,p);
  }
  String[] ids=names.values().toArray(new String[0]);boolean[] checked=new boolean[ids.length];
  Set<String> chosen=new HashSet<>(prefs.getStringSet("apps",Collections.emptySet()));
  for(int i=0;i<ids.length;i++)checked[i]=chosen.contains(ids[i]);
  new AlertDialog.Builder(this).setTitle("Видно в Discord").setMultiChoiceItems(names.keySet().toArray(new String[0]),checked,(d,i,on)->{if(on)chosen.add(ids[i]);else chosen.remove(ids[i]);}).setPositiveButton("Сохранить",(d,i)->prefs.edit().putStringSet("apps",chosen).apply()).setNegativeButton("Отмена",null).show();
 }
 Runnable tick=new Runnable(){public void run(){info.setText(Pulse.state+"\n"+Pulse.activity+"\nВыбрано приложений: "+prefs.getStringSet("apps",Collections.emptySet()).size());h.postDelayed(this,1200);}};
 protected void onResume(){super.onResume();tick.run();}
 protected void onPause(){h.removeCallbacks(tick);super.onPause();}
}
