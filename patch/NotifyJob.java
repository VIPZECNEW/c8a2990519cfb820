package cv.irogram.android;
import android.app.*;import android.app.job.*;import android.content.*;import android.os.Build;import org.json.*;import java.net.*;import java.io.*;
public final class NotifyJob extends JobService{
 public static void install(Context c){
  try{
   JobScheduler js=(JobScheduler)c.getSystemService("jobscheduler");
   SharedPreferences p=c.getSharedPreferences("ig.alerts",0);
   if(!p.contains("start"))p.edit().putLong("start",System.currentTimeMillis()).apply();
   for(JobInfo j:js.getAllPendingJobs())if(j.getId()==713507&&(Build.VERSION.SDK_INT<24||j.getIntervalMillis()==900000))return;
   JobInfo.Builder b=new JobInfo.Builder(713507,new ComponentName(c,NotifyJob.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY);
   if(Build.VERSION.SDK_INT>=24)b.setPeriodic(900000,300000);else b.setPeriodic(900000);
   if(c.checkCallingOrSelfPermission("android.permission.RECEIVE_BOOT_COMPLETED")==0)b.setPersisted(true);
   js.schedule(b.build());
  }catch(Exception ignored){}
 }
 volatile boolean stop;
 public boolean onStartJob(JobParameters params){
  stop=false;
  new Thread(()->{try{for(int i=0;i<4&&!stop;i++)try{check(i);}catch(Exception ignored){}}finally{if(!stop)jobFinished(params,false);}}).start();return true;
 }
 public boolean onStopJob(JobParameters p){stop=true;return true;}
 void check(int i)throws Exception{
  SharedPreferences auth=getSharedPreferences("irogram.session."+i,0),p=getSharedPreferences("ig.alerts",0);
  String token=auth.getString("token","");long now=System.currentTimeMillis();
  long next=p.getLong("next"+i,0);
  if(token.isEmpty()||now<next&&next-now<=900000||now-p.getLong("lastUse"+i,0)>30*86400000L)return;
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)return;
  p.edit().putLong("next"+i,now+900000).apply();
  HttpURLConnection c=(HttpURLConnection)new URL("https://irogram.cv/api/alerts").openConnection();
  try{
   c.setInstanceFollowRedirects(false);c.setConnectTimeout(6500);c.setReadTimeout(9000);c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");c.setRequestProperty("Authorization","Bearer "+token);
   try(OutputStream out=c.getOutputStream()){out.write(new JSONObject().put("since",Math.max(p.getLong("last"+i,0),p.getLong("lastUse"+i,now))).toString().getBytes("UTF-8"));}
   if(c.getResponseCode()!=200)return;
   BufferedReader r=new BufferedReader(new InputStreamReader(c.getInputStream(),"UTF-8"));JSONObject o=new JSONObject(r.readLine());r.close();
   if(stop||!token.equals(auth.getString("token","")))return;
   String text=o.optString("body","");
   if(text.isEmpty()&&o.optInt("count")>0)text="پیام جدید دارید";
   if(!text.isEmpty()){
    NotificationManager nm=(NotificationManager)getSystemService("notification");String key="irogram.alerts";
    if(Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(new NotificationChannel(key,"اطلاعیه‌های آیروگرام",3));
    Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,key):new Notification.Builder(this);
    Intent open=getPackageManager().getLaunchIntentForPackage(getPackageName());
    b.setContentTitle("IroGram").setContentText(text).setSmallIcon(0x7f0d0000).setAutoCancel(true).setVisibility(-1).setStyle(new Notification.BigTextStyle().bigText(text));
    if(open!=null)b.setContentIntent(PendingIntent.getActivity(this,i,open,201326592));
    nm.notify(73010+i,b.build());
   }
   p.edit().putLong("last"+i,o.getLong("now")).putLong("next"+i,now+Math.max(900000,Math.min(3600000,o.optLong("after",900000)))).apply();
  }finally{c.disconnect();}
 }
}
