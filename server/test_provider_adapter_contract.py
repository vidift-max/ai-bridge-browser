import unittest

from server.agent_provider_router import AgentProviderRouter


class GoodAdapter:
    def enabled(self):
        return True

    def api_calls_enabled(self):
        return True

    def respond(self, prompt):
        return {"text": prompt, "model": "test-model"}


class FlippingAdapter:
    def __init__(self):
        self.calls = 0

    def enabled(self):
        self.calls += 1
        return True

    def api_calls_enabled(self):
        self.calls += 1
        return self.calls == 2

    def respond(self, prompt):
        return {"text": prompt, "model": "test-model"}


class MissingMethodAdapter:
    def enabled(self):
        return True

    def api_calls_enabled(self):
        return True


class RaisingStatusAdapter:
    def enabled(self):
        raise RuntimeError("boom")

    def api_calls_enabled(self):
        return True

    def respond(self, prompt):
        return {"text": prompt}


class InvalidStatusAdapter:
    def enabled(self):
        return "yes"

    def api_calls_enabled(self):
        return True

    def respond(self, prompt):
        return {"text": prompt}


class ProviderAdapterContractTests(unittest.TestCase):
    def test_valid_adapter_is_ready_and_resolvable(self):
        router = AgentProviderRouter(
            {"openai": GoodAdapter()}, assignments={"AI-01": "openai"})
        item = router.readiness(("AI-01",))[0]
        self.assertEqual(item["state"], "READY")
        self.assertEqual(item["adapterContract"], "ok")
        self.assertIsNotNone(router.resolve("AI-01"))

    def test_capability_snapshot_is_not_requered_to_stay_stable_during_one_readiness_check(self):
        router = AgentProviderRouter(
            {"openai": FlippingAdapter()}, assignments={"AI-01": "openai"})
        item = router.readiness(("AI-01",))[0]
        self.assertEqual(item["state"], "READY")
        self.assertEqual(item["configured"], True)
        self.assertEqual(item["apiCallsEnabled"], True)

    def test_missing_required_method_fails_closed(self):
        router = AgentProviderRouter(
            {"openai": MissingMethodAdapter()}, assignments={"AI-01": "openai"})
        item = router.readiness(("AI-01",))[0]
        self.assertEqual(item["state"], "INVALID_ADAPTER")
        self.assertEqual(item["implementation"], "INVALID_ADAPTER")
        self.assertEqual(item["adapterContract"], "missing_method:respond")
        self.assertIsNone(router.resolve("AI-01"))

    def test_status_check_exception_fails_closed(self):
        router = AgentProviderRouter(
            {"openai": RaisingStatusAdapter()}, assignments={"AI-01": "openai"})
        item = router.readiness(("AI-01",))[0]
        self.assertEqual(item["state"], "INVALID_ADAPTER")
        self.assertEqual(item["adapterContract"], "status_check_failed")
        self.assertIsNone(router.resolve("AI-01"))

    def test_non_boolean_status_fails_closed(self):
        router = AgentProviderRouter(
            {"openai": InvalidStatusAdapter()}, assignments={"AI-01": "openai"})
        item = router.readiness(("AI-01",))[0]
        self.assertEqual(item["state"], "INVALID_ADAPTER")
        self.assertEqual(item["adapterContract"], "status_must_be_boolean")
        self.assertIsNone(router.resolve("AI-01"))

    def test_unassigned_ai_remains_explicitly_unassigned(self):
        router = AgentProviderRouter({}, assignments={})
        item = router.readiness(("AI-01",))[0]
        self.assertEqual(item["state"], "NOT_ASSIGNED")
        self.assertIsNone(router.resolve("AI-01"))


if __name__ == "__main__":
    unittest.main()
