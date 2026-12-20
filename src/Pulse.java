package app.pulsecore.mobile;
import android.app.*;
import android.app.usage.*;
import android.content.*;
import android.media.*;
import android.media.session.*;
import android.os.*;
import java.util.*;



public class Pulse extends Service {
 static volatile boolean running;
 static volatile String pending,state="Остановлено",activity="Нет активности";
 String foreground="";
 long last;
 Handler h=new Handler(Looper.getMainLooper());
 public IBinder onBind(Intent i){return null;}
 public int onStartCommand(Intent i,int flags,int id){
  if(i==null||"stop".equals(i.getAction())){stopSelf();return START_NOT_STICKY;}
  h.removeCallbacksAndMessages(null);String account=pending;pending=null;
  if(account==null){stopSelf();return START_NOT_STICKY;}
  running=true;
  NotificationManager nm=getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel("pulse","Активность",NotificationManager.IMPORTANCE_LOW));
  PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,Pulse.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
  startForeground(1,new Notification.Builder(this,"pulse").setSmallIcon(getApplicationInfo().icon).setContentTitle("PulseCore").setContentText("Локальный просмотр").setOngoing(true).setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,Home.class),PendingIntent.FLAG_IMMUTABLE)).addAction(new Notification.Action.Builder(null,"Остановить",stop).build()).build());
  state=account.isEmpty()?"Предпросмотр":"Discord "+account+" · Только на телефоне";
  scan.run();return START_NOT_STICKY;
 }
 String detect(){
  Set<String> apps=getSharedPreferences("selection",0).getStringSet("apps",Collections.emptySet());
  long now=System.currentTimeMillis();
  UsageEvents events=getSystemService(UsageStatsManager.class).queryEvents(last==0?now-60000:last,now);last=now;
  UsageEvents.Event e=new UsageEvents.Event();
  while(events!=null&&events.hasNextEvent()){events.getNextEvent(e);if(e.getEventType()==1)foreground=e.getPackageName();else if(e.getEventType()==2&&foreground.equals(e.getPackageName()))foreground="";}
  try{
   for(MediaController c:getSystemService(MediaSessionManager.class).getActiveSessions(new ComponentName(this,Listen.class))){
    String p=c.getPackageName();PlaybackState s=c.getPlaybackState();MediaMetadata m=c.getMetadata();
    if(!apps.contains(p)||s==null||s.getState()!=PlaybackState.STATE_PLAYING||m==null)continue;
    String t=m.getString(MediaMetadata.METADATA_KEY_TITLE),a=m.getString(MediaMetadata.METADATA_KEY_ARTIST);
    if(t==null||t.trim().isEmpty())continue;
    boolean video=p.equals("com.google.android.youtube")||p.contains("netflix")||p.contains("rutube")||p.contains("videoplayer");
    return (video?"Смотрит ":"Слушает ")+t+(a==null||a.isEmpty()?"":" · "+a);
   }
  }catch(Exception ignored){}
  if(!apps.contains(foreground)||!getSystemService(PowerManager.class).isInteractive()||getSystemService(KeyguardManager.class).isKeyguardLocked())return "";
  try{return "В приложении "+getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(foreground,0));}catch(Exception ignored){return "";}
 }
 Runnable scan=new Runnable(){public void run(){
  String value="";
  try{value=detect().replaceAll("[\\p{Cntrl}]"," ").trim();if(value.codePointCount(0,value.length())>100)value=value.substring(0,value.offsetByCodePoints(0,100));}catch(Exception ignored){}
  activity=value.isEmpty()?"Нет активности":value;
  h.postDelayed(this,5500);
 }};
 public void onDestroy(){running=false;h.removeCallbacksAndMessages(null);state="Остановлено";activity="Нет активности";super.onDestroy();}
}
