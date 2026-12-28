package com.vistatec.ocelot.config;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Rectangle;
import java.io.File;

import org.apache.commons.io.FileUtils;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class TestMainWindowConfig {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private OcelotJsonConfigService service(File file) throws Exception {
        return new OcelotJsonConfigService(new OcelotJsonConfigTransferService(file));
    }

    @Test
    public void savedInLayoutAndReadBack() throws Exception {
        File file = tmp.newFile("ocelot_cfg.json");
        FileUtils.copyURLToFile(getClass().getResource("/conf/ocelot_cfg.json"), file);

        // The default configuration has none: the window is packed.
        OcelotJsonConfigService first = service(file);
        assertNull(first.getMainWindowBounds());
        assertFalse(first.isMainWindowMaximized());

        first.saveMainWindow(new Rectangle(-8, 20, 1400, 900), true);
        String json = FileUtils.readFileToString(file, "UTF-8");
        assertTrue(json, json.replaceAll("\\s", "").contains(
                "\"mainWindow\":{\"x\":-8,\"y\":20,\"width\":1400,\"height\":900,\"maximized\":true}"));
        // Saved with the rest of the layout, which is unchanged.
        assertTrue(json, json.contains("\"showTranslations\" : true"));

        OcelotJsonConfigService next = service(file);
        assertEquals(new Rectangle(-8, 20, 1400, 900), next.getMainWindowBounds());
        assertTrue(next.isMainWindowMaximized());
    }
}
