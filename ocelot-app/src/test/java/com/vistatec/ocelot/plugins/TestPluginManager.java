/*
 * Copyright (C) 2013, VistaTEC or third-party contributors as indicated
 * by the @author tags or express copyright attribution statements applied by
 * the authors. All third-party contributions are distributed under license by
 * VistaTEC.
 *
 * This file is part of Ocelot.
 *
 * Ocelot is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Ocelot is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program. If not, write to:
 *
 *     Free Software Foundation, Inc.
 *     51 Franklin Street, Fifth Floor
 *     Boston, MA 02110-1301
 *     USA
 *
 * Also, see the full LGPL text here: <http://www.gnu.org/copyleft/lesser.html>
 */
package com.vistatec.ocelot.plugins;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.slf4j.LoggerFactory;

import com.google.common.eventbus.EventBus;
import com.vistatec.ocelot.config.ConfigTransferService;
import com.vistatec.ocelot.config.OcelotJsonConfigService;
import com.vistatec.ocelot.config.TransferException;
import com.vistatec.ocelot.events.api.EventBusWrapper;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

public class TestPluginManager {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private final ListAppender<ILoggingEvent> log = new ListAppender<>();
    private final Logger logger = (Logger) LoggerFactory.getLogger(PluginManager.class);

    @Before
    public void captureLog() {
        log.start();
        logger.addAppender(log);
    }

    @After
    public void releaseLog() {
        logger.detachAppender(log);
    }

    private PluginManager discover(File pluginDir) throws Exception {
        PluginManager pluginManager = new PluginManager(
                new OcelotJsonConfigService(new TestJsonConfigTransferService()), pluginDir,
                new EventBusWrapper(new EventBus()));
        pluginManager.discover();
        return pluginManager;
    }

    private File copyResource(String name, File dir) throws IOException {
        File out = new File(dir, name);
        try (InputStream in = getClass().getResourceAsStream("/" + name)) {
            Files.copy(in, out.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
        return out;
    }

    /** A plain (not PF4J) jar holding {@link StubQualityPlugin}. */
    private void buildQualityPluginJar(File dir) throws IOException {
        Path jarFile = new File(dir, "quality.jar").toPath();
        String path = StubQualityPlugin.class.getName().replace('.', '/') + ".class";
        try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(jarFile));
                InputStream in = getClass().getClassLoader().getResourceAsStream(path)) {
            jar.putNextEntry(new JarEntry(path));
            in.transferTo(jar);
        }
    }

    @Test
    public void findsQualityPlugins() throws Exception {
        File dir = folder.newFolder("plugins");
        buildQualityPluginJar(dir);
        PluginManager pluginManager = discover(dir);
        assertEquals(1, pluginManager.getQualityPlugins().size());
        Plugin plugin = pluginManager.getQualityPlugins().iterator().next();
        assertEquals("Stub Quality Plugin", plugin.getPluginName());
        assertEquals(pluginManager.getQualityPlugins(), pluginManager.getPlugins());
    }

    /** Jars of the removed ITS and Segment plugin types are skipped, with a warning. */
    @Test
    public void warnsAboutRemovedPluginTypes() throws Exception {
        File dir = folder.newFolder("plugins");
        copyResource("ITSPlugin-1.0-SNAPSHOT.jar", dir);
        copyResource("SegmentPlugin-1.0-SNAPSHOT.jar", dir);
        PluginManager pluginManager = discover(dir);
        assertTrue(pluginManager.getPlugins().isEmpty());

        List<String> warnings = log.list.stream().filter(e -> e.getLevel() == Level.WARN)
                .map(ILoggingEvent::getFormattedMessage).sorted().toList();
        assertEquals(2, warnings.size());
        assertTrue(warnings.get(0), warnings.get(0).startsWith(
                "com.vistatec.ocelot.plugins.samples.itsplugin.SampleITSPlugin in ITSPlugin-1.0-SNAPSHOT.jar is an ITSPlugin"));
        assertTrue(warnings.get(1), warnings.get(1).startsWith(
                "com.vistatec.ocelot.plugins.samples.segmentplugin.SampleSegmentPlugin in SegmentPlugin-1.0-SNAPSHOT.jar is a"));
    }

    public class TestJsonConfigTransferService implements ConfigTransferService {

        @Override
        public com.vistatec.ocelot.config.json.RootConfig read() throws TransferException {
            return new com.vistatec.ocelot.config.json.OcelotRootConfig();
        }

        @Override
        public void save(com.vistatec.ocelot.config.json.RootConfig config) throws TransferException {
            throw new UnsupportedOperationException("Not supported yet.");
        }
    }
}
