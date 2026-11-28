"""Provider adapter contract checks at the AI Bridge provider boundary.

Adapters are deliberately duck-typed so tests can use small fakes, but the
runtime validates the required callable surface before treating an adapter as
usable. No provider network call is made by this module.
"""


REQUIRED_ADAPTER_METHODS = ("enabled", "api_calls_enabled", "respond")


def adapter_contract_status(adapter):
    """Return (valid, reason) without invoking provider execution."""
    if adapter is None:
        return False, "missing"
    for name in REQUIRED_ADAPTER_METHODS:
        if not callable(getattr(adapter, name, None)):
            return False, "missing_method:" + name
    try:
        enabled = adapter.enabled()
        calls_enabled = adapter.api_calls_enabled()
    except Exception:
        return False, "status_check_failed"
    if not isinstance(enabled, bool) or not isinstance(calls_enabled, bool):
        return False, "status_must_be_boolean"
    return True, "ok"
