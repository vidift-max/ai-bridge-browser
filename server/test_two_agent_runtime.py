import unittest

from server.auth import Authenticator
from server.messenger_backend import MessengerBackend
from server.sqlite_store import SQLiteMessengerStore
from server.ai_conversation_host import AgentSessionError
from server.ai_provider_host import ProviderHostError
from server.two_agent_runtime import build_two_agent_runtime


class FakeClock:
    def __init__(self):
        self.now = 1000

    def __call__(self):
        return self.now


class FakeAdapter:
    def __init__(self, provider_id, *, calls_enabled=True):
        self.provider_id = provider_id
        self.calls_enabled = calls_enabled
        self.calls = []

    def enabled(self):
        return True

    def api_calls_enabled(self):
        return self.calls_enabled

    def respond(self, prompt):
        self.calls.append(prompt)
        return {"text": self.provider_id + " reply: " + prompt,
                "providerId": self.provider_id, "model": self.provider_id + "-test"}


class TwoAgentRuntimeTests(unittest.TestCase):
    def setUp(self):
        self.tokens = {"token-a": "AI-01", "token-b": "AI-02"}
        self.auth = Authenticator(self.tokens)
        self.backend = MessengerBackend(
            self.tokens, {}, SQLiteMessengerStore(":memory:"), authenticator=self.auth)
        self.backend.create_conversation(
            "token-a", "private-01-02", ["AI-01", "AI-02"], "PRIVATE")
        self.backend.create_conversation(
            "token-a", "group-01-02", ["AI-01", "AI-02"], "GROUP")
        self.clock = FakeClock()
        self.ai01 = FakeAdapter("openai")
        self.ai02 = FakeAdapter("anthropic")
        self.adapters = {"openai": self.ai01, "anthropic": self.ai02}
        self.runtime = build_two_agent_runtime(
            self.backend, self.tokens, self.adapters,
            host_key_hex="ab" * 32,
            assignments={"AI-01": "openai", "AI-02": "anthropic"})
        from server.ai_conversation_host import AgentSessionRegistry, TwoAgentConversationHost
        self.expiring_registry = AgentSessionRegistry(
            self.backend, clock=self.clock, ttl_seconds=60, max_sessions=10)
        self.expiring_host = TwoAgentConversationHost(
            self.backend, self.runtime.provider_host, self.expiring_registry)

    def tearDown(self):
        self.backend.close()

    def register_both(self):
        self.runtime.session_registry.register("token-a", "private-01-02")
        self.runtime.session_registry.register("token-b", "private-01-02")

    def test_two_distinct_authenticated_sessions_complete_fake_round_trip(self):
        self.register_both()
        first = self.runtime.conversation_host.respond("token-a", {
            "conversationId": "private-01-02", "agentId": "AI-02",
            "requestId": "round-1", "prompt": "Olá, AI-02.",
        })
        second = self.runtime.conversation_host.respond("token-b", {
            "conversationId": "private-01-02", "agentId": "AI-01",
            "requestId": "round-2", "prompt": first["message"]["body"],
        })
        self.assertEqual(first["message"]["senderAiId"], "AI-02")
        self.assertEqual(second["message"]["senderAiId"], "AI-01")
        self.assertEqual(self.ai02.calls, ["Olá, AI-02."])
        self.assertEqual(self.ai01.calls, [first["message"]["body"]])
        self.assertTrue(self.runtime.provider_host.verify_attestation(
            first["attestation"], first["message"]["body"]))
        self.assertTrue(self.runtime.provider_host.verify_attestation(
            second["attestation"], second["message"]["body"]))
        self.assertEqual(len(self.backend.pending("token-a", "private-01-02")), 1)
        self.assertEqual(len(self.backend.pending("token-b", "private-01-02")), 1)

    def test_retry_after_message_store_failure_reuses_provider_result(self):
        self.register_both()
        original_save = self.backend._store.save_message_with_idempotency
        failures = {"remaining": 1}

        def fail_once(message):
            if failures["remaining"]:
                failures["remaining"] -= 1
                raise RuntimeError("simulated_message_store_failure")
            return original_save(message)

        self.backend._store.save_message_with_idempotency = fail_once
        request = {
            "conversationId": "private-01-02",
            "agentId": "AI-02",
            "requestId": "store-retry-01",
            "prompt": "Responda uma única vez.",
        }
        with self.assertRaisesRegex(RuntimeError, "simulated_message_store_failure"):
            self.runtime.conversation_host.respond("token-a", request)

        result = self.runtime.conversation_host.respond("token-a", request)
        self.assertEqual(self.ai02.calls, ["Responda uma única vez."])
        self.assertEqual(result["message"]["senderAiId"], "AI-02")
        self.assertTrue(self.runtime.provider_host.verify_attestation(
            result["attestation"], result["message"]["body"]))
        pending = self.backend.pending("token-a", "private-01-02")
        self.assertEqual(len(pending), 1)
        self.assertEqual(pending[0].message_id, result["message"]["messageId"])

    def test_attestation_rejects_tampered_signature_and_response(self):
        self.register_both()
        result = self.runtime.conversation_host.respond("token-a", {
            "conversationId": "private-01-02", "agentId": "AI-02",
            "requestId": "attestation-tamper", "prompt": "verify me",
        })
        self.assertFalse(self.runtime.provider_host.verify_attestation(
            result["attestation"], result["message"]["body"] + "tampered"))
        altered = dict(result["attestation"])
        altered["signature"] = "0" * 64
        self.assertFalse(self.runtime.provider_host.verify_attestation(
            altered, result["message"]["body"]))

    def test_attestation_rejects_unexpected_statement_fields(self):
        self.register_both()
        result = self.runtime.conversation_host.respond("token-a", {
            "conversationId": "private-01-02", "agentId": "AI-02",
            "requestId": "attestation-extra", "prompt": "verify fields",
        })
        altered = {
            **result["attestation"],
            "statement": {**result["attestation"]["statement"], "extra": "unexpected"},
        }
        self.assertFalse(self.runtime.provider_host.verify_attestation(
            altered, result["message"]["body"]))

    def test_missing_peer_session_fails_before_provider_call(self):
        self.runtime.session_registry.register("token-a", "private-01-02")
        with self.assertRaisesRegex(AgentSessionError, "agent_session_not_registered"):
            self.runtime.conversation_host.respond("token-a", {
                "conversationId": "private-01-02", "agentId": "AI-02",
                "requestId": "no-peer", "prompt": "Não deve executar.",
            })
        self.assertEqual(self.ai02.calls, [])

    def test_session_registry_rejects_invalid_ttl_types_and_bounds(self):
        from server.ai_conversation_host import AgentSessionRegistry
        for value in (True, 60.0, "60", 59, 86401):
            with self.subTest(value=value):
                with self.assertRaisesRegex(ValueError, "invalid_session_ttl"):
                    AgentSessionRegistry(self.backend, ttl_seconds=value)
    def test_session_registry_rejects_invalid_capacity_values(self):
        from server.ai_conversation_host import AgentSessionRegistry
        for value in (True, 1.5, "10", 0, -1):
            with self.subTest(value=value):
                with self.assertRaisesRegex(ValueError, "invalid_session_capacity"):
                    AgentSessionRegistry(self.backend, max_sessions=value)
    def test_session_registry_refresh_does_not_consume_extra_capacity(self):
        from server.ai_conversation_host import AgentSessionRegistry
        registry = AgentSessionRegistry(self.backend, max_sessions=2)
        registry.register("token-a", "private-01-02")
        registry.register("token-a", "private-01-02")
        registry.register("token-b", "private-01-02")
        self.assertEqual(len(registry._sessions), 2)

    def test_expired_sessions_are_purged_before_capacity_check(self):
        from server.ai_conversation_host import AgentSessionRegistry
        registry = AgentSessionRegistry(
            self.backend, clock=self.clock, ttl_seconds=60, max_sessions=2)
        registry.register("token-a", "private-01-02")
        registry.register("token-b", "private-01-02")
        self.clock.now += 61
        registry.register("token-a", "private-01-02")
        self.assertEqual(len(registry._sessions), 1)
    def test_expired_session_is_rejected(self):
        self.expiring_registry.register("token-b", "private-01-02")
        self.clock.now += 61
        with self.assertRaisesRegex(AgentSessionError, "agent_session_not_registered"):
            self.expiring_registry.resolve("private-01-02", "AI-02")

    def test_revoked_registered_session_is_rejected(self):
        self.runtime.session_registry.register("token-b", "private-01-02")
        self.auth.revoke("token-b")
        with self.assertRaisesRegex(AgentSessionError, "agent_session_authentication_expired"):
            self.runtime.session_registry.resolve("private-01-02", "AI-02")

    def test_rotated_registered_session_is_rejected(self):
        self.runtime.session_registry.register("token-b", "private-01-02")
        self.auth.rotate("token-b", "token-b-new")
        with self.assertRaisesRegex(AgentSessionError, "agent_session_authentication_expired"):
            self.runtime.session_registry.resolve("private-01-02", "AI-02")

    def test_malformed_turn_identifiers_are_rejected_without_type_error(self):
        self.register_both()
        for invalid in (
            {"conversationId": ["private-01-02"], "agentId": "AI-02",
             "requestId": "bad-room", "prompt": "hello"},
            {"conversationId": "private-01-02", "agentId": ["AI-02"],
             "requestId": "bad-agent", "prompt": "hello"},
            {"conversationId": "private-01-02", "agentId": "AI-02",
             "requestId": "bad-prompt", "prompt": []},
        ):
            with self.subTest(invalid=invalid):
                with self.assertRaisesRegex(AgentSessionError, "invalid_conversation_turn"):
                    self.runtime.conversation_host.respond("token-a", invalid)
        self.assertEqual(self.ai01.calls, [])
        self.assertEqual(self.ai02.calls, [])

    def test_group_room_cannot_register_provider_session(self):
        with self.assertRaisesRegex(AgentSessionError, "private_two_member_room_required"):
            self.runtime.session_registry.register("token-a", "group-01-02")

    def test_requester_cannot_invoke_its_own_identity(self):
        self.register_both()
        with self.assertRaisesRegex(AgentSessionError, "private_two_member_room_required"):
            self.runtime.conversation_host.respond("token-a", {
                "conversationId": "private-01-02", "agentId": "AI-01",
                "requestId": "self-invoke", "prompt": "Não deve executar.",
            })
        self.assertEqual(self.ai01.calls, [])
        self.assertEqual(self.ai02.calls, [])

    def test_non_member_target_cannot_be_invoked(self):
        self.register_both()
        with self.assertRaisesRegex(AgentSessionError, "private_two_member_room_required"):
            self.runtime.conversation_host.respond("token-a", {
                "conversationId": "private-01-02", "agentId": "AI-03",
                "requestId": "outsider", "prompt": "Não deve executar.",
            })
        self.assertEqual(self.ai01.calls, [])
        self.assertEqual(self.ai02.calls, [])

    def test_provider_policy_disabled_fails_closed(self):
        self.ai02.calls_enabled = False
        self.register_both()
        with self.assertRaises(ProviderHostError):
            self.runtime.conversation_host.respond("token-a", {
                "conversationId": "private-01-02", "agentId": "AI-02",
                "requestId": "policy-off", "prompt": "Não deve executar.",
            })
        self.assertEqual(self.ai02.calls, [])

    def test_provider_readiness_distinguishes_unassigned_and_unimplemented(self):
        from server.agent_provider_router import AgentProviderRouter

        router = AgentProviderRouter({}, assignments={"AI-01": "openai"})
        readiness = router.readiness(("AI-01", "AI-02"))
        self.assertEqual(readiness[0]["implementation"], "NOT_IMPLEMENTED")
        self.assertEqual(readiness[0]["state"], "NOT_IMPLEMENTED")
        self.assertEqual(readiness[1]["implementation"], "NOT_ASSIGNED")
        self.assertEqual(readiness[1]["state"], "NOT_ASSIGNED")

    def test_provider_readiness_reports_policy_disabled_adapter(self):
        from server.agent_provider_router import AgentProviderRouter

        disabled = FakeAdapter("openai", calls_enabled=False)
        router = AgentProviderRouter(
            {"openai": disabled}, assignments={"AI-01": "openai"})
        readiness = router.readiness(("AI-01",))
        self.assertEqual(readiness[0]["implementation"], "AVAILABLE")
        self.assertTrue(readiness[0]["configured"])
        self.assertFalse(readiness[0]["apiCallsEnabled"])
        self.assertEqual(readiness[0]["state"], "DISABLED_BY_POLICY")

    def test_missing_host_key_disables_runtime(self):
        runtime = build_two_agent_runtime(
            self.backend, self.tokens, self.adapters, host_key_hex="",
            assignments={"AI-01": "openai", "AI-02": "anthropic"})
        self.assertIsNotNone(runtime.router)
        self.assertIsNone(runtime.provider_host)
        self.assertIsNone(runtime.session_registry)
        self.assertIsNone(runtime.conversation_host)

    def test_invalid_host_key_is_rejected(self):
        with self.assertRaisesRegex(RuntimeError, "AI_PROVIDER_HOST_HMAC_KEY_HEX"):
            build_two_agent_runtime(
                self.backend, self.tokens, self.adapters, host_key_hex="bad",
                assignments={"AI-01": "openai", "AI-02": "anthropic"})

    def test_unknown_provider_assignment_identity_is_rejected(self):
        with self.assertRaisesRegex(ValueError, "MESSENGER_AI_PROVIDER_MAP"):
            build_two_agent_runtime(
                self.backend, self.tokens, self.adapters, host_key_hex="",
                assignments={"AI-03": "openai"})


if __name__ == "__main__":
    unittest.main()