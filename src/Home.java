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
 Updates updates;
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
 LinearLayout login,dash,setup;
 TextView mode,summary;

 void section(LinearLayout parent,String name){
  col=new LinearLayout(this);col.setOrientation(1);col.setPadding(dp(14),dp(12),dp(14),dp(14));
  GradientDrawable d=new GradientDrawable();d.setColor(0xff17253a);d.setCornerRadius(dp(20));col.setBackground(d);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(12);parent.addView(col,lp);
  text(name,21,-1);
 }
 void page(LinearLayout which){
  for(LinearLayout p:new LinearLayout[]{login,dash,setup})p.setVisibility(p==which?View.VISIBLE:View.GONE);
 }
 public void onCreate(Bundle saved){
  super.onCreate(saved);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
  prefs=getSharedPreferences("selection",0);
  ScrollView sc=new ScrollView(this);sc.setBackgroundColor(bg);col=new LinearLayout(this);col.setOrientation(1);col.setPadding(dp(16),dp(14),dp(16),dp(26));sc.addView(col);setContentView(sc);
  LinearLayout root=col;text("◈   PulseCore",24,mint);
  section(root,"Вход в Discord");login=col;
  text("Показывай в профиле, что слушаешь, смотришь или запускаешь.",15,gray);
  token=new EditText(this);token.setHint("Личный токен Discord");token.setSingleLine();token.setInputType(129);token.setSaveEnabled(false);token.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);col.addView(token);
  text("Неофициальный вход. Discord запрещает автоматизацию личных аккаунтов и может заблокировать аккаунт. Токен не сохраняется на диск.",13,gray);
  button("Войти",mint,v->{String t=token.getText().toString().trim();if(t.isEmpty()){toast("Введи токен");return;}token.setText("");begin(t);});
  TextView demo=text("Попробовать без входа",15,mint);demo.setGravity(Gravity.CENTER);demo.setOnClickListener(v->begin(""));
  section(root,"Моя активность");dash=col;
  mode=text("",14,mint);info=text("",21,-1);summary=text("",14,gray);
  button("Настройки",card,v->page(setup));
  TextView exit=text("Остановить и выйти",14,gray);exit.setGravity(Gravity.CENTER);exit.setOnClickListener(v->{Pulse.pending=null;stopService(new Intent(this,Pulse.class));page(login);});
  section(root,"Настройки");setup=col;
  button("Выбрать приложения",mint,v->select());
  text("Для треков и видео нужен доступ к уведомлениям. На Android Go он может быть недоступен.",14,gray);
  button("Доступ к уведомлениям",card,v->settings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
  text("Для названий открытых приложений нужен доступ к статистике.",14,gray);
  button("Статистика использования",card,v->settings(Settings.ACTION_USAGE_ACCESS_SETTINGS));
  updates=new Updates(this,root);
  button("К активности",card,v->page(dash));
  col=root;page(Pulse.running?dash:login);
 }
 public void onBackPressed(){if(setup.getVisibility()==View.VISIBLE)page(dash);else super.onBackPressed();}
 void begin(String t){
  ((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(token.getWindowToken(),0);
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},1);
  Pulse.pending=t;Pulse.state=t.isEmpty()?"Предпросмотр":"Подключение…";startForegroundService(new Intent(this,Pulse.class));page(dash);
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
 Runnable tick=new Runnable(){public void run(){
  mode.setText(Pulse.state);info.setText(Pulse.activity);
  int n=prefs.getStringSet("apps",Collections.emptySet()).size();
  summary.setText(n==0?"Выбери приложения в настройках, чтобы начать.":"Выбрано приложений: "+n);
  if(!Pulse.running&&Pulse.state.startsWith("Discord отклонил")&&login.getVisibility()!=View.VISIBLE){page(login);toast(Pulse.state);}
  h.postDelayed(this,1200);
 }};
 protected void onResume(){super.onResume();updates.refresh(false);tick.run();}
 protected void onPause(){h.removeCallbacks(tick);super.onPause();}
}
