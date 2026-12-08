package moddedmite.rustedironcore.internal.event;

import com.google.common.eventbus.EventBus;
import com.google.common.eventbus.SubscriberExceptionHandler;
import net.xiaoyu233.fml.reload.event.EntityRegisterEvent;

import javax.annotation.Nonnull;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

public class BootstrapEventBus extends EventBus {

    private final SubscriberExceptionHandler exceptionHandler;
    private final List<Object> listeners = new ArrayList<>();
    private final Map<Class<?>, Function<Object, BootstrapRegistration<?, ?>>> eventFactories = new LinkedHashMap<>();
    private final List<BootstrapRegistration<?, ?>> registrations = new ArrayList<>();
    private boolean bootstrapCompleted;
    private boolean replaying;

    public BootstrapEventBus(@Nonnull SubscriberExceptionHandler exceptionHandler) {
        super(exceptionHandler);
        this.exceptionHandler = exceptionHandler;
        BootstrapEvents.configure(this);
    }

    @Override
    public synchronized void register(@Nonnull Object listener) {
        super.register(listener);
        if (listeners.stream().noneMatch(registered -> registered == listener)) {
            listeners.add(listener);
        }
    }

    @Override
    public synchronized void unregister(@Nonnull Object listener) {
        super.unregister(listener);
        listeners.removeIf(registered -> registered == listener);
    }

    @Override
    public void post(@Nonnull Object event) {
        synchronized (this) {
            // A lazily initialized EntityList still needs the normal namespace bindings when
            // preloading is disabled and main entrypoints have already completed.
            if (!bootstrapCompleted || event instanceof EntityRegisterEvent) {
                for (Map.Entry<Class<?>, Function<Object, BootstrapRegistration<?, ?>>> entry : eventFactories.entrySet()) {
                    if (entry.getKey().isInstance(event)) {
                        boolean collecting = !bootstrapCompleted;
                        BootstrapRegistration<?, ?> registration = entry.getValue().apply(event);
                        if (collecting) capture(registration);
                        else registration.markInitialListeners();
                        try {
                            super.post(registration.initialEvent());
                        } finally {
                            registration.posted();
                        }
                        if (!collecting) registration.replay();
                        return;
                    }
                }
            }
        }
        super.post(event);
    }

    public synchronized <T> void track(Class<T> type, Function<T, BootstrapRegistration<T, Object>> factory) {
        eventFactories.put(type, event -> factory.apply(type.cast(event)));
    }

    public <T> BootstrapRegistration<T, Object> registration(RegistrationPhase phase, T event) {
        return registration(phase, event, () -> event, ignored -> {
        });
    }

    public <T> BootstrapRegistration<T, Object> registration(RegistrationPhase phase, T event,
                                                             Supplier<T> factory, Consumer<T> applyResult) {
        return new BootstrapRegistration<>(phase, event, factory, this::listenerSnapshot,
                this::dispatchMissed, applyResult, () -> {
        });
    }

    public synchronized void capture(BootstrapRegistration<?, ?> registration) {
        if (!bootstrapCompleted) {
            registration.markInitialListeners();
            registrations.add(registration);
        }
    }

    public synchronized boolean isCollectingRegistrations() {
        return !bootstrapCompleted;
    }

    public synchronized void completeBootstrap() {
        if (replaying) return;
        replaying = true;
        try {
            while (true) {
                BootstrapRegistration<?, ?> pending = registrations.stream()
                        .filter(BootstrapRegistration::hasPendingWork)
                        .min(Comparator.comparing(BootstrapRegistration::phase)).orElse(null);
                if (pending == null) break;
                pending.replay();
            }
            bootstrapCompleted = true;
        } finally {
            replaying = false;
        }
    }

    synchronized List<Object> listenerSnapshot() {
        return List.copyOf(listeners);
    }

    void dispatchMissed(Object event, List<Object> pending) {
        EventBus lateListeners = new EventBus(exceptionHandler);
        pending.forEach(lateListeners::register);
        lateListeners.post(event);
    }
}
