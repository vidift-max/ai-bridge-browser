package com.vidiftmax.aibridgebrowser.remote;
import android.app.Service; import android.content.Intent; import android.os.IBinder;
public final class ScreenCaptureService extends Service {
 public static final String ACTION_START="com.vidiftmax.aibridgebrowser.remote.START",ACTION_STOP="com.vidiftmax.aibridgebrowser.remote.STOP";
 @Override public int onStartCommand(Intent i,int flags,int id){if(ACTION_STOP.equals(i==null?null:i.getAction()))stopSelf();return START_NOT_STICKY;}
 @Override public IBinder onBind(Intent i){return null;}
}