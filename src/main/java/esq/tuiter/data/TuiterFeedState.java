package esq.tuiter.data;

import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.codec.codecs.array.ArrayCodec;
import com.hypixel.hytale.codec.codecs.map.MapCodec;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Shared state of the global Tuiter feed — an ordered list of {@link TuiterPost}s
 * (newest first). This object is persisted as JSON and synchronized across all
 * viewers via the SyncChannel system.
 *
 * <p>Mutable fields required by {@link BuilderCodec}.
 */
public final class TuiterFeedState {

    /** Maximum posts to keep in the feed. Oldest are dropped when exceeded. */
    private static final int MAX_POSTS = 200;

    public String id;
    public TuiterPost[] posts;
    /** Map of target phone number → array of follower phone numbers. */
    public Map<String, String[]> followers;
    /** Map of display name → owning phone number. Used to enforce unique display names. */
    public Map<String, String> displayNameOwners;
    /** Map of phone number → current display name. Used at render time to show live names. */
    public Map<String, String> displayNamesByNumber;

    public TuiterFeedState() {
        this.id = "";
        this.posts = new TuiterPost[0];
        this.followers = new HashMap<>();
        this.displayNameOwners = new HashMap<>();
        this.displayNamesByNumber = new HashMap<>();
    }

    public TuiterFeedState(@Nonnull String id) {
        this();
        this.id = id;
    }

    // ── Mutators ─────────────────────────────────────────────────────────────

    /** Adds a post to the front of the feed (newest first). Trims oldest past MAX_POSTS. */
    public void addPost(@Nonnull TuiterPost post) {
        TuiterPost[] next = new TuiterPost[posts.length + 1];
        next[0] = post;
        System.arraycopy(posts, 0, next, 1, posts.length);
        if (next.length > MAX_POSTS) {
            next = Arrays.copyOfRange(next, 0, MAX_POSTS);
        }
        this.posts = next;
    }

    /**
     * Toggles a like on the post with the given ID.
     *
     * @return true if the post was found and toggled, false if no matching post
     */
    public boolean toggleLike(@Nonnull String postId, @Nonnull String phoneNumber) {
        for (TuiterPost post : posts) {
            if (post.id.equals(postId)) {
                post.toggleLike(phoneNumber);
                return true;
            }
        }
        return false;
    }

    /**
     * Toggles a retuit on the post with the given ID.
     *
     * @return true if the post was found and toggled, false if no matching post
     */
    public boolean toggleRetuit(@Nonnull String postId, @Nonnull String phoneNumber) {
        for (TuiterPost post : posts) {
            if (post.id.equals(postId)) {
                post.toggleRetuit(phoneNumber);
                return true;
            }
        }
        return false;
    }

    /**
     * Increments the reply count on the parent post with the given ID.
     *
     * @return true if the parent post was found, false otherwise
     */
    public boolean incrementReplyCount(@Nonnull String postId) {
        for (TuiterPost post : posts) {
            if (post.id.equals(postId)) {
                post.replyCount++;
                return true;
            }
        }
        return false;
    }

    /** Returns the post with the given ID, or null if not found. */
    @Nullable
    public TuiterPost findPost(@Nonnull String postId) {
        for (TuiterPost post : posts) {
            if (post.id.equals(postId)) return post;
        }
        return null;
    }

    /** Returns the number of posts by a given author. */
    public int postCountBy(@Nonnull String phoneNumber) {
        int count = 0;
        for (TuiterPost post : posts) {
            if (post.authorNumber.equals(phoneNumber)) count++;
        }
        return count;
    }

    /** Returns the number of posts retweeted by the given phone number. */
    public int retuitCountBy(@Nonnull String phoneNumber) {
        int count = 0;
        for (TuiterPost post : posts) {
            if (post.isRetuitedBy(phoneNumber)) count++;
        }
        return count;
    }

    // ── Followers tracking ──────────────────────────────────────────────────

    /**
     * Adds a follower relationship. Thread-safe via channel.update() — the
     * state object is replaced atomically, so we can safely rebuild here.
     */
    public void addFollower(@Nonnull String targetNumber, @Nonnull String followerNumber) {
        if (targetNumber.equals(followerNumber)) return; // can't follow self
        // Build a new map from the current followers snapshot
        Map<String, String[]> mutable = new HashMap<>(followers);
        String[] existing = mutable.get(targetNumber);
        if (existing != null) {
            // Check for duplicate
            for (String f : existing) {
                if (f.equals(followerNumber)) return;
            }
            String[] next = Arrays.copyOf(existing, existing.length + 1);
            next[existing.length] = followerNumber;
            mutable.put(targetNumber, next);
        } else {
            mutable.put(targetNumber, new String[]{followerNumber});
        }
        followers = mutable;
    }

