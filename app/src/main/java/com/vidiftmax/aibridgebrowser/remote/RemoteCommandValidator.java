package com.vidiftmax.aibridgebrowser.remote;
public final class RemoteCommandValidator {
 private static final long MAX_CLOCK_SKEW_MS=30_000L;
 private RemoteCommandValidator(){}
 public static boolean isFresh(RemoteCommand c,long now){return c!=null&&c.issuedAtMillis<=now+MAX_CLOCK_SKEW_MS&&c.expiresAtMillis>=now&&c.expiresAtMillis>c.issuedAtMillis;}
 public static boolean isNormalizedCoordinate(double v){return v>=0&&v<=1&&!Double.isNaN(v)&&!Double.isInfinite(v);}
 public static boolean validPayload(RemoteCommand c){
  if(c==null||c.type==null)return false;
  if(c.type==RemoteCommand.Type.TAP)return coord(c,"x")&&coord(c,"y");
  if(c.type==RemoteCommand.Type.SWIPE)return coord(c,"x1")&&coord(c,"y1")&&coord(c,"x2")&&coord(c,"y2")&&value(c,"duration_ms")>=50&&value(c,"duration_ms")<=10000;
  return c.payload.isEmpty();
 }
 private static boolean coord(RemoteCommand c,String k){return isNormalizedCoordinate(value(c,k));}
 private static double value(RemoteCommand c,String k){Double v=c.payload.get(k);return v==null?Double.NaN:v;}
}