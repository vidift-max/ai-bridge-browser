"""Explicit server-side provider assignment and readiness for Messenger AI identities."""
import json
import os

from server.provider_adapter_contract import ProviderPolicyDisabled, adapter_capabilities


class AgentProviderRouter:
    ALLOWED_PROVIDERS = {"openai", "anthropic", "google_gemini"}

    @staticmethod
    def _reject_duplicate_pairs(pairs):
        result = {}
        for key, value in pairs:
            if key in result:
                raise ValueError("invalid_runtime_config:MESSENGER_AI_PROVIDER_MAP")
            result[key] = value
        return result

    def __init__(self, adapters, assignments=None):
        self._adapters = dict(adapters)
        raw = os.environ.get("MESSENGER_AI_PROVIDER_MAP", "") if assignments is None else assignments
        if isinstance(raw, str):
            try:
                raw = (json.loads(raw, object_pairs_hook=self._reject_duplicate_pairs)
                       if raw.strip() else {})
            except (TypeError, ValueError) as exc:
                raise ValueError("invalid_runtime_config:MESSENGER_AI_PROVIDER_MAP") from exc
        if not isinstance(raw, dict):
            raise ValueError("invalid_runtime_config:MESSENGER_AI_PROVIDER_MAP")
        for ai_id, provider_id in raw.items():
            if (not isinstance(ai_id, str) or not ai_id.startswith("AI-")
                    or len(ai_id) > 66 or not isinstance(provider_id, str)
                    or provider_id not in self.ALLOWED_PROVIDERS):
                raise ValueError("invalid_runtime_config:MESSENGER_AI_PROVIDER_MAP")
        self._assignments = dict(raw)

    def assigned_ai_ids(self):
        return tuple(sorted(self._assignments))

    def assignment(self, ai_id):
        return self._assignments.get(ai_id)

    def _usable_adapter(self, provider_id):
        adapter = self._adapters.get(provider_id)
        valid, _, enabled, calls_enabled = adapter_capabilities(adapter)
        if not valid or not enabled or not calls_enabled:
            return None
        return adapter

    def resolve(self, ai_id):
        provider_id = self.assignment(ai_id)
        if provider_id is None:
            return None
        adapter = self._usable_adapter(provider_id)
        if adapter is None:
            return None

        def invoke(prompt):
            valid, _, enabled, calls_enabled = adapter_capabilities(adapter)
            if not valid or not enabled or not calls_enabled:
                raise ProviderPolicyDisabled("provider_disabled_by_policy")
            result = adapter.respond(prompt)
            return {
                "text": result.get("text", ""),
                "providerId": provider_id,
                "model": result.get("model") or getattr(adapter, "model", provider_id),
            }
        return invoke

    def readiness(self, ai_ids):
        result = []
        for ai_id in ai_ids:
            provider_id = self.assignment(ai_id)
            adapter = self._adapters.get(provider_id) if provider_id else None
            contract_valid, contract_reason, configured, enabled = adapter_capabilities(adapter)
            if provider_id is None:
                implementation = "NOT_ASSIGNED"
                state = "NOT_ASSIGNED"
                configured = False
                enabled = False
            elif adapter is None:
                implementation = "NOT_IMPLEMENTED"
                state = "NOT_IMPLEMENTED"
                configured = False
                enabled = False
            elif not contract_valid:
                implementation = "INVALID_ADAPTER"
                state = "INVALID_ADAPTER"
                configured = False
                enabled = False
            else:
                implementation = "AVAILABLE"
                state = "READY" if enabled else (
                    "DISABLED_BY_POLICY" if configured else "NOT_CONFIGURED")
            result.append({
                "aiId": ai_id,
                "providerId": provider_id,
                "implementation": implementation,
                "configured": configured,
                "apiCallsEnabled": enabled,
                "state": state,
                "adapterContract": contract_reason,
            })
        return result
