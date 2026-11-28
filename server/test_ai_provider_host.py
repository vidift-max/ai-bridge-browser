import threading
import unittest

from server.ai_provider_host import AuthenticatedProviderHost, ProviderHostError


class AuthenticatedProviderHostTest(unittest.TestCase):
    def setUp(self):
        self.calls = []