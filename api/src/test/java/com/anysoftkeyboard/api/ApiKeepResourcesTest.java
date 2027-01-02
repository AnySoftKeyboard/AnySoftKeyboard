package com.anysoftkeyboard.api;

import android.content.res.Resources;
import androidx.test.core.app.ApplicationProvider;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Set;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.w3c.dom.Document;

@RunWith(RobolectricTestRunner.class)
public class ApiKeepResourcesTest {

  private static final String TOOLS_NS = "http://schemas.android.com/tools";

  @Test
  public void testAllApiAttrsAndVersionKeptFromResourceShrinking() throws Exception {
    final Set<String> keptEntries = parseKeepEntries();
    Assert.assertTrue(
        "Expected @integer/anysoftkeyboard_api_version_code in ask_api_keep.xml",
        keptEntries.contains("@integer/anysoftkeyboard_api_version_code"));

    final Set<String> expectedAttrs = new HashSet<>();
    for (Field field : R.attr.class.getFields()) {
      expectedAttrs.add("@attr/" + field.getName());
    }
    Assert.assertFalse("Expected API attrs to be non-empty", expectedAttrs.isEmpty());

    final Set<String> missingAttrs = new HashSet<>(expectedAttrs);
    missingAttrs.removeAll(keptEntries);
    Assert.assertTrue(
        "API attributes missing from api/src/main/res/raw/ask_api_keep.xml: " + missingAttrs,
        missingAttrs.isEmpty());

    final Set<String> unexpectedEntries = new HashSet<>(keptEntries);
    unexpectedEntries.removeAll(expectedAttrs);
    unexpectedEntries.remove("@integer/anysoftkeyboard_api_version_code");
    Assert.assertTrue(
        "Stale or unknown entries in api/src/main/res/raw/ask_api_keep.xml: " + unexpectedEntries,
        unexpectedEntries.isEmpty());
  }

  private static Set<String> parseKeepEntries() throws Exception {
    final Resources resources = ApplicationProvider.getApplicationContext().getResources();
    final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
    factory.setNamespaceAware(true);
    final Document doc;
    try (InputStream stream = resources.openRawResource(R.raw.ask_api_keep)) {
      doc = factory.newDocumentBuilder().parse(stream);
    }

    final String keepAttr = doc.getDocumentElement().getAttributeNS(TOOLS_NS, "keep");
    Assert.assertNotNull("Expected tools:keep attribute in ask_api_keep.xml", keepAttr);

    final Set<String> entries = new HashSet<>();
    for (String entry : keepAttr.split(",")) {
      final String trimmed = entry.trim();
      if (!trimmed.isEmpty()) {
        Assert.assertTrue("Duplicate entry in ask_api_keep.xml: " + trimmed, entries.add(trimmed));
      }
    }
    return entries;
  }
}
