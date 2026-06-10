package esq.tuiter.data;

import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.codec.codecs.array.ArrayCodec;
import com.hypixel.hytale.component.Component;
import com.hypixel.hytale.component.ComponentType;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;
import java.util.Arrays;

/**
 * Persistent ECS component attached to each player entity for their Tuiter
 * profile data: display name, bio, and list of phone numbers they follow.
 *
 * <p>Registered with the {@code EntityStoreRegistry} during plugin setup.
 */
public final class TuiterProfileComponent implements Component<EntityStore> {

    // ── Fields ───────────────────────────────────────────────────────────────

    private String displayName;
    private String bio;
    private String[] following; // phone numbers this user follows

    // ── Codec ─────────────────────────────────────────────────────────────────

    private static final ArrayCodec<String> STRING_ARRAY_CODEC =
            new ArrayCodec<>(Codec.STRING, String[]::new);

    public static final BuilderCodec<TuiterProfileComponent> CODEC = BuilderCodec
            .builder(TuiterProfileComponent.class, TuiterProfileComponent::new)
            .append(new KeyedCodec<>("DisplayName", Codec.STRING),
                    (o, v) -> o.displayName = v != null ? v : "",
                    o -> o.displayName).add()
            .append(new KeyedCodec<>("Bio", Codec.STRING),
                    (o, v) -> o.bio = v != null ? v : "",
                    o -> o.bio).add()
            .append(new KeyedCodec<>("Following", STRING_ARRAY_CODEC),
                    (o, v) -> o.following = v != null ? v : new String[0],
                    o -> o.following).add()
            .build();

    // ── Constructors ─────────────────────────────────────────────────────────

    public TuiterProfileComponent() {
        this.displayName = "";
        this.bio = "";
        this.following = new String[0];
    }

    public TuiterProfileComponent(@Nonnull TuiterProfileComponent source) {
        this.displayName = source.displayName;
        this.bio = source.bio;
        this.following = Arrays.copyOf(source.following, source.following.length);
    }

    // ── Component impl ────────────────────────────────────────────────────────

    @Nonnull
    @Override
    public Component<EntityStore> clone() {
        return new TuiterProfileComponent(this);
    }

    // ── ComponentType ─────────────────────────────────────────────────────────

    private static ComponentType<EntityStore, TuiterProfileComponent> COMPONENT_TYPE;

    public static ComponentType<EntityStore, TuiterProfileComponent> getComponentType() {
        return COMPONENT_TYPE;
    }

    public static void setComponentType(ComponentType<EntityStore, TuiterProfileComponent> type) {
        COMPONENT_TYPE = type;
    }

    // ── Getters / Setters ──────────────────────────────────────────────────

    @Nonnull
    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(@Nonnull String displayName) {
        this.displayName = displayName;
    }

    @Nonnull
    public String getBio() {
        return bio;
    }

    public void setBio(@Nonnull String bio) {
        this.bio = bio;
    }

    @Nonnull
    public String[] getFollowing() {
        return following;
    }

    public void setFollowing(@Nonnull String[] following) {
        this.following = following;
    }

    /** Returns true if this profile follows the given phone number. */
    public boolean isFollowing(@Nonnull String phoneNumber) {
        for (String pn : following) {
            if (pn.equals(phoneNumber)) return true;
        }
        return false;
    }

    /** Adds a phone number to the following list if not already present. Returns true if changed. */
    public boolean follow(@Nonnull String phoneNumber) {
        if (isFollowing(phoneNumber)) return false;
        String[] next = Arrays.copyOf(following, following.length + 1);
        next[following.length] = phoneNumber;
        following = next;
        return true;
    }

    /** Removes a phone number from the following list. Returns true if changed. */
    public boolean unfollow(@Nonnull String phoneNumber) {
        int idx = -1;
        for (int i = 0; i < following.length; i++) {
            if (following[i].equals(phoneNumber)) {
                idx = i;
                break;
            }
        }
        if (idx < 0) return false;
        String[] next = new String[following.length - 1];
        System.arraycopy(following, 0, next, 0, idx);
        System.arraycopy(following, idx + 1, next, idx, following.length - idx - 1);
        following = next;
        return true;
    }

    public int followingCount() {
        return following.length;
    }
}
