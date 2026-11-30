package com.vidiftmax.tabletremotecontrol;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** Guards the fail-closed launcher boundary against accidental manifest regressions. */
public final class AndroidManifestSafetyTest {
    private static final String ANDROID_NS = "http://schemas.android.com/apk/res/android";

    @Test
    public void readinessActivityIsOnlyExportedLauncher() throws Exception {
        File manifest = new File("src/main/AndroidManifest.xml");
        assertTrue("Manifest must be present from the tablet module test working directory",
                manifest.isFile());

        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        Document document = factory.newDocumentBuilder().parse(manifest);
        NodeList activities = document.getElementsByTagName("activity");

        Element readiness = null;
        Element legacyMain = null;
        int launcherCount = 0;
        for (int i = 0; i < activities.getLength(); i++) {
            Element activity = (Element) activities.item(i);
            String name = activity.getAttributeNS(ANDROID_NS, "name");
            if (".LocalControlReadinessActivity".equals(name)) readiness = activity;
            if (".MainActivity".equals(name)) legacyMain = activity;
            NodeList filters = activity.getElementsByTagName("intent-filter");
            for (int j = 0; j < filters.getLength(); j++) {
                Element filter = (Element) filters.item(j);
                boolean hasMain = filter.getElementsByTagName("action").getLength() > 0
                        && containsAndroidName(filter, "action", "android.intent.action.MAIN");
                boolean hasLauncher = containsAndroidName(
                        filter, "category", "android.intent.category.LAUNCHER");
                if (hasMain && hasLauncher) launcherCount++;
            }
        }

        assertTrue("Readiness activity must exist", readiness != null);
        assertEquals("true", readiness.getAttributeNS(ANDROID_NS, "exported"));
        assertTrue("Legacy owner console must remain declared", legacyMain != null);
        assertEquals("false", legacyMain.getAttributeNS(ANDROID_NS, "exported"));
        assertFalse("Legacy owner console must not be launcher",
                containsAndroidName(legacyMain, "action", "android.intent.action.MAIN"));
        assertEquals("Exactly one launcher activity is expected", 1, launcherCount);
        assertTrue("Readiness activity must own the launcher intent",
                containsAndroidName(readiness, "action", "android.intent.action.MAIN")
                && containsAndroidName(readiness, "category", "android.intent.category.LAUNCHER"));
    }

    private static boolean containsAndroidName(Element parent, String tag, String expected) {
        NodeList nodes = parent.getElementsByTagName(tag);
        for (int i = 0; i < nodes.getLength(); i++) {
            Element node = (Element) nodes.item(i);
            if (expected.equals(node.getAttributeNS(ANDROID_NS, "name"))) return true;
        }
        return false;
    }
}
