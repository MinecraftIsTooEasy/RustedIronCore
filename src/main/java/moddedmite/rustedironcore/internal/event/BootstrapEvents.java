package moddedmite.rustedironcore.internal.event;

import moddedmite.rustedironcore.api.RicRegistry;
import moddedmite.rustedironcore.mixin.accessor.EnchantmentAccessor;
import net.minecraft.CraftingManager;
import net.minecraft.Enchantment;
import net.minecraft.ResourceLocation;
import net.xiaoyu233.fml.reload.event.AchievementRegistryEvent;
import net.xiaoyu233.fml.reload.event.BlockRegistryEvent;
import net.xiaoyu233.fml.reload.event.CommandRegisterEvent;
import net.xiaoyu233.fml.reload.event.EnchantmentRegistryEvent;
import net.xiaoyu233.fml.reload.event.EntityRegisterEvent;
import net.xiaoyu233.fml.reload.event.ItemRegistryEvent;
import net.xiaoyu233.fml.reload.event.PacketRegisterEvent;
import net.xiaoyu233.fml.reload.event.RecipeModifyEvent;
import net.xiaoyu233.fml.reload.event.RecipeRegistryEvent;
import net.xiaoyu233.fml.reload.event.TileEntityRegisterEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

public class BootstrapEvents {

    private static final ThreadLocal<Deque<Object>> OWNERS = ThreadLocal.withInitial(ArrayDeque::new);
    private static volatile boolean completed;

    public static void enter(Object owner) {
        if (!completed) OWNERS.get().push(owner);
    }

    public static void exit(Object owner) {
        Deque<Object> owners = OWNERS.get();
        owners.removeIf(candidate -> candidate == owner);
        if (owners.isEmpty()) OWNERS.remove();
    }

    public static void complete() {
        completed = true;
        OWNERS.remove();
    }

    public static <T> T owner(Class<T> type) {
        return OWNERS.get().stream().filter(type::isInstance).map(type::cast).findFirst()
                .orElseThrow(() -> new IllegalStateException("Missing bootstrap registration owner: " + type.getName()));
    }

    public static boolean isConstructing(Class<?> type) {
        return OWNERS.get().stream().anyMatch(type::isInstance);
    }

    public static void configure(BootstrapEventBus bus) {
        bus.track(ItemRegistryEvent.class, event -> bus.registration(RegistrationPhase.ITEMS, event));
        bus.track(BlockRegistryEvent.class, event -> bus.registration(RegistrationPhase.BLOCKS, event));
        bus.track(AchievementRegistryEvent.class, event -> bus.registration(RegistrationPhase.ACHIEVEMENTS, event));
        bus.track(PacketRegisterEvent.class, event -> bus.registration(RegistrationPhase.PACKETS, event));
        bus.track(TileEntityRegisterEvent.class, event -> bus.registration(RegistrationPhase.BLOCK_ENTITIES, event));
        bus.track(CommandRegisterEvent.class, event -> bus.registration(RegistrationPhase.COMMANDS, event));
        bus.track(EnchantmentRegistryEvent.class, event -> bus.registration(RegistrationPhase.ENCHANTMENTS,
                event, EnchantmentRegistryEvent::new, BootstrapEvents::applyEnchantments));
        bus.track(EntityRegisterEvent.class, event -> captureEntities(bus, event));
        bus.track(RecipeRegistryEvent.class, event -> {
            CraftingManager manager = owner(CraftingManager.class);
            return bus.registration(RegistrationPhase.RECIPES, event, RecipeRegistryEvent::new,
                    replay -> BootstrapRecipes.applyRecipes(manager, replay));
        });
        bus.track(RecipeModifyEvent.class, event -> {
            CraftingManager manager = owner(CraftingManager.class);
            return bus.registration(RegistrationPhase.RECIPE_MODIFIERS, event, RecipeModifyEvent::new,
                    replay -> BootstrapRecipes.applyModifiers(manager, replay)).afterPost(() -> exit(manager));
        });
    }

    private static void applyEnchantments(EnchantmentRegistryEvent event) {
        if (!event.getEnchantmentList().isEmpty()) {
            EnchantmentAccessor.ric$setEnchantmentsBookList(Arrays.stream(Enchantment.enchantmentsList)
                    .filter(Objects::nonNull).toArray(Enchantment[]::new));
        }
    }

    private static BootstrapRegistration<EntityRegisterEvent, Object> captureEntities(BootstrapEventBus bus,
                                                                                      EntityRegisterEvent original) {
        List<Runnable> initialMappings = new ArrayList<>();
        EntityRegisterEvent initial = new EntityRegisterEvent((clazz, namespace, name, id) -> {
            original.register(clazz, namespace, name, id);
            initialMappings.add(() -> RicRegistry.getInstance().registerEntity(clazz, new ResourceLocation(namespace, name), id));
        }, (clazz, namespace, name, id, color1, color2) -> {
            original.register(clazz, namespace, name, id, color1, color2);
            initialMappings.add(() -> {
                RicRegistry.getInstance().registerEntity(clazz, new ResourceLocation(namespace, name), id);
                RicRegistry.getInstance().registerEntityEgg(clazz, color1, color2);
            });
        });
        return new BootstrapRegistration<>(RegistrationPhase.ENTITIES, initial, BootstrapEvents::entityEvent,
                bus::listenerSnapshot, bus::dispatchMissed, ignored -> {}, () -> initialMappings.forEach(Runnable::run));
    }

    private static EntityRegisterEvent entityEvent() {
        RicRegistry registry = RicRegistry.getInstance();
        return new EntityRegisterEvent((clazz, namespace, name, id) ->
                registry.registerEntity(clazz, new ResourceLocation(namespace, name), id),
                (clazz, namespace, name, id, color1, color2) -> {
                    registry.registerEntity(clazz, new ResourceLocation(namespace, name), id);
                    registry.registerEntityEgg(clazz, color1, color2);
                });
    }
}
