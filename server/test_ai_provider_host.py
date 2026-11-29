import threading
import unittest

from server.ai_provider_host import AuthenticatedProviderHost, ProviderHostError
from server.provider_adapter_contract import ProviderPolicyDisabled


class AuthenticatedProviderHostTest(unittest.TestCase):
    def setUp(self):
        self.calls = []
        self.host = AuthenticatedProviderHost(
            authenticate=lambda token: {"good-token": "AI-ALPHA", "peer-token": "AI-BETA"}.get(token),
            authorize_agent=lambda principal, room, agent: (
                room == "private-1" and
                (principal == "AI-ALPHA" and agent == "AI-ALPHA" or
                 principal == "AI-BETA" and agent == "AI-BETA")
            ),
            resolve_provider=lambda agent: lambda prompt: (
                self.calls.append((agent, prompt)) or
                {"text": "Resposta de " + agent, "providerId": "local-test",
                 "model": "fake-v1"}
            ),
            attestation_key=b"k" * 32,
            clock=lambda: 1800000000,
        )
        self.request = {
            "conversationId": "private-1",
            "agentId": "AI-ALPHA",
            "requestId": "req-001",
            "prompt": "Olá, IA.",
        }

    def test_policy_revocation_returns_503_and_releases_request(self):
        host = AuthenticatedProviderHost(
            authenticate=lambda _token: "AI-ALPHA",
            authorize_agent=lambda *_args: True,
            resolve_provider=lambda _agent: lambda _prompt: (_ for _ in ()).throw(
                ProviderPolicyDisabled("provider_disabled_by_policy")),
            attestation_key=b"p" * 32,
        )
        with self.assertRaisesRegex(ProviderHostError, "provider_disabled_by_policy") as error:
            host.execute("token", self.request)
        self.assertEqual(error.exception.status, 503)
        self.assertEqual(host._inflight, set())

    def test_missing_bearer_is_rejected_before_provider(self):
        with self.assertRaisesRegex(ProviderHostError, "authentication_required") as error:
            self.host.execute(None, self.request)
        self.assertEqual(error.exception.status, 401)
        self.assertEqual(self.calls, [])

    def test_invalid_token_is_rejected(self):
        with self.assertRaisesRegex(ProviderHostError, "authentication_failed"):
            self.host.execute("invalid", self.request)
        self.assertEqual(self.calls, [])

    def test_authenticated_agent_can_only_invoke_own_identity(self):
        with self.assertRaisesRegex(ProviderHostError, "agent_not_authorized_for_private_room"):
            self.host.execute("peer-token", self.request)
        self.assertEqual(self.calls, [])

    def test_server_resolves_provider_and_returns_signed_attestation(self):
        result = self.host.execute("good-token", self.request)
        self.assertEqual(self.calls, [("AI-ALPHA", "Olá, IA.")])
        self.assertEqual(result["text"], "Resposta de AI-ALPHA")
        self.assertTrue(self.host.verify_attestation(result["attestation"], result["text"]))
        statement = result["attestation"]["statement"]
        self.assertEqual(statement["principal"], "AI-ALPHA")
        self.assertEqual(statement["agentId"], "AI-ALPHA")
        self.assertEqual(statement["conversationId"], "private-1")
        self.assertEqual(statement["serverIdentity"], "AI-BRIDGE-HOST")

    def test_response_body_is_cryptographically_bound(self):
        result = self.host.execute("good-token", self.request)
        self.assertFalse(self.host.verify_attestation(result["attestation"], "alterado"))

    def test_attestation_statement_tampering_is_rejected(self):
        result = self.host.execute("good-token", self.request)
        altered = dict(result["attestation"])
        altered["statement"] = dict(altered["statement"], agentId="AI-BETA")
        self.assertFalse(self.host.verify_attestation(altered, result["text"]))

    def test_replayed_successful_request_id_returns_cached_result(self):
        first = self.host.execute("good-token", self.request)
        second = self.host.execute("good-token", self.request)
        self.assertEqual(second, first)
        second["attestation"]["statement"]["model"] = "tampered"
        third = self.host.execute("good-token", self.request)
        self.assertEqual(third["attestation"]["statement"]["model"], "fake-v1")
        self.assertEqual(len(self.calls), 1)

    def test_reused_request_id_with_different_payload_is_rejected(self):
        self.host.execute("good-token", self.request)
        altered = dict(self.request, prompt="payload diferente")
        with self.assertRaisesRegex(ProviderHostError, "request_id_reused") as error:
            self.host.execute("good-token", altered)
        self.assertEqual(error.exception.status, 409)
        self.assertEqual(len(self.calls), 1)

    def test_same_request_id_is_scoped_to_authenticated_principal(self):
        first = self.host.execute("good-token", self.request)
        peer_request = dict(self.request, agentId="AI-BETA")
        second = self.host.execute("peer-token", peer_request)
        self.assertNotEqual(second, first)
        self.assertEqual(len(self.calls), 2)
        self.assertEqual(self.calls[0], ("AI-ALPHA", "Olá, IA."))
        self.assertEqual(self.calls[1], ("AI-BETA", "Olá, IA."))

    def test_inflight_duplicate_request_is_rejected(self):
        started = threading.Event()
        release = threading.Event()
        calls = []

        def provider(prompt):
            calls.append(prompt)
            started.set()
            release.wait(timeout=2)
            return {"text": "concurrent ok", "providerId": "local-test", "model": "fake-v1"}

        host = AuthenticatedProviderHost(
            authenticate=lambda _token: "AI-ALPHA",
            authorize_agent=lambda *_args: True,
            resolve_provider=lambda _agent: provider,
            attestation_key=b"c" * 32,
        )
        errors = []

        def first_call():
            try:
                host.execute("token", self.request)
            except Exception as exc:
                errors.append(exc)

        thread = threading.Thread(target=first_call)
        thread.start()
        self.assertTrue(started.wait(timeout=2))
        with self.assertRaisesRegex(ProviderHostError, "duplicate_request") as error:
            host.execute("token", self.request)
        self.assertEqual(error.exception.status, 409)
        release.set()
        thread.join(timeout=2)
        self.assertEqual(errors, [])
        self.assertEqual(calls, ["Olá, IA."])

    def test_attestation_failure_releases_request_id_for_retry(self):
        calls = []
        clock_calls = {"value": 0}

        def clock():
            clock_calls["value"] += 1
            if clock_calls["value"] == 1:
                raise RuntimeError("clock unavailable")
            return 1800000000

        def provider(prompt):
            calls.append(prompt)
            return {"text": "retry after attestation", "providerId": "local-test",
                    "model": "fake-v1"}

        host = AuthenticatedProviderHost(
            authenticate=lambda _token: "AI-ALPHA",
            authorize_agent=lambda *_args: True,
            resolve_provider=lambda _agent: provider,
            attestation_key=b"a" * 32,
            clock=clock,
        )
        with self.assertRaisesRegex(ProviderHostError, "provider_attestation_failed") as error:
            host.execute("token", self.request)
        self.assertEqual(error.exception.status, 500)
        result = host.execute("token", self.request)
        self.assertEqual(result["text"], "retry after attestation")
        self.assertTrue(host.verify_attestation(result["attestation"], result["text"]))
        self.assertEqual(calls, ["Olá, IA.", "Olá, IA."])

    def test_provider_failure_releases_request_id_for_retry(self):
        calls = []
        fail_once = {"value": True}

        def provider(prompt):
            calls.append(prompt)
            if fail_once["value"]:
                fail_once["value"] = False
                raise RuntimeError("temporary provider failure")
            return {"text": "retry ok", "providerId": "local-test", "model": "fake-v1"}

        host = AuthenticatedProviderHost(
            authenticate=lambda _token: "AI-ALPHA",
            authorize_agent=lambda *_args: True,
            resolve_provider=lambda _agent: provider,
            attestation_key=b"r" * 32,
        )
        with self.assertRaisesRegex(ProviderHostError, "provider_execution_failed"):
            host.execute("token", self.request)
        result = host.execute("token", self.request)
        self.assertEqual(result["text"], "retry ok")
        self.assertEqual(calls, ["Olá, IA.", "Olá, IA."])

    def test_provider_exception_does_not_leak_internal_message(self):
        def provider(_prompt):
            raise RuntimeError("SECRET_PROVIDER_INTERNAL_DETAILS")

        host = AuthenticatedProviderHost(
            authenticate=lambda _token: "AI-ALPHA",
            authorize_agent=lambda *_args: True,
            resolve_provider=lambda _agent: provider,
            attestation_key=b"e" * 32,
        )
        with self.assertRaisesRegex(ProviderHostError, "provider_execution_failed") as error:
            host.execute("token", self.request)
        self.assertNotIn("SECRET_PROVIDER_INTERNAL_DETAILS", str(error.exception))

    def test_invalid_request_id_characters_are_rejected_before_provider(self):
        request = dict(self.request, requestId="bad id")
        with self.assertRaisesRegex(ProviderHostError, "invalid_request_id"):
            self.host.execute("good-token", request)
        self.assertEqual(self.calls, [])

    def test_oversized_prompt_is_rejected_before_provider(self):
        request = dict(self.request, prompt="x" * 5001)
        with self.assertRaisesRegex(ProviderHostError, "prompt_too_large"):
            self.host.execute("good-token", request)
        self.assertEqual(self.calls, [])

    def test_provider_response_extra_fields_fail_closed(self):
        def provider(_prompt):
            return {"text": "ok", "providerId": "local-test", "model": "fake", "extra": "nope"}

        host = AuthenticatedProviderHost(
            authenticate=lambda _token: "AI-ALPHA",
            authorize_agent=lambda *_args: True,
            resolve_provider=lambda _agent: provider,
            attestation_key=b"x" * 32,
        )
        with self.assertRaisesRegex(ProviderHostError, "invalid_provider_response") as error:
            host.execute("token", self.request)
        self.assertEqual(error.exception.status, 502)

    def test_provider_metadata_bounds_fail_closed(self):
        def provider(_prompt):
            return {"text": "ok", "providerId": "p" * 129, "model": "fake"}

        host = AuthenticatedProviderHost(
            authenticate=lambda _token: "AI-ALPHA",
            authorize_agent=lambda *_args: True,
            resolve_provider=lambda _agent: provider,
            attestation_key=b"m" * 32,
        )
        with self.assertRaisesRegex(ProviderHostError, "invalid_provider_metadata") as error:
            host.execute("token", self.request)
        self.assertEqual(error.exception.status, 502)

    def test_attestation_verification_rejects_oversized_statement_fields(self):
        result = self.host.execute("good-token", self.request)
        altered = dict(result["attestation"])
        altered["statement"] = dict(
            altered["statement"], model="m" * (self.host.MAX_MODEL_CHARS + 1))
        self.assertFalse(self.host.verify_attestation(altered, result["text"]))

    def test_attestation_verification_rejects_oversized_response(self):
        result = self.host.execute("good-token", self.request)
        self.assertFalse(
            self.host.verify_attestation(result["attestation"], "x" * 20001))

    def test_unavailable_provider_fails_closed(self):
        host = AuthenticatedProviderHost(
            authenticate=lambda _token: "AI-ALPHA",
            authorize_agent=lambda *_args: True,
            resolve_provider=lambda _agent: None,
            attestation_key=b"z" * 32,
        )
        with self.assertRaisesRegex(ProviderHostError, "provider_unavailable") as error:
            host.execute("token", self.request)
        self.assertEqual(error.exception.status, 503)

    def test_invalid_replay_cache_capacity_is_rejected(self):
        for value in (0, -1, True, 1.5, "10"):
            with self.subTest(value=value):
                with self.assertRaisesRegex(ValueError, "invalid_max_requests"):
                    AuthenticatedProviderHost(
                        authenticate=lambda _token: "AI-ALPHA",
                        authorize_agent=lambda *_args: True,
                        resolve_provider=lambda _agent: None,
                        attestation_key=b"v" * 32,
                        max_requests=value,
                    )

    def test_replay_cache_capacity_fails_closed_without_eviction(self):
        host = AuthenticatedProviderHost(
            authenticate=lambda _token: "AI-ALPHA",
            authorize_agent=lambda *_args: True,
            resolve_provider=lambda _agent: lambda _prompt: {
                "text": "ok", "providerId": "local-test", "model": "fake-v1"
            },
            attestation_key=b"w" * 32,
            max_requests=1,
        )
        host.execute("token", self.request)
        second = dict(self.request, requestId="req-002")
        with self.assertRaisesRegex(ProviderHostError, "host_capacity_reached") as error:
            host.execute("token", second)
        self.assertEqual(error.exception.status, 429)
        self.assertEqual(len(host._seen), 1)
    def test_short_attestation_key_is_rejected(self):
        with self.assertRaisesRegex(ValueError, "attestation_key_must_be_at_least_32_bytes"):
            AuthenticatedProviderHost(
                authenticate=lambda _token: "AI-ALPHA",
                authorize_agent=lambda *_args: True,
                resolve_provider=lambda _agent: None,
                attestation_key=b"short",
            )


if __name__ == "__main__":
    unittest.main()