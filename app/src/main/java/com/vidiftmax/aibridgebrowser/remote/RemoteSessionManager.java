package com.vidiftmax.aibridgebrowser.remote;
public final class RemoteSessionManager {
 private RemoteSessionState state=RemoteSessionState.OFF; private String sessionId; private long lastSequence=-1,expiresAt;
 public synchronized RemoteSessionState state(){return state;}
 public synchronized void beginPairing(){require(RemoteSessionState.OFF,RemoteSessionState.EXPIRED,RemoteSessionState.REVOKED,RemoteSessionState.STOPPED);state=RemoteSessionState.PAIRING;}
 public synchronized void requestLocalApproval(String id,long expiry){require(RemoteSessionState.PAIRING);if(id==null||id.trim().isEmpty()||expiry<=System.currentTimeMillis())throw new IllegalArgumentException("invalid session");sessionId=id;expiresAt=expiry;lastSequence=-1;state=RemoteSessionState.WAITING_FOR_LOCAL_APPROVAL;}
 public synchronized void approveLocally(){require(RemoteSessionState.WAITING_FOR_LOCAL_APPROVAL);state=RemoteSessionState.ACTIVE;}
 public synchronized boolean accept(RemoteCommand c,long now){if(state!=RemoteSessionState.ACTIVE||c==null)return false;if(!sessionId.equals(c.sessionId)||now>expiresAt){state=RemoteSessionState.EXPIRED;return false;}if(!RemoteCommandValidator.isFresh(c,now)||!RemoteCommandValidator.validPayload(c)||c.sequence<=lastSequence)return false;lastSequence=c.sequence;if(c.type==RemoteCommand.Type.STOP)stop();return true;}
 public synchronized void stop(){state=RemoteSessionState.STOPPED;sessionId=null;expiresAt=0;}
 public synchronized void revoke(){state=RemoteSessionState.REVOKED;sessionId=null;expiresAt=0;}
 private void require(RemoteSessionState... a){for(RemoteSessionState s:a)if(state==s)return;throw new IllegalStateException("invalid state transition from "+state);}
}