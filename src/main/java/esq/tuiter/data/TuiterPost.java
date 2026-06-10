package esq.tuiter.data;

import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.codec.codecs.array.ArrayCodec;

import javax.annotation.Nonnull;
import java.util.Arrays;

/**
 * One post ("Tuite") in the Tuiter global feed.
 *
 * <p>Mutable fields required by {@link BuilderCodec}. Stored inside
 * {@link TuiterFeedState} and persisted via the SyncChannel system.
 */
public final class TuiterPost {

    public String id;
    public String authorNumber;
    public String authorName;
    public String body;
    public long timestamp;
    public String[] likedBy;
    public String parentId;
    public int replyCount;
    public String[] retuitedBy;

    public TuiterPost() {
        this.id = "";
        this.authorNumber = "";
        this.authorName = "";
        this.body = "";
        this.timestamp = 0L;
        this.likedBy = new String[0];
        this.parentId = "";
        this.replyCount = 0;
        this.retuitedBy = new String[0];
    }

    public TuiterPost(@Nonnull String id, @Nonnull String authorNumber,
                      @Nonnull String authorName, @Nonnull String body, long timestamp) {
        this.id = id;
        this.authorNumber = authorNumber;
        this.authorName = authorName;
        this.body = body;
        this.timestamp = timestamp;
        this.likedBy = new String[0];
        this.parentId = "";
        this.replyCount = 0;
        this.retuitedBy = new String[0];
    }

    /** Full constructor including optional parent post ID (for replies). */
    public TuiterPost(@Nonnull String id, @Nonnull String authorNumber,
                      @Nonnull String authorName, @Nonnull String body, long timestamp,
                      @Nonnull String parentId) {
        this(id, authorNumber, authorName, body, timestamp);
        this.parentId = parentId;
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    public boolean isLikedBy(@Nonnull String phoneNumber) {
        for (String pn : likedBy) {
            if (pn.equals(phoneNumber)) return true;
        }
        return false;
    }

    /** Toggles a like from the given phone number. Returns true if now liked, false if unliked. */
    public boolean toggleLike(@Nonnull String phoneNumber) {
        int idx = indexOf(phoneNumber);
        if (idx >= 0) {
            // Unlike: remove from array
            String[] next = new String[likedBy.length - 1];
            System.arraycopy(likedBy, 0, next, 0, idx);
            System.arraycopy(likedBy, idx + 1, next, idx, likedBy.length - idx - 1);
            likedBy = next;
            return false;
        } else {
            // Like: append to array
            String[] next = Arrays.copyOf(likedBy, likedBy.length + 1);
            next[likedBy.length] = phoneNumber;
            likedBy = next;
            return true;
        }
    }

    public int likeCount() {
        return likedBy.length;
    }

    // ── Retuit helpers ────────────────────────────────────────────────────────

    public boolean isRetuitedBy(@Nonnull String phoneNumber) {
        for (String pn : retuitedBy) {
            if (pn.equals(phoneNumber)) return true;
        }
        return false;
    }

    /** Toggles a retuit from the given phone number. Returns true if now retuited, false if un-retuited. */
    public boolean toggleRetuit(@Nonnull String phoneNumber) {
        int idx = indexOfRetuit(phoneNumber);
        if (idx >= 0) {
            // Un-retuit: remove from array
            String[] next = new String[retuitedBy.length - 1];
            System.arraycopy(retuitedBy, 0, next, 0, idx);
            System.arraycopy(retuitedBy, idx + 1, next, idx, retuitedBy.length - idx - 1);
            retuitedBy = next;
            return false;
        } else {
            // Retuit: append to array
            String[] next = Arrays.copyOf(retuitedBy, retuitedBy.length + 1);
            next[retuitedBy.length] = phoneNumber;
            retuitedBy = next;
            return true;
        }
    }

    public int retuitCount() {
        return retuitedBy.length;
    }

    private int indexOfRetuit(@Nonnull String phoneNumber) {
        for (int i = 0; i < retuitedBy.length; i++) {
            if (retuitedBy[i].equals(phoneNumber)) return i;
        }
        return -1;
    }

    // ── Shared helpers ────────────────────────────────────────────────────────

    private int indexOf(@Nonnull String phoneNumber) {
        for (int i = 0; i < likedBy.length; i++) {
            if (likedBy[i].equals(phoneNumber)) return i;
        }
        return -1;
    }

    // ── Codec ─────────────────────────────────────────────────────────────────

    private static final ArrayCodec<String> LIKED_BY_CODEC =
            new ArrayCodec<>(Codec.STRING, String[]::new);
    private static final ArrayCodec<String> RETUITED_BY_CODEC =
            new ArrayCodec<>(Codec.STRING, String[]::new);

    public static final BuilderCodec<TuiterPost> CODEC = BuilderCodec
            .builder(TuiterPost.class, TuiterPost::new)
            .append(new KeyedCodec<>("Id", Codec.STRING), (o, v) -> o.id = v, o -> o.id).add()
            .append(new KeyedCodec<>("AuthorNumber", Codec.STRING), (o, v) -> o.authorNumber = v, o -> o.authorNumber).add()
            .append(new KeyedCodec<>("AuthorName", Codec.STRING), (o, v) -> o.authorName = v, o -> o.authorName).add()
            .append(new KeyedCodec<>("Body", Codec.STRING), (o, v) -> o.body = v, o -> o.body).add()
            .append(new KeyedCodec<>("Timestamp", Codec.LONG), (o, v) -> o.timestamp = v, o -> o.timestamp).add()
            .append(new KeyedCodec<>("LikedBy", LIKED_BY_CODEC), (o, v) -> o.likedBy = v != null ? v : new String[0], o -> o.likedBy).add()
            .append(new KeyedCodec<>("ParentId", Codec.STRING), (o, v) -> o.parentId = v != null ? v : "", o -> o.parentId).add()
            .append(new KeyedCodec<>("ReplyCount", Codec.INTEGER), (o, v) -> o.replyCount = v, o -> o.replyCount).add()
            .append(new KeyedCodec<>("RetuitedBy", RETUITED_BY_CODEC), (o, v) -> o.retuitedBy = v != null ? v : new String[0], o -> o.retuitedBy).add()
            .build();
}
