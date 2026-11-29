import http.client
import json
import ssl
import tempfile
import threading
import unittest
from pathlib import Path
from unittest.mock import patch
from http.server import HTTPServer

from server.auth import Authenticator
from server.http_server import MessengerHandler, create_http_server
from server.messenger_backend import MessengerBackend
from server.sqlite_store import SQLiteMessengerStore
from server.two_agent_runtime import build_two_agent_runtime


class FakeAdapter:
    def __init__(self, provider_id):
        self.provider_id = provider_id
        self.calls = []

    def enabled(self):
        return True

    def api_calls_enabled(self):
        return True

    def respond(self, prompt):
        self.calls.append(prompt)
        return {"text": self.provider_id + " response: " + prompt,
                "providerId": self.provider_id, "model": self.provider_id + "-test"}


class AiRuntimeHttpTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.tokens = {"token-a": "AI-01", "token-b": "AI-02"}
        cls.auth = Authenticator(cls.tokens)
        cls.backend = MessengerBackend(
            cls.tokens, {}, SQLiteMessengerStore(":memory:"), authenticator=cls.auth)
        cls.backend.create_conversation(
            "token-a", "private-01-02", ["AI-01", "AI-02"], "PRIVATE")
        cls.backend.create_conversation(
            "token-a", "group-01-02", ["AI-01", "AI-02"], "GROUP")
        cls.ai01 = FakeAdapter("openai")
        cls.ai02 = FakeAdapter("anthropic")
        runtime = build_two_agent_runtime(
            cls.backend, cls.tokens,
            {"openai": cls.ai01, "anthropic": cls.ai02},
            host_key_hex="cd" * 32,
            assignments={"AI-01": "openai", "AI-02": "anthropic"})
        MessengerHandler.backend = cls.backend
        MessengerHandler.authenticator = cls.auth
        MessengerHandler.agent_provider_router = runtime.router
        MessengerHandler.provider_host = runtime.provider_host
        MessengerHandler.agent_session_registry = runtime.session_registry
        MessengerHandler.conversation_host = runtime.conversation_host
        MessengerHandler.operational = None
        MessengerHandler.rate_limiter = __import__(
            "server.rate_limit", fromlist=["SlidingWindowRateLimiter"]
        ).SlidingWindowRateLimiter()
        cls.server = HTTPServer(("127.0.0.1", 0), MessengerHandler)
        cls.port = cls.server.server_address[1]
        cls.thread = threading.Thread(target=cls.server.serve_forever, daemon=True)
        cls.thread.start()

    @classmethod
    def tearDownClass(cls):
        cls.server.shutdown()
        cls.server.server_close()
        cls.thread.join(timeout=2)
        cls.backend.close()

    def request(self, method, path, token=None, payload=None):
        connection = http.client.HTTPConnection("127.0.0.1", self.port, timeout=3)
        headers = {}
        body = None
        if token:
            headers["Authorization"] = "Bearer " + token
        if payload is not None:
            headers["Content-Type"] = "application/json"
            body = json.dumps(payload)
        connection.request(method, path, body=body, headers=headers)
        response = connection.getresponse()
        data = json.loads(response.read().decode("utf-8"))
        status = response.status
        connection.close()
        return status, data

    def test_registration_requires_authentication(self):
        status, body = self.request(
            "POST", "/v1/ai/conversation/session/register",
            payload={"conversationId": "private-01-02"})
        self.assertEqual(status, 401)
        self.assertEqual(body["error"], "authentication_required")

    def test_each_ai_registers_its_own_private_room_session(self):
        status_a, session_a = self.request(
            "POST", "/v1/ai/conversation/session/register", "token-a",
            {"conversationId": "private-01-02"})
        status_b, session_b = self.request(
            "POST", "/v1/ai/conversation/session/register", "token-b",
            {"conversationId": "private-01-02"})
        self.assertEqual(status_a, 201)
        self.assertEqual(status_b, 201)
        self.assertEqual(session_a["session"]["aiId"], "AI-01")
        self.assertEqual(session_b["session"]["aiId"], "AI-02")

    def test_group_room_cannot_register_provider_session(self):
        status, body = self.request(
            "POST", "/v1/ai/conversation/session/register", "token-a",
            {"conversationId": "group-01-02"})
        self.assertEqual(status, 403)
        self.assertEqual(body["error"], "private_two_member_room_required")

    def test_two_ai_turns_are_authenticated_and_attested(self):
        for token in ("token-a", "token-b"):
            status, _ = self.request(
                "POST", "/v1/ai/conversation/session/register", token,
                {"conversationId": "private-01-02"})
            self.assertEqual(status, 201)
        status_one, first = self.request(
            "POST", "/v1/ai/conversation/turn", "token-a",
            {"conversationId": "private-01-02", "agentId": "AI-02",
             "requestId": "http-turn-1", "prompt": "Olá, AI-02."})
        self.assertEqual(status_one, 201)
        self.assertEqual(first["message"]["senderAiId"], "AI-02")
        self.assertEqual(first["attestation"]["algorithm"], "HMAC-SHA256")
        status_two, second = self.request(
            "POST", "/v1/ai/conversation/turn", "token-b",
            {"conversationId": "private-01-02", "agentId": "AI-01",
             "requestId": "http-turn-2", "prompt": first["message"]["body"]})
        self.assertEqual(status_two, 201)
        self.assertEqual(second["message"]["senderAiId"], "AI-01")
        self.assertEqual(self.ai02.calls[-1], "Olá, AI-02.")
        self.assertEqual(self.ai01.calls[-1], first["message"]["body"])

    def test_duplicate_ai_turn_is_idempotent_end_to_end(self):
        for token in ("token-a", "token-b"):
            status, _ = self.request(
                "POST", "/v1/ai/conversation/session/register", token,
                {"conversationId": "private-01-02"})
            self.assertEqual(status, 201)
        payload = {
            "conversationId": "private-01-02",
            "agentId": "AI-02",
            "requestId": "http-idempotent-1",
            "prompt": "uma pergunta idempotente",
        }
        status_one, first = self.request(
            "POST", "/v1/ai/conversation/turn", "token-a", payload)
        status_two, second = self.request(
            "POST", "/v1/ai/conversation/turn", "token-a", payload)
        self.assertEqual(status_one, 201)
        self.assertEqual(status_two, 201)
        self.assertEqual(second["message"], first["message"])
        self.assertEqual(second["attestation"], first["attestation"])
        self.assertNotEqual(second["correlationId"], first["correlationId"])
        self.assertEqual(
            self.ai02.calls.count("uma pergunta idempotente"), 1)

    def test_malformed_turn_payload_returns_400_not_server_error(self):
        status, body = self.request(
            "POST", "/v1/ai/conversation/turn", "token-a",
            {"conversationId": ["private-01-02"], "agentId": "AI-02",
             "requestId": "malformed-http", "prompt": "hello"})
        self.assertEqual(status, 400)
        self.assertEqual(body["error"], "invalid_conversation_turn")

    def test_session_revocation_requires_authentication(self):
        status, body = self.request(
            "DELETE", "/v1/ai/conversation/session/private-01-02")
        self.assertEqual(status, 401)
        self.assertEqual(body["error"], "authentication_required")

    def test_ai_can_revoke_only_its_own_registered_session(self):
        for token in ("token-a", "token-b"):
            status, _ = self.request(
                "POST", "/v1/ai/conversation/session/register", token,
                {"conversationId": "private-01-02"})
            self.assertEqual(status, 201)
        status, body = self.request(
            "DELETE", "/v1/ai/conversation/session/private-01-02", "token-a")
        self.assertEqual(status, 200)
        self.assertEqual(body["aiId"], "AI-01")
        self.assertTrue(body["revoked"])
        status_again, body_again = self.request(
            "DELETE", "/v1/ai/conversation/session/private-01-02", "token-a")
        self.assertEqual(status_again, 200)
        self.assertFalse(body_again["revoked"])
        status_turn, turn_body = self.request(
            "POST", "/v1/ai/conversation/turn", "token-b",
            {"conversationId": "private-01-02", "agentId": "AI-01",
             "requestId": "revoked-session-turn", "prompt": "must not execute"})
        self.assertEqual(status_turn, 409)
        self.assertEqual(turn_body["error"], "agent_session_not_registered")

    def test_readiness_endpoint_exposes_provider_execution_gate(self):
        original = MessengerHandler.provider_host
        try:
            MessengerHandler.provider_host = None
            status, body = self.request(
                "GET", "/v1/ai/provider/readiness", "token-a")
            self.assertEqual(status, 200)
            self.assertTrue(body["conversationHostAvailable"])
            self.assertFalse(body["providerExecutionAvailable"])
        finally:
            MessengerHandler.provider_host = original

    def test_readiness_lists_known_ai_without_provider_assignment(self):
        from server.agent_provider_router import AgentProviderRouter

        original = MessengerHandler.agent_provider_router
        try:
            MessengerHandler.agent_provider_router = AgentProviderRouter(
                {"openai": self.ai01}, assignments={"AI-01": "openai"})
            status, body = self.request(
                "GET", "/v1/ai/provider/readiness", "token-a")
            self.assertEqual(status, 200)
            self.assertEqual(
                [item["aiId"] for item in body["assignments"]],
                ["AI-01", "AI-02"])
            self.assertEqual(body["assignments"][1]["state"], "NOT_ASSIGNED")
        finally:
            MessengerHandler.agent_provider_router = original

    def test_readiness_endpoint_reports_logical_runtime_only(self):
        status, body = self.request("GET", "/v1/ai/provider/readiness", "token-a")
        self.assertEqual(status, 200)
        self.assertTrue(body["conversationHostAvailable"])
        self.assertTrue(body["sessionRegistryAvailable"])
        self.assertTrue(body["providerExecutionAvailable"])
        self.assertEqual(len(body["assignments"]), 2)

    def test_readiness_does_not_claim_execution_without_usable_adapter(self):
        from server.agent_provider_router import AgentProviderRouter

        original = MessengerHandler.agent_provider_router
        try:
            MessengerHandler.agent_provider_router = AgentProviderRouter(
                {}, assignments={"AI-01": "openai", "AI-02": "anthropic"})
            status, body = self.request(
                "GET", "/v1/ai/provider/readiness", "token-a")
            self.assertEqual(status, 200)
            self.assertTrue(body["conversationHostAvailable"])
            self.assertTrue(body["sessionRegistryAvailable"])
            self.assertFalse(body["providerExecutionAvailable"])
            self.assertEqual(
                [item["state"] for item in body["assignments"]],
                ["NOT_IMPLEMENTED", "NOT_IMPLEMENTED"])
        finally:
            MessengerHandler.agent_provider_router = original



