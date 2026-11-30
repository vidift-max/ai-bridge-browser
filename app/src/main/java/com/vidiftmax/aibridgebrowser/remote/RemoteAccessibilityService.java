package com.vidiftmax.aibridgebrowser.remote;
import android.accessibilityservice.AccessibilityService; import android.accessibilityservice.GestureDescription; import android.graphics.Path; import android.view.accessibility.AccessibilityEvent;
public final class RemoteAccessibilityService extends AccessibilityService {
 private static final RemoteSessionManager S=new RemoteSessionManager();
 public static RemoteSessionManager sessionManager(){return S;}
 @Override public void onAccessibilityEvent(AccessibilityEvent e){}
 @Override public void onInterrupt(){}
 public boolean execute(RemoteCommand c,int w,int h,long now){
  if(!S.accept(c,now))return false;
  switch(c.type){
   case STOP:return true;
   case BACK:return performGlobalAction(GLOBAL_ACTION_BACK);
   case HOME:return performGlobalAction(GLOBAL_ACTION_HOME);
   case RECENTS:return performGlobalAction(GLOBAL_ACTION_RECENTS);
   case TAP:return gesture(c,w,h,80);
   case SWIPE:return gesture(c,w,h,Math.round(c.payload.get("duration_ms")));
   default:return false;
  }
 }
 private boolean gesture(RemoteCommand c,int w,int h,long d){
  Path p=new Path();
  double x1=c.type==RemoteCommand.Type.TAP?c.payload.get("x"):c.payload.get("x1"),y1=c.type==RemoteCommand.Type.TAP?c.payload.get("y"):c.payload.get("y1");
  p.moveTo((float)(x1*w),(float)(y1*h));
  if(c.type==RemoteCommand.Type.SWIPE)p.lineTo((float)(c.payload.get("x2")*w),(float)(c.payload.get("y2")*h));
  return dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(p,0,d)).build(),null,null);
 }
}