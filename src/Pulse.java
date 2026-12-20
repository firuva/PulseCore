package app.pulsecore.mobile;
import android.app.*;
import android.app.usage.*;
import android.content.*;
import android.media.*;
import android.media.session.*;
import android.os.*;
import java.util.*;
import org.json.*;
import okhttp3.*;

public class Pulse extends Service {
 static volatile boolean running;
 static volatile String pending,state="Остановлено",activity="Нет активности";
 String key,foreground="",sent="";
 long last;
 Handler h=new Handler(Looper.getMainLooper());
 OkHttpClient client;
 WebSocket socket;
 boolean ready,ack;
 int seq=-1,interval,delay;
 public IBinder onBind(Intent i){return null;}
 public int onStartCommand(Intent i,int flags,int id){
  if(i==null||"stop".equals(i.getAction())){stopSelf();return START_NOT_STICKY;}
  disconnect();key=pending;pending=null;
  if(key==null){stopSelf();return START_NOT_STICKY;}
  running=true;
  NotificationManager nm=getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel("pulse","Активность",NotificationManager.IMPORTANCE_LOW));
  PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,Pulse.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
  startForeground(1,new Notification.Builder(this,"pulse").setSmallIcon(getApplicationInfo().icon).setContentTitle("PulseCore").setContentText(key.isEmpty()?"Предпросмотр":"Показ активности включён").setOngoing(true).setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,Home.class),PendingIntent.FLAG_IMMUTABLE)).addAction(new Notification.Action.Builder(null,"Остановить",stop).build()).build());
  if(key.isEmpty())state="Предпросмотр";else{client=new OkHttpClient();delay=5;connect();}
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
  if(ready&&!value.equals(sent)){try{if(socket.send(status(value)))sent=value;}catch(Exception ignored){}}
  h.postDelayed(this,5500);
 }};
 static String status(String value)throws JSONException{
  JSONArray a=new JSONArray();
  if(!value.isEmpty())a.put(new JSONObject().put("type",0).put("name",value));
  return new JSONObject().put("op",3).put("d",new JSONObject().put("since",JSONObject.NULL).put("activities",a).put("status","online").put("afk",false)).toString();
 }
 void connect(){
  state="Подключение к Discord…";seq=-1;sent="";ready=false;ack=true;
  socket=client.newWebSocket(new Request.Builder().url("wss://gateway.discord.gg/?v=10&encoding=json").build(),new WebSocketListener(){
   public void onMessage(WebSocket ws,String raw){h.post(()->{if(socket!=ws)return;try{
    JSONObject o=new JSONObject(raw);seq=o.optInt("s",seq);int op=o.getInt("op");
    if(op==10){
     interval=o.getJSONObject("d").getInt("heartbeat_interval");
     JSONObject props=new JSONObject().put("os","Android").put("browser","PulseCore").put("device","PulseCore");
     ws.send(new JSONObject().put("op",2).put("d",new JSONObject().put("token",key).put("properties",props).put("intents",0)).toString());
     h.postDelayed(beat,interval/2);
    }else if(op==11)ack=true;
    else if(op==1)heartbeat();
    else if(op==7||op==9)lost(ws,op==9?4004:0);
    else if(op==0&&"READY".equals(o.optString("t"))){ready=true;delay=5;state="Discord подключён";h.removeCallbacks(scan);scan.run();}
   }catch(Exception ex){lost(ws,0);}});}
   public void onClosing(WebSocket ws,int code,String reason){h.post(()->lost(ws,code));}
   public void onFailure(WebSocket ws,Throwable t,Response r){h.post(()->lost(ws,0));}
  });
 }
 void heartbeat(){socket.send("{\"op\":1,\"d\":"+(seq<0?"null":String.valueOf(seq))+"}");ack=false;}
 Runnable beat=new Runnable(){public void run(){if(!ack){lost(socket,0);return;}heartbeat();h.postDelayed(this,interval);}};
 void lost(WebSocket ws,int code){
  if(socket!=ws)return;ready=false;socket=null;ws.cancel();h.removeCallbacks(beat);
  if(code==4004||code>=4010){state="Discord отклонил вход ("+code+")";stopSelf();return;}
  state="Нет связи. Повтор через "+delay+" с";h.postDelayed(this::connect,delay*1000L);delay=Math.min(120,delay*2);
 }
 void disconnect(){
  h.removeCallbacksAndMessages(null);
  if(socket!=null){try{if(ready)socket.send(status(""));}catch(Exception ignored){}socket.close(1000,"Stop");socket=null;}
  if(client!=null){client.connectionPool().evictAll();client=null;}
  key=null;ready=false;foreground="";last=0;
 }
 public void onDestroy(){running=false;disconnect();if(!state.startsWith("Discord отклонил"))state="Остановлено";activity="Нет активности";super.onDestroy();}
}
