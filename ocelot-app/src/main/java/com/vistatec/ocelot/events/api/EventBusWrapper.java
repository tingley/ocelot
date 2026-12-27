package com.vistatec.ocelot.events.api;

import java.util.ArrayList;
import java.util.List;

import com.google.common.eventbus.EventBus;
import com.google.inject.Inject;

/**
 * Wraps a Guava {@link com.google.common.eventbus.EventBus}.
 */
public class EventBusWrapper implements OcelotEventQueue {
    private final EventBus eventBus;
    // In registration order, which is the order Guava calls each event's
    // handlers in. Kept so tests can check that order.
    private final List<OcelotEventQueueListener> listeners = new ArrayList<>();

    @Inject
    public EventBusWrapper(EventBus eventBus) {
        this.eventBus = eventBus;
    }

    @Override
    public void post(OcelotEvent event) {
        this.eventBus.post(event);
    }

    @Override
    public void registerListener(OcelotEventQueueListener listener) {
        this.eventBus.register(listener);
        synchronized (listeners) {
            // Registering an object twice is a no-op in Guava, and keeps its first position.
            if (listeners.stream().noneMatch(l -> l == listener)) {
                listeners.add(listener);
            }
        }
    }

    @Override
    public void unregisterListener(OcelotEventQueueListener listener) {
        this.eventBus.unregister(listener);
        synchronized (listeners) {
            listeners.removeIf(l -> l == listener);
        }
    }

    /**
     * @return the registered listeners, in the order they were first registered
     */
    public List<OcelotEventQueueListener> getListeners() {
        synchronized (listeners) {
            return List.copyOf(listeners);
        }
    }

}
