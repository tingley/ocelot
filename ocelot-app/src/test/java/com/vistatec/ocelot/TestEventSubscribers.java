package com.vistatec.ocelot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.google.common.eventbus.Subscribe;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.vistatec.ocelot.di.OcelotModule;
import com.vistatec.ocelot.events.api.EventBusWrapper;
import com.vistatec.ocelot.events.api.OcelotEventQueue;
import com.vistatec.ocelot.events.api.OcelotEventQueueListener;
import com.vistatec.ocelot.ui.Edt;

/**
 * Snapshot of the order components handle events in, as wired by
 * {@link OcelotModule} and {@link Ocelot} at startup (Guava calls handlers in
 * registration order: see {@code TestEventDispatchOrder}). Only event types
 * with more than one handler are listed: a single handler has no order to
 * pin, so adding or removing one doesn't change the snapshot.
 * <p>
 * The expected list is {@code event-subscribers.txt}. When wiring changes on
 * purpose, check the new order in {@code target/event-subscribers.actual.txt}
 * (some handlers depend on others having run first), then copy it over.
 * <p>
 * For one event, the handlers of its own type run first, then those of its
 * supertypes (so {@code LQIEvent} handlers run after {@code LQIAdditionEvent}
 * ones).
 * <p>
 * Listeners registered later, in {@code Ocelot.run()} (which needs a display),
 * aren't included: that is {@code SegmentMenu}, registered after all of these.
 */
public class TestEventSubscribers {
    private static final String PREFIX = "com.vistatec.ocelot.";
    private static final String SNAPSHOT = "event-subscribers.txt";

    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private static String savedHome;

    @BeforeClass
    public static void saveHome() {
        savedHome = System.getProperty("user.home");
    }

    @AfterClass
    public static void restoreHome() {
        System.setProperty("user.home", savedHome);
    }

    @Test
    public void handlersAreRegisteredInTheExpectedOrder() throws Exception {
        System.setProperty("user.home", tmp.getRoot().getAbsolutePath());
        Injector injector = buildApp();

        EventBusWrapper queue = (EventBusWrapper) injector.getInstance(OcelotEventQueue.class);
        String actual = describe(queue.getListeners());

        Path out = Paths.get("target", "event-subscribers.actual.txt");
        Files.createDirectories(out.getParent());
        Files.writeString(out, actual);
        assertEquals("Event handler order changed; see " + out.toAbsolutePath(), expected(), actual);
    }

    /**
     * Builds the application the way {@code Ocelot.startOcelot()} does, on
     * the event thread, short of showing the window.
     */
    static Injector buildApp() {
        return Edt.call(() -> {
            Injector injector = Guice.createInjector(new OcelotModule());
            injector.getInstance(Ocelot.class);
            return injector;
        });
    }

    private static String expected() throws IOException {
        try (InputStream in = TestEventSubscribers.class.getResourceAsStream("/" + SNAPSHOT)) {
            assertNotNull(SNAPSHOT + " is missing", in);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        }
    }

    /**
     * Lists, for each event type with more than one handler, the handlers in
     * the order they're called.
     */
    static String describe(List<OcelotEventQueueListener> listeners) {
        Map<String, List<String>> byEvent = new TreeMap<>();
        for (OcelotEventQueueListener listener : listeners) {
            for (Method m : subscribers(listener.getClass())) {
                byEvent.computeIfAbsent(name(m.getParameterTypes()[0]), k -> new ArrayList<>())
                        .add(name(listener.getClass()) + "." + m.getName());
            }
        }
        StringBuilder sb = new StringBuilder();
        byEvent.forEach((event, handlers) -> {
            if (handlers.size() < 2) {
                return;
            }
            sb.append(event).append('\n');
            handlers.forEach(h -> sb.append("    ").append(h).append('\n'));
        });
        return sb.toString();
    }

    /**
     * The {@code @Subscribe} methods Guava finds on a class (in it and its
     * supertypes, an override counting once). Sorted by name: Guava's order among one listener's handlers for the same
     * event isn't defined.
     */
    private static List<Method> subscribers(Class<?> type) {
        Map<String, Method> found = new TreeMap<>();
        Set<String> seen = new HashSet<>();
        List<Class<?>> types = new ArrayList<>();
        collect(type, types);
        for (Class<?> t : types) {
            for (Method m : t.getDeclaredMethods()) {
                if (m.isSynthetic() || m.getParameterCount() != 1) {
                    continue;
                }
                String signature = m.getName() + "(" + m.getParameterTypes()[0].getName() + ")";
                if (m.isAnnotationPresent(Subscribe.class) && seen.add(signature)) {
                    found.put(signature, m);
                }
            }
        }
        return new ArrayList<>(found.values());
    }

    private static void collect(Class<?> type, List<Class<?>> into) {
        if (type == null || into.contains(type)) {
            return;
        }
        into.add(type);
        collect(type.getSuperclass(), into);
        for (Class<?> i : type.getInterfaces()) {
            collect(i, into);
        }
    }

    private static String name(Class<?> type) {
        String n = type.getName();
        return n.startsWith(PREFIX) ? n.substring(PREFIX.length()) : n;
    }
}