class FakeServer:
    def __init__(self, address, handler):
        self.address = address
        self.handler = handler
        self.socket = object()
        self.initial_socket = self.socket
        self.closed = False

    def server_close(self):
        self.closed = True


class SecureListenerTests(unittest.TestCase):
    def test_loopback_listener_keeps_plain_http_available_by_default(self):
        server = create_http_server("127.0.0.1", 0, MessengerHandler,
                                    server_class=FakeServer)
        self.assertEqual(server.address, ("127.0.0.1", 0))
        self.assertFalse(server.closed)

    def test_non_loopback_listener_is_rejected_without_tls(self):
        with self.assertRaisesRegex(
                RuntimeError, "tls_required_for_non_loopback_listener"):
            create_http_server("192.168.1.20", 8080, MessengerHandler,
                               server_class=FakeServer)

    def test_wildcard_listener_is_rejected_without_tls(self):
        with self.assertRaisesRegex(
                RuntimeError, "private_lan_ip_required_for_non_loopback_listener"):
            create_http_server("0.0.0.0", 8080, MessengerHandler,
                               server_class=FakeServer)

    def test_wildcard_listener_is_rejected_even_with_tls_material(self):
        with tempfile.TemporaryDirectory() as directory:
            cert = Path(directory) / "server.crt"
            key = Path(directory) / "server.key"
            cert.write_text("test certificate")
            key.write_text("test private key")
            with self.assertRaisesRegex(
                    RuntimeError, "private_lan_ip_required_for_non_loopback_listener"):
                create_http_server(
                    "0.0.0.0", 8080, MessengerHandler,
                    tls_certfile=str(cert), tls_keyfile=str(key),
                    server_class=FakeServer)

    def test_public_ip_listener_is_rejected_even_with_tls_material(self):
        with tempfile.TemporaryDirectory() as directory:
            cert = Path(directory) / "server.crt"
            key = Path(directory) / "server.key"
            cert.write_text("test certificate")
            key.write_text("test private key")
            with self.assertRaisesRegex(
                    RuntimeError, "private_lan_ip_required_for_non_loopback_listener"):
                create_http_server(
                    "8.8.8.8", 8080, MessengerHandler,
                    tls_certfile=str(cert), tls_keyfile=str(key),
                    server_class=FakeServer)

    def test_partial_tls_configuration_is_rejected_even_on_loopback(self):
        with self.assertRaisesRegex(RuntimeError, "incomplete_tls_configuration"):
            create_http_server("127.0.0.1", 8080, MessengerHandler,
                               tls_certfile="/tmp/cert.pem",
                               server_class=FakeServer)

    def test_non_loopback_tls_listener_loads_certificate_and_wraps_socket(self):
        context = __import__("unittest.mock", fromlist=["Mock"]).Mock()
        context.wrap_socket.return_value = "tls-socket"
        with tempfile.TemporaryDirectory() as directory:
            cert = Path(directory) / "server.crt"
            key = Path(directory) / "server.key"
            cert.write_text("test certificate")
            key.write_text("test private key")
            with patch("server.http_server.ssl.SSLContext", return_value=context):
                server = create_http_server(
                    "192.168.1.20", 8080, MessengerHandler,
                    tls_certfile=str(cert), tls_keyfile=str(key),
                    server_class=FakeServer)
        context.load_cert_chain.assert_called_once_with(
            certfile=str(cert), keyfile=str(key))
        context.wrap_socket.assert_called_once_with(server.initial_socket, server_side=True)
        self.assertEqual(server.socket, "tls-socket")

    def test_invalid_certificate_chain_fails_closed(self):
        context = __import__("unittest.mock", fromlist=["Mock"]).Mock()
        context.load_cert_chain.side_effect = ssl.SSLError("invalid test certificate")
        with tempfile.TemporaryDirectory() as directory:
            cert = Path(directory) / "server.crt"
            key = Path(directory) / "server.key"
            cert.write_text("not a certificate")
            key.write_text("not a key")
            with patch("server.http_server.ssl.SSLContext", return_value=context):
                with self.assertRaisesRegex(
                        RuntimeError, "invalid_tls_certificate_configuration"):
                    create_http_server(
                        "192.168.1.20", 8080, MessengerHandler,
                        tls_certfile=str(cert), tls_keyfile=str(key),
                        server_class=FakeServer)

    def test_missing_tls_file_fails_before_server_creation(self):
        with self.assertRaisesRegex(
                RuntimeError, "invalid_tls_certificate_configuration"):
            create_http_server(
                "192.168.1.20", 8080, MessengerHandler,
                tls_certfile="/no/such/certificate.pem",
                tls_keyfile="/no/such/private-key.pem",
                server_class=FakeServer)


if __name__ == "__main__":
    unittest.main()
