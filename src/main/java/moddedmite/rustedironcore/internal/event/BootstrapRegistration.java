package moddedmite.rustedironcore.internal.event;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class BootstrapRegistration<T, L> {

    private final RegistrationPhase phase;
    private final T initialEvent;
    private final Supplier<T> eventFactory;
    private final Supplier<List<L>> listeners;
    private final BiConsumer<T, List<L>> dispatch;
    private final Consumer<T> applyResult;
    private final Runnable completeInitial;
    private final Set<L> delivered = Collections.newSetFromMap(new IdentityHashMap<>());
    private boolean initialCompleted;
    private Runnable postAction = () -> {};

    public BootstrapRegistration(RegistrationPhase phase, T initialEvent, Supplier<T> eventFactory,
                                 Supplier<List<L>> listeners, BiConsumer<T, List<L>> dispatch,
                                 Consumer<T> applyResult, Runnable completeInitial) {
        this.phase = phase;
        this.initialEvent = initialEvent;
        this.eventFactory = eventFactory;
        this.listeners = listeners;
        this.dispatch = dispatch;
        this.applyResult = applyResult;
        this.completeInitial = completeInitial;
    }

    public RegistrationPhase phase() {
        return phase;
    }

    public T initialEvent() {
        return initialEvent;
    }

    public BootstrapRegistration<T, L> afterPost(Runnable action) {
        postAction = action;
        return this;
    }

    public void posted() {
        postAction.run();
    }

    public void markInitialListeners() {
        delivered.addAll(listeners.get());
    }

    public boolean hasPendingWork() {
        return !initialCompleted || listeners.get().stream().anyMatch(listener -> !delivered.contains(listener));
    }

    public void replay() {
        if (!initialCompleted) {
            initialCompleted = true;
            completeInitial.run();
        }

        List<L> pending = listeners.get().stream().filter(listener -> !delivered.contains(listener)).toList();
        if (!pending.isEmpty()) {
            delivered.addAll(pending);
            T event = eventFactory.get();
            dispatch.accept(event, pending);
            applyResult.accept(event);
        }
    }
}
