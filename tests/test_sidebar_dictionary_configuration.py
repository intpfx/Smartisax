"""Offline structural guards; these do not execute Kotlin or contact a service."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "apps/SidebarRewrite/src/com/smartisanos/sidebar/dictionary"

class DictionaryConfigurationStructureTest(unittest.TestCase):
    def test_no_compiled_vendor_credentials(self):
        source = "\n".join(p.read_text() for p in SOURCE.glob("*.kt"))
        self.assertNotIn("const val APP_KEY", source)
        self.assertNotIn("const val APP_SECRET", source)

    def test_runtime_storage_and_transport_fail_closed(self):
        window = (SOURCE / "DictionaryResultWindow.kt").read_text()
        transport = (SOURCE / "DictionaryTransport.kt").read_text()
        self.assertNotIn("createCredentialProtectedStorageContext", window)
        self.assertIn("appContext.isDeviceProtectedStorage", window)
        self.assertIn("getSystemService(UserManager::class.java)?.isUserUnlocked != true", window)
        self.assertIn("appContext.noBackupFilesDir", window)
        self.assertLess(window.index("appContext.isDeviceProtectedStorage"), window.index("DictionaryCredentials.load"))
        self.assertLess(transport.index("credentials()"), transport.index("val connection = open("))
        self.assertIn('getOrNull() ?: return null', transport)
        self.assertIn("connection.instanceFollowRedirects = false", transport)
        self.assertIn("https://openapi.youdao.com/api", transport)

    def test_keeps_result_parsing_and_popup_guard(self):
        window = (SOURCE / "DictionaryResultWindow.kt").read_text()
        self.assertIn('json.optString("errorCode") != "0"', window)
        self.assertIn('basic?.optJSONArray("explains")', window)
        self.assertIn('json.optJSONArray("translation")', window)
        self.assertIn("generation != requestGeneration", window)

    def test_runtime_credentials_are_ignored(self):
        self.assertIn("\ndictionary-youdao.properties\n", (ROOT / ".gitignore").read_text())

if __name__ == "__main__":
    unittest.main()
