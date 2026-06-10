package esq.tuiter;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import esq.tuiter.setup.TuiterSetupManager;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * TuiterApp - A Twitter-like social media app for Phonemod.
 *
 * @author esquirtle
 * @version 1.0.0
 */
public class TuiterPlugin extends JavaPlugin {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();
    private static TuiterPlugin instance;
    private TuiterSetupManager setupManager;

    /**
     * Tracks phone number → {@link PlayerRef} for all connected players who have
     * opened their phone at least once. Populated by subscribing to
     * {@code DeviceOpenEvent} and cleaned up on disconnect. Mirrors the
     * {@code PhoneRegistry.presence} map but exposed for public use.
     */
    private static final Map<String, PlayerRef> phoneToPlayer = new ConcurrentHashMap<>();

    /** Records a phone number → player mapping. Called when a phone opens. */
    public static void trackPhoneNumber(@Nonnull String phoneNumber, @Nonnull PlayerRef playerRef) {
        phoneToPlayer.put(phoneNumber, playerRef);
    }

    /** Removes a phone number mapping. */
    public static void untrackPhoneNumber(@Nonnull String phoneNumber) {
        phoneToPlayer.remove(phoneNumber);
    }

    /**
     * Removes all phone number mappings whose entity reference matches the given ref.
     * Called on player disconnect.
     */
    public static void untrackPhoneByRef(@Nonnull Ref<EntityStore> ref) {
        phoneToPlayer.values().removeIf(pr -> {
            Ref<EntityStore> prRef = pr.getReference();
            return prRef != null && prRef.equals(ref);
        });
    }

    /**
     * Returns the {@link PlayerRef} for a phone number, or {@code null} if the
     * player is not connected or hasn't opened their phone this session.
     */
    @Nullable
    public static PlayerRef getPlayerByPhoneNumber(@Nonnull String phoneNumber) {
        return phoneToPlayer.get(phoneNumber);
    }

    public TuiterPlugin(@Nonnull JavaPluginInit init) {
        super(init);
        instance = this;
    }

    public static TuiterPlugin getInstance() {
        return instance;
    }

    @Override
    protected void setup() {
        LOGGER.at(Level.INFO).log("[TuiterApp] Setting up...");
        this.setupManager = new TuiterSetupManager(this);
        LOGGER.at(Level.INFO).log("[TuiterApp] Setup complete!");
    }

    @Override
    protected void start() {
        if (setupManager != null) {
            setupManager.initializeRuntime();
        }
        LOGGER.at(Level.INFO).log("[TuiterApp] Started!");
        LOGGER.at(Level.INFO).log("=======================================");
        LOGGER.at(Level.INFO).log("=  ***    Powered by TuiterApp    ***  =");
        LOGGER.at(Level.INFO).log("=======================================");
    }

    @Override
    protected void shutdown() {
        LOGGER.at(Level.INFO).log("[TuiterApp] Shutting down...");
        if (setupManager != null) {
            setupManager.shutdown();
        }
        instance = null;
    }
}