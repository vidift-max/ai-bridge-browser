package com.vidiftmax.aibridgebrowser.remote;
import java.util.Collections;
import java.util.Map;
public final class RemoteCommand {
 public enum Type { TAP, SWIPE, BACK, HOME, RECENTS, STOP }
 public final String commandId, sessionId; public final Type type; public final long issuedAtMillis, expiresAtMillis, sequence; public final Map<String,Double> payload;
 public RemoteCommand(String commandId,String sessionId,Type type,long issuedAtMillis,long expiresAtMillis,long sequence,Map<String,Double> payload){
  this.commandId=commandId;this.sessionId=sessionId;this.type=type;this.issuedAtMillis=issuedAtMillis;this.expiresAtMillis=expiresAtMillis;this.sequence=sequence;
  this.payload=payload==null?Collections.emptyMap():Collections.unmodifiableMap(payload);
 }
}