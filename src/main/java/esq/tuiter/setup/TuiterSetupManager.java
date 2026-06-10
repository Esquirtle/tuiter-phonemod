package esq.tuiter.setup;

import com.hypixel.hytale.component.ComponentType;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.event.events.player.PlayerDisconnectEvent;
import com.hypixel.hytale.server.core.event.events.player.PlayerReadyEvent;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import esq.phonemod.device.events.DeviceAppCloseEvent;
import esq.phonemod.device.events.DeviceCloseEvent;
import esq.phonemod.device.events.DeviceOpenEvent;
import esq.phonemod.device.events.PhoneEvents;
import esq.phonemod.phone.core.PhoneService;
import esq.phonemod.phone.sync.SyncService;
import esq.phonemod.phone.sync.Viewer;
import esq.tuiter.TuiterPlugin;
import esq.tuiter.app.TuiterApp;
import esq.tuiter.data.TuiterProfileComponent;

import javax.annotation.Nonnull;
import java.util.logging.Level;

/**
 * Manages the full lifecycle of the Tuiter plugin.
 *
 * <p>Handles registration of ECS components, player-ready events, phone app
 * registration, sync channel types, and runtime initialization/teardown.
 */
public class TuiterSetupManager {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();

    private final TuiterPlugin plugin;
    private boolean initialized = false;

    public TuiterSetupManager(@Nonnull TuiterPlugin plugin) {
        this.plugin = plugin;
        start();
    }

    // ── Registration (called during setup()) ──────────────────────────────────

    private void start() {
        registerComponents();
        registerEvents();
        registerApps();
        registerSyncTypes();
        registerSyncListeners();
        LOGGER.at(Level.INFO).log("[Tuiter] Registration complete!");
    }

    /** Registers the {@link TuiterProfileComponent} with the ECS. */
    private void registerComponents() {
        ComponentType<EntityStore, TuiterProfileComponent> profileType =
                plugin.getEntityStoreRegistry().registerComponent(
                        TuiterProfileComponent.class,
                        "TuiterProfile",
                        TuiterProfileComponent.CODEC);
        TuiterProfileComponent.setComponentType(profileType);
        LOGGER.at(Level.INFO).log("[Tuiter] Component registered: TuiterProfileComponent");
    }

    /**
     * Listens for player ready events to ensure every player has a
     * {@link TuiterProfileComponent} on their entity.
     */
    private void registerEvents() {
        plugin.getEventRegistry().registerGlobal(PlayerReadyEvent.class, event -> {
            Ref<EntityStore> playerRef = event.getPlayerRef();
            Store<EntityStore> store = playerRef.getStore();
            TuiterProfileComponent existing = store.getComponent(
                    playerRef, TuiterProfileComponent.getComponentType());
            if (existing == null) {
                TuiterProfileComponent comp = new TuiterProfileComponent();
                store.addComponent(
                        playerRef, TuiterProfileComponent.getComponentType(), comp);
                LOGGER.at(Level.FINE).log("[Tuiter] Added TuiterProfileComponent for player");
            }
        });
        LOGGER.at(Level.INFO).log("[Tuiter] Events registered: PlayerReadyEvent");

        // Track phone number → player mapping so we can send notifications even
        // when the player's phone UI is closed (like PhoneRegistry.presence).
        PhoneEvents.subscribe(DeviceOpenEvent.class, event -> {
            String deviceId = event.getSession().getDeviceId();
            if (deviceId != null) {
                TuiterPlugin.trackPhoneNumber(deviceId, event.getSession().getPlayerRef());
            }
        });
        LOGGER.at(Level.INFO).log("[Tuiter] Phone number tracking subscribed");

        // Clean up phone number tracking on disconnect.
        plugin.getEventRegistry().registerGlobal(PlayerDisconnectEvent.class, event -> {
            Ref<EntityStore> ref = event.getPlayerRef().getReference();
            if (ref != null) {
                TuiterPlugin.untrackPhoneByRef(ref);
            }
        });
        LOGGER.at(Level.INFO).log("[Tuiter] Events registered: PlayerDisconnectEvent cleanup");
    }

    /** Registers the {@link TuiterApp} with the phone system. */
    private void registerApps() {
        PhoneService.get().registerApp(new TuiterApp());
        LOGGER.at(Level.INFO).log("[Tuiter] App registered: TuiterApp");
    }

    /** Registers the sync channel type for the Tuiter feed. */
    private void registerSyncTypes() {
        SyncService.registerType(TuiterApp.FEED);
        LOGGER.at(Level.INFO).log("[Tuiter] Sync type registered: tuiter_feed");
    }

    /**
     * Auto-unsubscribes Tuiter views from sync channels on app switch and device close,
     * so the app only ever needs to call subscribe().
     */
    private void registerSyncListeners() {
        PhoneEvents.subscribe(DeviceAppCloseEvent.class, event -> {
            if ("tuiter".equals(event.getAppId())) {
                SyncService.unsubscribeViewer(
                        new Viewer(event.getSession().getDeviceId(), event.getAppId()));
            }
        });
        PhoneEvents.subscribe(DeviceCloseEvent.class, event -> {
            SyncService.unsubscribePhone(event.getSession().getDeviceId());
        });
        LOGGER.at(Level.INFO).log("[Tuiter] Sync listeners registered");
    }

    // ── Runtime initialization (called during start()) ────────────────────────

    /**
     * Initializes the sync system. Must be called once after the server is ready.
     * Binds the JSON store to the plugin data directory and rehydrates any
     * persistent channels from disk.
     */
    public void initializeRuntime() {
        if (initialized) return;
        initialized = true;

        SyncService.init(plugin.getDataDirectory());
        SyncService.loadAll();
        LOGGER.at(Level.INFO).log("[Tuiter] Runtime initialized (sync channels loaded)");
    }

    // ── Shutdown (called during plugin shutdown()) ────────────────────────────

    /** Flushes persistent sync channels and unsubscribes all Tuiter event listeners. */
    public void shutdown() {
        SyncService.flushAll();
        PhoneEvents.unsubscribeAll(DeviceAppCloseEvent.class);
        PhoneEvents.unsubscribeAll(DeviceCloseEvent.class);
        PhoneEvents.unsubscribeAll(DeviceOpenEvent.class);
        LOGGER.at(Level.INFO).log("[Tuiter] Shutdown complete");
    }
}
