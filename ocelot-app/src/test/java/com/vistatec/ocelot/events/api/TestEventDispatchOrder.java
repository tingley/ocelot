package com.vistatec.ocelot.events.api;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.Before;
import org.junit.Test;

import com.google.common.eventbus.EventBus;
import com.google.common.eventbus.Subscribe;

/**
 * Pins down how Guava's EventBus orders handler calls. Guava doesn't document
 * any order, but {@code TestEventSubscribers} relies on it: handlers are called
 * in registration order, so the order components register in is the order
 * they see each event in.
 */
public class TestEventDispatchOrder {

    static class Base implements OcelotEvent {}
    static class Sub extends Base {}
    static class Other implements OcelotEvent {}

    private final List<String> calls = new ArrayList<>();
    private EventBusWrapper queue;

    @Before
    public void setUp() {
        queue = new EventBusWrapper(new EventBus());
    }

    class Named implements OcelotEventQueueListener {
        final String name;
        Named(String name) {
            this.name = name;
        }
        @Subscribe
        public void base(Base e) {
            calls.add(name + ".base");
        }
    }

    class SubOnly implements OcelotEventQueueListener {
        @Subscribe
        public void sub(Sub e) {
            calls.add("subOnly.sub");
        }
    }

    @Test
    public void handlersRunInRegistrationOrder() {
        for (String name : List.of("c", "a", "b")) {
            queue.registerListener(new Named(name));
        }
        queue.post(new Base());
        assertEquals(List.of("c.base", "a.base", "b.base"), calls);
    }

    @Test
    public void registeringAgainKeepsTheFirstPosition() {
        Named a = new Named("a");
        Named b = new Named("b");
        queue.registerListener(a);
        queue.registerListener(b);
        queue.registerListener(a);
        queue.post(new Base());
        assertEquals(List.of("a.base", "b.base"), calls);
        assertEquals(List.of(a, b), queue.getListeners());
    }

    @Test
    public void reRegisteringAfterUnregisterMovesToTheEnd() {
        Named a = new Named("a");
        Named b = new Named("b");
        queue.registerListener(a);
        queue.registerListener(b);
        queue.unregisterListener(a);
        queue.registerListener(a);
        queue.post(new Base());
        assertEquals(List.of("b.base", "a.base"), calls);
        assertEquals(List.of(b, a), queue.getListeners());
    }

    @Test
    public void subtypeHandlersRunBeforeSupertypeHandlers() {
        // Registered first, but it handles the supertype.
        queue.registerListener(new Named("a"));
        queue.registerListener(new SubOnly());
        queue.post(new Sub());
        assertEquals(List.of("subOnly.sub", "a.base"), calls);
    }

    @Test
    public void eventsPostedByAHandlerWaitForTheCurrentEvent() {
        queue.registerListener(new OcelotEventQueueListener() {
            @Subscribe
            public void base(Base e) {
                calls.add("first.base");
                queue.post(new Other());
            }
            @Subscribe
            public void other(Other e) {
                calls.add("first.other");
            }
        });
        queue.registerListener(new Named("second"));
        queue.post(new Base());
        assertEquals(List.of("first.base", "second.base", "first.other"), calls);
    }
}
