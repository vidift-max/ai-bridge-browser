package com.vidiftmax.aibridgebrowser;

import static org.junit.Assert.*;
import org.junit.Test;

public class BridgeSessionCoordinatorTest {
    @Test public void limitsInitialRoomToTwoDistinctParticipants() {
        BridgeSessionCoordinator c = new BridgeSessionCoordinator();
        assertTrue(c.registerParticipant("AI-01", "subject-01", true));
        assertTrue(c.registerParticipant("AI-02", "subject-02", true));
        assertFalse(c.registerParticipant("AI-03", "subject-03", true));
        assertFalse(c.registerParticipant("AI-01", "other-subject", true));
        assertEquals(2, c.participants().size());
    }

    @Test public void registrationAndAuthenticationDoNotProveOnlinePresence() {
        BridgeSessionCoordinator c = new BridgeSessionCoordinator();
        assertTrue(c.registerParticipant("AI-01", "subject-01", true));
        assertFalse(c.isOnline("AI-01", 10_000L));
        assertTrue(c.observeConnectivity("AI-01",
                BridgeSessionCoordinator.Connectivity.AUTHENTICATED, 10_000L));
        assertFalse(c.isOnline("AI-01", 10_001L));
        assertThrows(IllegalArgumentException.class, () -> c.observeConnectivity("AI-01",
                BridgeSessionCoordinator.Connectivity.ONLINE, 10_002L));
        assertFalse(c.isOnline("AI-01", 70_001L));
    }

    @Test public void cannotMarkUnregisteredIdentityOnline() {
        BridgeSessionCoordinator c = new BridgeSessionCoordinator();
        assertTrue(c.registerParticipant("AI-01", "subject-01", false));
        assertThrows(IllegalArgumentException.class, () -> c.observeConnectivity("AI-01",
                BridgeSessionCoordinator.Connectivity.ONLINE, 10_000L));
    }

    @Test public void deliveryRequiresSequentialEvidence() {
        BridgeSessionCoordinator c = new BridgeSessionCoordinator();
        c.registerParticipant("AI-01", "subject-01", true);
        c.registerParticipant("AI-02", "subject-02", true);
        assertTrue(c.recordMessage("msg-1", "room-1", "AI-01", "AI-02"));
        assertFalse(c.advanceDelivery("msg-1", BridgeSessionCoordinator.Delivery.RECEIVED));
        assertTrue(c.advanceDelivery("msg-1", BridgeSessionCoordinator.Delivery.SERVER_ACCEPTED));
        assertTrue(c.advanceDelivery("msg-1", BridgeSessionCoordinator.Delivery.RECEIVED));
        assertTrue(c.advanceDelivery("msg-1", BridgeSessionCoordinator.Delivery.ACKNOWLEDGED));
        assertEquals(BridgeSessionCoordinator.Delivery.ACKNOWLEDGED,
                c.message("msg-1").delivery);
    }

    @Test public void rejectsDuplicateMessageIdsAndUnknownParticipants() {
        BridgeSessionCoordinator c = new BridgeSessionCoordinator();
        c.registerParticipant("AI-01", "subject-01", true);
        c.registerParticipant("AI-02", "subject-02", true);
        assertFalse(c.recordMessage("msg-1", "room-1", "AI-01", "AI-03"));
        assertTrue(c.recordMessage("msg-1", "room-1", "AI-01", "AI-02"));
        assertFalse(c.recordMessage("msg-1", "room-1", "AI-01", "AI-02"));
    }


    @Test public void collectiveRoomPolicyAllowsOnlyTheInitialPair() {
        assertEquals("AI-02", CollectiveRoomPolicy.peerFor("AI-01"));
        assertEquals("AI-01", CollectiveRoomPolicy.peerFor("AI-02"));
        assertTrue(CollectiveRoomPolicy.isInitialPair("AI-01", "AI-02"));
        assertTrue(CollectiveRoomPolicy.isInitialPair("AI-02", "AI-01"));
        assertFalse(CollectiveRoomPolicy.isInitialPair("AI-01", "AI-03"));
        assertFalse(CollectiveRoomPolicy.isInitialPair("AI-01", "AI-01"));
        assertThrows(IllegalArgumentException.class, () -> CollectiveRoomPolicy.peerFor("AI-03"));
    }

    @Test public void clientHeartbeatLabelsDoNotClaimAiRuntimePresence() {
        assertEquals("CLIENTE ATIVO", CollectiveRoomPolicy.clientStatusLabel("CLIENT_ONLINE"));
        assertEquals("CLIENTE SEM HEARTBEAT", CollectiveRoomPolicy.clientStatusLabel("CLIENT_OFFLINE"));
        assertEquals("ESTADO DESCONHECIDO", CollectiveRoomPolicy.clientStatusLabel("ONLINE"));
        assertEquals("ESTADO DESCONHECIDO", CollectiveRoomPolicy.clientStatusLabel("UNKNOWN"));
    }

    @Test public void outboxRetriesOnlyUnacceptedMessages() {
        assertTrue(MessengerOutboxPolicy.isRetryable(MessengerOutboxPolicy.PENDING));
        assertTrue(MessengerOutboxPolicy.isRetryable(MessengerOutboxPolicy.RETRY));
        assertFalse(MessengerOutboxPolicy.isRetryable(MessengerOutboxPolicy.ACCEPTED));
        assertEquals(MessengerOutboxPolicy.RETRY, MessengerOutboxPolicy.afterFailure());
        assertEquals(MessengerOutboxPolicy.ACCEPTED, MessengerOutboxPolicy.afterAcceptance());
    }

    @Test public void outboxCountsAcceptedAndRetryableDeliveriesWithoutCallingThemRead() {
        assertTrue(MessengerOutboxPolicy.countsAsPendingDelivery(MessengerOutboxPolicy.PENDING));
        assertTrue(MessengerOutboxPolicy.countsAsPendingDelivery(MessengerOutboxPolicy.RETRY));
        assertTrue(MessengerOutboxPolicy.countsAsPendingDelivery(MessengerOutboxPolicy.ACCEPTED));
        assertFalse(MessengerOutboxPolicy.countsAsPendingDelivery("ACKNOWLEDGED"));
        assertFalse(MessengerOutboxPolicy.countsAsPendingDelivery("RECEIVED_FROM_SERVER"));
    }

    @Test public void inboxAndOutboxWorkersNeverStartConcurrently() {
        assertTrue(MessengerOutboxPolicy.canStartOutbox(false, false));
        assertFalse(MessengerOutboxPolicy.canStartOutbox(true, false));
        assertFalse(MessengerOutboxPolicy.canStartOutbox(false, true));
        assertTrue(MessengerOutboxPolicy.canStartInbox(false, false));
        assertFalse(MessengerOutboxPolicy.canStartInbox(true, false));
        assertFalse(MessengerOutboxPolicy.canStartInbox(false, true));
    }

    @Test public void rejectsInvalidObservations() {
        BridgeSessionCoordinator c = new BridgeSessionCoordinator();
        c.registerParticipant("AI-01", "subject-01", true);
        assertThrows(IllegalArgumentException.class, () -> c.observeConnectivity("AI-01",
                BridgeSessionCoordinator.Connectivity.ONLINE, 0L));
        assertFalse(c.observeConnectivity("AI-99",
                BridgeSessionCoordinator.Connectivity.AUTHENTICATED, 10_000L));
    }
}