    /**
     * Removes a follower relationship.
     */
    public void removeFollower(@Nonnull String targetNumber, @Nonnull String followerNumber) {
        Map<String, String[]> mutable = new HashMap<>(followers);
        String[] existing = mutable.get(targetNumber);
        if (existing == null) return;
        int idx = -1;
        for (int i = 0; i < existing.length; i++) {
            if (existing[i].equals(followerNumber)) {
                idx = i;
                break;
            }
        }
        if (idx < 0) return;
        if (existing.length == 1) {
            mutable.remove(targetNumber);
        } else {
            String[] next = new String[existing.length - 1];
            System.arraycopy(existing, 0, next, 0, idx);
            System.arraycopy(existing, idx + 1, next, idx, existing.length - idx - 1);
            mutable.put(targetNumber, next);
        }
        followers = mutable;
    }

    /** Returns how many people follow the given phone number. */
    public int followerCountBy(@Nonnull String phoneNumber) {
        String[] f = followers.get(phoneNumber);
        return f != null ? f.length : 0;
    }

    // ── Display name registry ───────────────────────────────────────────────

    /**
     * Claims a display name for the given owner. Silently overwrites if the name
     * was already claimed by the same owner (idempotent update).
     */
    public void claimDisplayName(@Nonnull String displayName, @Nonnull String ownerNumber) {
        Map<String, String> mutable = new HashMap<>(displayNameOwners);
        mutable.put(displayName, ownerNumber);
        displayNameOwners = mutable;
    }

    /** Releases a display name (removes it from the registry). */
    public void releaseDisplayName(@Nonnull String displayName) {
        if (displayName.isBlank()) return;
        Map<String, String> mutable = new HashMap<>(displayNameOwners);
        mutable.remove(displayName);
        displayNameOwners = mutable;
    }

    /**
     * Returns true if the display name is already claimed by someone other than
     * the given owner.
     */
    public boolean isDisplayNameTaken(@Nonnull String displayName, @Nonnull String ownerNumber) {
        String existing = displayNameOwners.get(displayName);
        return existing != null && !existing.equals(ownerNumber);
    }

    // ── Reverse display-name lookup (number → name) ──────────────────────────

    /** Sets or clears the current display name for a phone number. */
    public void setDisplayNameForNumber(@Nonnull String phoneNumber, @Nullable String displayName) {
        Map<String, String> mutable = new HashMap<>(displayNamesByNumber);
        if (displayName != null && !displayName.isBlank()) {
            mutable.put(phoneNumber, displayName);
        } else {
            mutable.remove(phoneNumber);
        }
        displayNamesByNumber = mutable;
    }

    /**
     * Returns the current display name for a phone number, or null if none is
     * registered. The caller should fall back to the number itself or the
     * post's stored authorName.
     */
    @Nullable
    public String getDisplayNameForNumber(@Nonnull String phoneNumber) {
        return displayNamesByNumber.get(phoneNumber);
    }

    // ── Codec ─────────────────────────────────────────────────────────────────

    private static final ArrayCodec<TuiterPost> POSTS_CODEC =
            new ArrayCodec<>(TuiterPost.CODEC, TuiterPost[]::new);
    private static final ArrayCodec<String> STRINGS_CODEC =
            new ArrayCodec<>(Codec.STRING, String[]::new);
    private static final MapCodec<String[], Map<String, String[]>> FOLLOWERS_MAP_CODEC =
            new MapCodec<>(STRINGS_CODEC, HashMap::new, false);
    private static final MapCodec<String, Map<String, String>> DISPLAY_NAME_OWNERS_CODEC =
            new MapCodec<>(Codec.STRING, HashMap::new, false);
    private static final MapCodec<String, Map<String, String>> DISPLAY_NAMES_BY_NUMBER_CODEC =
            new MapCodec<>(Codec.STRING, HashMap::new, false);

    public static final BuilderCodec<TuiterFeedState> CODEC = BuilderCodec
            .builder(TuiterFeedState.class, TuiterFeedState::new)
            .append(new KeyedCodec<>("Id", Codec.STRING), (o, v) -> o.id = v, o -> o.id).add()
            .append(new KeyedCodec<>("Posts", POSTS_CODEC), (o, v) -> o.posts = v != null ? v : new TuiterPost[0], o -> o.posts).add()
            .append(new KeyedCodec<>("Followers", FOLLOWERS_MAP_CODEC), (o, v) -> o.followers = v != null ? v : new HashMap<>(), o -> o.followers).add()
            .append(new KeyedCodec<>("DisplayNameOwners", DISPLAY_NAME_OWNERS_CODEC),
                    (o, v) -> o.displayNameOwners = v != null ? v : new HashMap<>(),
                    o -> o.displayNameOwners).add()
            .append(new KeyedCodec<>("DisplayNamesByNumber", DISPLAY_NAMES_BY_NUMBER_CODEC),
                    (o, v) -> o.displayNamesByNumber = v != null ? v : new HashMap<>(),
                    o -> o.displayNamesByNumber).add()
            .build();
}
