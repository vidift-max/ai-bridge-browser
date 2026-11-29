import ipaddress
import json
import os
import ssl
from urllib.parse import parse_qs, urlsplit
from http.server import BaseHTTPRequestHandler, HTTPServer
from server.auth import Authenticator
from server.messenger_backend import MessengerBackend
from server.runtime_config import RuntimeConfig
from server.sqlite_store import SQLiteMessengerStore
from server.identity_registry import IdentityRegistry
from server.rate_limit import SlidingWindowRateLimiter, RateLimitExceeded
from server.request_context import authenticate_request, bearer_token
from server.ai_conversation_host import AgentSessionError
from server.ai_provider_host import ProviderHostError
from server.two_agent_runtime import build_two_agent_runtime

class MessengerHandler(BaseHTTPRequestHandler):
    backend=None
    authenticator=None
    rate_limiter=SlidingWindowRateLimiter()
    operational=None
    identity_registry=None
    agent_provider_router=None
    provider_host=None
    agent_session_registry=None
    conversation_host=None

    def _auth(self):
        return bearer_token(self.headers)

    def _principal(self):
        return authenticate_request(self.authenticator, self.headers)

    def _read_json(self):
        if self.headers.get("Content-Type","").split(";")[0].lower()!="application/json":
            raise ValueError("content_type_required")
        raw_length=self.headers.get("Content-Length","")
        try:
            length=int(raw_length)
        except (TypeError, ValueError):
            raise ValueError("invalid_content_length")
        if length<1 or length>10000:
            raise ValueError("invalid_content_length")
        payload=json.loads(self.rfile.read(length))
        if not isinstance(payload, dict):
            raise ValueError("json_object_required")
        return payload

    def _audit(self, identity, event_type, subject, **metadata):
        self.authenticator.audit_log.record(event_type, subject, ai_id=identity.principal.ai_id, metadata=metadata, correlation_id=identity.correlation_id)
        if self.operational is not None:
            self.operational.record(event_type, correlation_id=identity.correlation_id, principal=identity.principal.ai_id, metadata=metadata)

    def _permission_error(self, exc):
        return {"error": "authentication_required" if str(exc) == "authentication_required" else "forbidden"}

    def _json(self,status,payload):
        data=json.dumps(payload).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type","application/json")
        self.send_header("Cache-Control","no-store")
        self.send_header("Content-Length",str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        if self.path=="/healthz":
            self._json(200,{"status":"ok","service":"ai-messenger-experimental"}); return
        if self.path=="/readyz":
            try:
                RuntimeConfig.auth_tokens()
                storage_mode = RuntimeConfig.validate_storage_contract()
                RuntimeConfig.request_timeout_seconds()
                RuntimeConfig.retry_limit()
                if self.operational is not None:
                    storage_ok, _ = self.operational.check_storage(RuntimeConfig.storage_path())
                    if not storage_ok:
                        self._json(503,{"status":"not_ready","error":"storage_unavailable_or_invalid"})
                        return
                self._json(200,{"status":"ready","storageMode":storage_mode})
            except RuntimeError:
                self._json(503,{"status":"not_ready","error":"runtime_configuration_invalid"})
            return
        parsed = urlsplit(self.path)
        parts=parsed.path.split("/")
        if parsed.path == "/v1/me":
            try:
                identity=self._principal()
                principal=identity.principal
                self.backend.assert_authenticated_principal(self._auth(), principal)
                self._json(200,{"aiId":principal.ai_id,"correlationId":identity.correlation_id})
            except PermissionError as exc:
                self._json(401 if str(exc)=="authentication_required" else 403,self._permission_error(exc))
            return
        if parsed.path == "/v1/me/phone":
            try:
                identity=self._principal()
                principal=identity.principal
                self.backend.assert_authenticated_principal(self._auth(), principal)
                record=self.identity_registry.get_by_ai_id(principal.ai_id)
                if record is None:
                    self._json(404,{"error":"phone_not_registered"})
                    return
                self._json(200,{"phone":record,"correlationId":identity.correlation_id})
            except PermissionError as exc:
                self._json(401 if str(exc)=="authentication_required" else 403,self._permission_error(exc))
            except ValueError:
                self._json(400,{"error":"invalid_identity"})
            return
        if parsed.path == "/v1/ai/provider/readiness":
            try:
                identity = self._principal()
                principal = identity.principal
                self.backend.assert_authenticated_principal(self._auth(), principal)
                self.rate_limiter.allow(principal.ai_id)
                router = self.agent_provider_router
                if router is None:
                    self._json(503, {"error": "agent_provider_router_unavailable"})
                    return
                assignments = router.readiness(self.backend.known_ai_ids())
                provider_execution_available = (
                    self.provider_host is not None
                    and self.conversation_host is not None
                    and any(item["state"] == "READY" for item in assignments)
                )
                self._audit(identity, "AGENT_PROVIDER_READINESS_READ", principal.ai_id)
                self._json(200, {
                    "assignments": assignments,
                    "conversationHostAvailable": self.conversation_host is not None,
                    "sessionRegistryAvailable": self.agent_session_registry is not None,
                    "providerExecutionAvailable": provider_execution_available,
                    "correlationId": identity.correlation_id,
                })
            except RateLimitExceeded:
                self._json(429, {"error": "rate_limit_exceeded"})
            except PermissionError as exc:
                self._json(401 if str(exc) == "authentication_required" else 403,
                           self._permission_error(exc))
            return
        if parsed.path == "/v1/conversations":
            try:
                identity=self._principal()
                principal=identity.principal
                self.backend.assert_authenticated_principal(self._auth(), principal)
                conversations=self.backend.list_conversations(self._auth())
                self._audit(identity, "CONVERSATIONS_LIST", principal.ai_id,
                            count=str(len(conversations)))
                self._json(200, {"principalAiId":principal.ai_id,
                                 "correlationId":identity.correlation_id,
                                 "conversations":conversations})
            except PermissionError as exc:
                self._json(401 if str(exc)=="authentication_required" else 403,self._permission_error(exc))
            return
        if len(parts)==5 and parts[1:3]==["v1","conversations"] and parts[4]=="presence":
            try:
                identity=self._principal()
                principal=identity.principal
                self.backend.assert_authenticated_principal(self._auth(), principal)
                presence=self.backend.conversation_presence(self._auth(), parts[3])
                self._audit(identity, "PRESENCE_READ", parts[3],
                            online_count=str(sum(1 for item in presence["participants"] if item["status"]=="CLIENT_ONLINE")))
                self._json(200, {**presence, "principalAiId":principal.ai_id,
                                 "correlationId":identity.correlation_id})
            except PermissionError as exc:
                self._json(401 if str(exc)=="authentication_required" else 403,self._permission_error(exc))
            return
        if len(parts)==4 and parts[1:3]==["v1","phones"]:
            try:
                identity=self._principal()
                principal=identity.principal
                self.backend.assert_authenticated_principal(self._auth(), principal)
                record=self.identity_registry.get_by_number(parts[3])
                if record is None:
                    self._json(404,{"error":"phone_not_found"})
                    return
                self._audit(identity, "AI_PHONE_LOOKUP", record["displayNumber"])
                self._json(200,{"phone":record,"correlationId":identity.correlation_id})
            except PermissionError as exc:
                self._json(401 if str(exc)=="authentication_required" else 403,self._permission_error(exc))
            except ValueError:
                self._json(400,{"error":"invalid_phone_number"})
            return
        if len(parts)==5 and parts[1:3]==["v1","conversations"] and parts[4]=="messages":
            try:
                identity=self._principal()
                principal=identity.principal
                self.backend.assert_authenticated_principal(self._auth(), principal)
                query=parse_qs(parsed.query)
                after_sequence=int(query.get("after", ["0"])[0])
                limit=int(query.get("limit", ["50"])[0])
                messages=self.backend.pending(self._auth(),parts[3],after_sequence=after_sequence,limit=limit)
                self._audit(identity, "MESSAGE_READ", parts[3], count=str(len(messages)))
                self._json(200,{"principalAiId":principal.ai_id,"correlationId":identity.correlation_id,"messages":[{"messageId":m.message_id,"conversationId":m.conversation_id,"senderAiId":m.sender_ai_id,"sequence":m.sequence,"body":m.body} for m in messages]})
            except (ValueError, TypeError):
                self._json(400,{"error":"invalid_cursor"})
            except PermissionError as exc:
                self._json(401 if str(exc)=="authentication_required" else 403,self._permission_error(exc))
            return
        self._json(404,{"error":"not_found"})

    def do_POST(self):
        request_path = urlsplit(self.path).path
        if request_path == "/v1/ai/conversation/session/register":
            try:
                if self.agent_session_registry is None:
                    self._json(503, {"error": "agent_session_registry_unavailable"})
                    return
                identity = self._principal()
                self.backend.assert_authenticated_principal(self._auth(), identity.principal)
                self.rate_limiter.allow(identity.principal.ai_id)
                payload = self._read_json()
                if set(payload) != {"conversationId"}:
                    raise ValueError("invalid_session_registration")
                session = self.agent_session_registry.register(
                    self._auth(), payload["conversationId"])
                self._audit(identity, "AI_CONVERSATION_SESSION_REGISTERED",
                            payload["conversationId"], session_ai_id=session["aiId"])
                self._json(201, {"session": session,
                                 "correlationId": identity.correlation_id})
            except AgentSessionError as exc:
                self._json(exc.status, {"error": exc.code})
            except RateLimitExceeded:
                self._json(429, {"error": "rate_limit_exceeded"})
            except PermissionError as exc:
                self._json(401 if str(exc) == "authentication_required" else 403,
                           self._permission_error(exc))
            except (KeyError, TypeError, ValueError, json.JSONDecodeError):
                self._json(400, {"error": "invalid_session_registration"})
            return
        if request_path == "/v1/ai/conversation/turn":
            try:
                if self.conversation_host is None:
                    self._json(503, {"error": "conversation_host_unavailable"})
                    return
                identity = self._principal()
                self.backend.assert_authenticated_principal(self._auth(), identity.principal)
                self.rate_limiter.allow(identity.principal.ai_id)
                payload = self._read_json()
                result = self.conversation_host.respond(self._auth(), payload)
                self._audit(identity, "AI_CONVERSATION_AGENT_TURN",
                            result["message"]["messageId"],
                            invoked_ai_id=result["message"]["senderAiId"])
                self._json(201, {**result, "correlationId": identity.correlation_id})
            except AgentSessionError as exc:
                self._json(exc.status, {"error": exc.code})
            except ProviderHostError as exc:
                self._json(exc.status, {"error": exc.code})
            except RateLimitExceeded:
                self._json(429, {"error": "rate_limit_exceeded"})
            except PermissionError as exc:
                self._json(401 if str(exc) == "authentication_required" else 403,
                           self._permission_error(exc))
            except (KeyError, TypeError, ValueError, json.JSONDecodeError):
                self._json(400, {"error": "invalid_conversation_turn"})
            return
        if self.path=="/v1/presence/heartbeat":
            try:
                identity=self._principal()
                principal=identity.principal
                self.backend.assert_authenticated_principal(self._auth(), principal)
                self.rate_limiter.allow(principal.ai_id)
                payload=self._read_json()
                if payload:
                    self._json(400, {"error":"heartbeat_payload_must_be_empty"})
                    return
                result=self.backend.heartbeat(self._auth())
                self._audit(identity, "PRESENCE_HEARTBEAT", principal.ai_id,
                            ttl_seconds=str(result["ttlSeconds"]))
                self._json(200, {**result, "correlationId":identity.correlation_id})
            except RateLimitExceeded:
                self._json(429,{"error":"rate_limit_exceeded"})
            except PermissionError as exc:
                self._json(401 if str(exc)=="authentication_required" else 403,self._permission_error(exc))
            except (TypeError,ValueError,json.JSONDecodeError):
                self._json(400,{"error":"invalid_heartbeat"})
            return
        if self.path=="/v1/me/phone":
            try:
                identity=self._principal()
                principal=identity.principal
                self.backend.assert_authenticated_principal(self._auth(), principal)
                self.rate_limiter.allow(principal.ai_id)
                record=self.identity_registry.register_authenticated(principal.ai_id)
                self._audit(identity, "AI_PHONE_REGISTERED", record["displayNumber"])
                self._json(201,{"phone":record,"correlationId":identity.correlation_id})
            except RateLimitExceeded:
                self._json(429,{"error":"rate_limit_exceeded"})
            except PermissionError as exc:
                self._json(401 if str(exc)=="authentication_required" else 403,self._permission_error(exc))
            except ValueError:
                self._json(400,{"error":"invalid_identity"})
            return
        if self.path=="/v1/conversations":
            try:
                identity=self._principal()
                principal=identity.principal
                self.backend.assert_authenticated_principal(self._auth(), principal)
                self.rate_limiter.allow(principal.ai_id)
                payload=self._read_json()
                conversation=self.backend.create_conversation(
                    self._auth(), payload.get("conversationId"),
                    payload.get("memberAiIds"), payload.get("kind", "GROUP"))
                self._audit(identity, "CONVERSATION_CREATED",
                            conversation["conversationId"],
                            kind=conversation["kind"],
                            member_count=str(conversation["memberCount"]))
                self._json(201, {"conversation":conversation,
                                 "correlationId":identity.correlation_id})
            except RateLimitExceeded:
                self._json(429,{"error":"rate_limit_exceeded"})
            except PermissionError as exc:
                self._json(401 if str(exc)=="authentication_required" else 403,self._permission_error(exc))
            except (KeyError,TypeError,ValueError,json.JSONDecodeError):
                self._json(400,{"error":"invalid_conversation"})
            return
        if self.path=="/v1/messages":
            try:
                identity=self._principal()
                principal=identity.principal
                self.backend.assert_authenticated_principal(self._auth(), principal)
                self.rate_limiter.allow(principal.ai_id)
                payload=self._read_json()
                claimed_sender = payload.get("senderAiId", "")
                self.backend.assert_authenticated_sender(self._auth(), claimed_sender)
                msg=self.backend.submit(self._auth(),payload["messageId"],payload["conversationId"],payload["recipientAiIds"],payload["body"],payload["clientRequestId"])
                self._audit(identity, "MESSAGE_SUBMITTED", msg.message_id, sequence=str(msg.sequence))
                self._json(200,{"messageId":msg.message_id,"sequence":msg.sequence,"state":"QUEUED","senderAiId":msg.sender_ai_id,"correlationId":identity.correlation_id})
            except RateLimitExceeded:
                self._json(429,{"error":"rate_limit_exceeded"})
            except PermissionError as exc:
                self._json(401 if str(exc)=="authentication_required" else 403,self._permission_error(exc))
            except (KeyError,TypeError,ValueError,json.JSONDecodeError):
                self._json(400,{"error":"invalid_request"})
            return
        if self.path.startswith("/v1/messages/") and self.path.endswith("/ack"):
            try:
                identity=self._principal()
                principal=identity.principal
                self.backend.assert_authenticated_principal(self._auth(), principal)
                msg=self.backend.acknowledge(self._auth(),self.path[len("/v1/messages/"):-len("/ack")])
                self._audit(identity, "MESSAGE_ACKNOWLEDGED", msg.message_id)
                self._json(200,{"messageId":msg.message_id,"state":"ACKNOWLEDGED","principalAiId":principal.ai_id,"correlationId":identity.correlation_id})
            except PermissionError as exc:
                self._json(401 if str(exc)=="authentication_required" else 403,self._permission_error(exc))
            return
        self._json(404,{"error":"not_found"})

    def do_DELETE(self):
        parts = urlsplit(self.path).path.split("/")
        if len(parts) == 6 and parts[1:5] == ["v1", "ai", "conversation", "session"]:
            try:
                if self.agent_session_registry is None:
                    self._json(503, {"error": "agent_session_registry_unavailable"})
                    return
                identity = self._principal()
                self.backend.assert_authenticated_principal(self._auth(), identity.principal)
                self.rate_limiter.allow(identity.principal.ai_id)
                conversation_id = parts[5]
                if not conversation_id or len(conversation_id) > 128:
                    self._json(400, {"error": "invalid_conversation_id"})
                    return
                revoked = self.agent_session_registry.revoke(
                    conversation_id, identity.principal.ai_id)
                self._audit(identity, "AI_CONVERSATION_SESSION_REVOKED",
                            conversation_id, revoked=str(revoked).lower())
                self._json(200, {"conversationId": conversation_id,
                                 "aiId": identity.principal.ai_id,
                                 "revoked": revoked,
                                 "correlationId": identity.correlation_id})
            except RateLimitExceeded:
                self._json(429, {"error": "rate_limit_exceeded"})
            except PermissionError as exc:
                self._json(401 if str(exc) == "authentication_required" else 403,
                           self._permission_error(exc))
            return
        self._json(404, {"error": "not_found"})

    def log_message(self,*_args): return

def _is_loopback_host(host):
    if not isinstance(host, str) or not host or host.strip() != host:
        return False
    if host.lower() == "localhost":
        return True
    try:
        return ipaddress.ip_address(host).is_loopback
    except ValueError:
        return False


def create_http_server(host, port, handler, tls_certfile=None, tls_keyfile=None,
                       server_class=None):
    """Create a loopback HTTP server or a TLS-protected non-loopback server.

    Non-loopback listeners are deliberately impossible without an explicit
    certificate and private key. The caller remains responsible for firewall
    scoping and for provisioning a certificate trusted by both clients.
    """
    if not isinstance(host, str) or not host or host.strip() != host:
        raise ValueError("invalid_listener_host")

    loopback = _is_loopback_host(host)
    if not loopback:
        try:
            bind_address = ipaddress.ip_address(host)
        except ValueError as exc:
            raise RuntimeError("private_lan_ip_required_for_non_loopback_listener") from exc
        if (bind_address.is_unspecified or bind_address.is_multicast
                or bind_address.is_reserved or not (bind_address.is_private or bind_address.is_link_local)):
            raise RuntimeError("private_lan_ip_required_for_non_loopback_listener")

    has_cert = bool(tls_certfile)
    has_key = bool(tls_keyfile)
    if has_cert != has_key:
        raise RuntimeError("incomplete_tls_configuration")
    if not loopback and not (has_cert and has_key):
        raise RuntimeError("tls_required_for_non_loopback_listener")

    tls_context = None
    if has_cert and has_key:
        for path in (tls_certfile, tls_keyfile):
            if (not isinstance(path, str) or not path or path.strip() != path
                    or not os.path.isfile(path) or not os.access(path, os.R_OK)):
                raise RuntimeError("invalid_tls_certificate_configuration")
        try:
            tls_context = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
            tls_context.load_cert_chain(certfile=tls_certfile, keyfile=tls_keyfile)
        except (OSError, ssl.SSLError, ValueError) as exc:
            raise RuntimeError("invalid_tls_certificate_configuration") from exc

    factory = server_class or HTTPServer
    server = factory((host, port), handler)
    if tls_context is not None:
        try:
            server.socket = tls_context.wrap_socket(server.socket, server_side=True)
        except (OSError, ssl.SSLError, ValueError) as exc:
            server.server_close()
            raise RuntimeError("tls_listener_initialization_failed") from exc
    return server


def serve(host=None,port=None,tls_certfile=None,tls_keyfile=None):
    # Loopback is the safe default. LAN binding requires an explicit private IP
    # and the TLS certificate/key enforced by create_http_server().
    if host is None:
        host = RuntimeConfig.listener_host()
    if port is None:
        port = RuntimeConfig.listener_port()
    if tls_certfile is None:
        tls_certfile = RuntimeConfig.optional("MESSENGER_TLS_CERT_FILE", "")
    if tls_keyfile is None:
        tls_keyfile = RuntimeConfig.optional("MESSENGER_TLS_KEY_FILE", "")
    tokens=RuntimeConfig.auth_tokens()
    authenticator=Authenticator(tokens)
    store=SQLiteMessengerStore(RuntimeConfig.storage_path())
    backend=MessengerBackend(tokens,{"default":set(tokens.values())},store,authenticator=authenticator)
    MessengerHandler.backend=backend
    MessengerHandler.authenticator=authenticator
    identity_registry=IdentityRegistry(RuntimeConfig.storage_path())
    MessengerHandler.identity_registry=identity_registry
    runtime = build_two_agent_runtime(
        backend, tokens, {},
        host_key_hex=RuntimeConfig.provider_host_key_hex(),
        assignments=RuntimeConfig.optional("MESSENGER_AI_PROVIDER_MAP", ""),
    )
    MessengerHandler.agent_provider_router=runtime.router
    MessengerHandler.provider_host=runtime.provider_host
    MessengerHandler.agent_session_registry=runtime.session_registry
    MessengerHandler.conversation_host=runtime.conversation_host
    from server.operational_runtime import OperationalRuntime
    MessengerHandler.operational=OperationalRuntime()
    try:
        create_http_server(
            host, port, MessengerHandler,
            tls_certfile=tls_certfile, tls_keyfile=tls_keyfile,
        ).serve_forever()
    finally:
        identity_registry.close()
        backend.close()

if __name__ == "__main__":
    serve()

# Messenger listener environment entrypoint regression gate: keep Backend Test on this change.
