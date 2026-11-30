package com.vidiftmax.aibridgebrowser.remote;
import static org.junit.Assert.*; import java.util.Collections; import java.util.HashMap; import org.junit.Test;
public class RemoteControlTest {
 private static RemoteCommand c(String s,long q){long n=System.currentTimeMillis();return new RemoteCommand("c"+q,s,RemoteCommand.Type.BACK,n,n+5000,q,Collections.emptyMap());}
 @Test public void approvalRequired(){RemoteSessionManager m=new RemoteSessionManager();m.beginPairing();m.requestLocalApproval("s",System.currentTimeMillis()+60000);assertFalse(m.accept(c("s",1),System.currentTimeMillis()));m.approveLocally();assertTrue(m.accept(c("s",1),System.currentTimeMillis()));}
 @Test public void replayRejected(){RemoteSessionManager m=new RemoteSessionManager();m.beginPairing();m.requestLocalApproval("s",System.currentTimeMillis()+60000);m.approveLocally();assertTrue(m.accept(c("s",1),System.currentTimeMillis()));assertFalse(m.accept(c("s",1),System.currentTimeMillis()));}
 @Test public void wrongSessionRejected(){RemoteSessionManager m=new RemoteSessionManager();m.beginPairing();m.requestLocalApproval("s",System.currentTimeMillis()+60000);m.approveLocally();assertFalse(m.accept(c("x",1),System.currentTimeMillis()));}
 @Test public void expiredRejected(){long n=System.currentTimeMillis();RemoteCommand x=new RemoteCommand("x","s",RemoteCommand.Type.BACK,n-10000,n-1,1,Collections.emptyMap());assertFalse(RemoteCommandValidator.isFresh(x,n));}
 @Test public void coordinatesBounded(){HashMap<String,Double> p=new HashMap<>();p.put("x",1.1);p.put("y",.5);long n=System.currentTimeMillis();assertFalse(RemoteCommandValidator.validPayload(new RemoteCommand("x","s",RemoteCommand.Type.TAP,n,n+1000,1,p)));}
}