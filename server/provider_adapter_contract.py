"""Provider adapter contract checks at the AI Bridge provider boundary.

Adapters are deliberately duck-typed so tests can use small fakes, but the
runtime validates the required callable surface before treating an adapter as
usable. No provider network call is made by this module.
"""


class ProviderPolicyDisabled(Exception):
    """Raised when adapter policy is disabled at the instant of invocation."""


REQUIRED_ADAPTER_METHODS = ("enabled", "api_calls_enabled", "respond")


def adapter_capabilities(adapter):
    """Return (valid, reason, enabled, api_calls_enabled) without execution."""
    if adapter is None:
        return False, "missing", False, False
    for name in REQUIRED_ADAPTER_METHODS:
        if not callable(getattr(adapter, name, None)):
            return False, "missing_method:" + name, False, False
    try:
        enabled = adapter.enabled()
        calls_enabled = adapter.api_calls_enabled()
    except Exception:
        return False, "status_check_failed", False, False
    if not isinstance(enabled, bool) or not isinstance(calls_enabled, bool):
        return False, "status_must_be_boolean", False, False
    return True, "ok", enabled, calls_enabled


def adapter_contract_status(adapter):
    """Backward-compatible contract-only result."""
    valid, reason, _, _ = adapter_capabilities(adapter)
    return valid, reason
