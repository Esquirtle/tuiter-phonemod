package esq.tuiter.app;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.protocol.packets.interface_.CustomUIEventBindingType;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.ui.builder.EventData;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import esq.phonemod.device.events.PhoneNotification;
import esq.phonemod.device.events.PhoneNotifications;
import esq.phonemod.phone.api.PhoneAppContext;
import esq.phonemod.phone.api.PhoneEvent;
import esq.phonemod.phone.api.PhoneEventActions;
import esq.phonemod.phone.api.PhoneUi;
import esq.phonemod.phone.api.StatefulPhoneApp;
import esq.phonemod.phone.messaging.PhoneRegistry;
import esq.phonemod.phone.sync.SyncChannelHandle;
import esq.phonemod.phone.sync.SyncChannelType;
import esq.tuiter.app.helpers.Tuiter;
import esq.tuiter.data.TuiterFeedState;
import esq.tuiter.data.TuiterPost;
import esq.tuiter.data.TuiterProfileComponent;
import esq.tuiter.TuiterPlugin;
import javax.annotation.Nonnull;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;

/**
 * Tuiter — a Twitter-like microblogging app for Phonemod.
 *
 * <p>Uses a global {@link SyncChannelType} feed that all subscribers share.
 * Each player's profile data (display name, bio, following list) is stored
 * in a per-player {@link TuiterProfileComponent ECS component}.
 *
 * <p>States: {@link State#FEED} (timeline), {@link State#COMPOSE} (new post),
 * {@link State#PROFILE} (own profile), {@link State#USER_PROFILE} (other user's profile).
 */
public final class TuiterApp extends StatefulPhoneApp<TuiterApp.State> {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();

    public enum State {
        FEED,
        COMPOSE,
        PROFILE,
        USER_PROFILE,
        EDIT_PROFILE
    }

    // ── Sync channel ──────────────────────────────────────────────────────────

    /** One shared, durable feed channel — a global timeline everyone posts to. */
    public static final SyncChannelType<TuiterFeedState> FEED = SyncChannelType.persistent(
            "tuiter_feed", TuiterFeedState.CODEC, TuiterFeedState::new, s -> s.id);

    // ── Constructor ───────────────────────────────────────────────────────────

    public TuiterApp() {
        super(State.FEED);
    }

    // ── App identity ──────────────────────────────────────────────────────────

    @Override
    public String getId() {
        return "tuiter";
    }

    @Override
    public String getDisplayName() {
        return "Tuiter";
    }

    @Override
    public String getAppButtonUI() {
        return Tuiter.APP_BUTTON_UI;
    }

    @Override
    public String getUIPath() {
        return Tuiter.MAIN_UI;
    }

    @Override
    public String getIconPath() {
        return "Pages/Phone/Tuiter/Tuiter.png";
    }

    @Override
    public boolean isSystemApp() {
        return false;
    }

    @Override
    public int getSortOrder() {
        return 25;
    }

    @Override
    public Map<String, String> getThemeableSelectors() {
        return Map.of(
                "appHeader", Tuiter.SEL_HEADER,
                "appPanel", Tuiter.SEL_PANEL,
                "appContent", Tuiter.SEL_FEED_LIST);
    }

    // ── Build ──────────────────────────────────────────────────────────────────

    @Override
    public void build(PhoneAppContext ctx, UICommandBuilder cmd, UIEventBuilder evb) {
        appendMainUI(ctx, cmd);

        // Always subscribe to the feed channel — state() auto-creates it on first access.
        SyncChannelHandle<TuiterFeedState> channel = ctx.channel(FEED, Tuiter.FEED_CHANNEL_ID);
        channel.subscribe();

        switch (getState(ctx)) {
            case COMPOSE -> renderCompose(ctx, cmd, evb);
            case PROFILE -> renderProfile(ctx, ctx.getPhoneNumber(), cmd, evb);
            case USER_PROFILE -> {
                String viewUser = ctx.getState(Tuiter.STATE_VIEW_USER);
                if (viewUser != null && !viewUser.isBlank()) {
                    renderProfile(ctx, viewUser, cmd, evb);
                } else {
                    setState(ctx, State.FEED);
                    renderFeed(ctx, cmd, evb);
                }
            }
            case EDIT_PROFILE -> renderEditProfile(ctx, cmd, evb);
            default -> {
                setState(ctx, State.FEED);
                renderFeed(ctx, cmd, evb);
            }
        }
    }

    // ── Feed rendering ─────────────────────────────────────────────────────────

    private void renderFeed(PhoneAppContext ctx, UICommandBuilder cmd, UIEventBuilder evb) {
        // Header — no action button in header (moved to bottom bar)
        PhoneUi.setText(cmd, Tuiter.SEL_HEADER_TITLE, "Tuiter");
        PhoneUi.setVisible(cmd, Tuiter.SEL_HEADER_BACK, false);
        PhoneUi.setVisible(cmd, Tuiter.SEL_HEADER_ACTION, false);

        // Subtitle
        PhoneUi.setText(cmd, Tuiter.SEL_HEADER_SUBTITLE, "Share your thoughts");
        PhoneUi.setVisible(cmd, Tuiter.SEL_HEADER_SUBTITLE_BAR, true);

        // Bottom bar — compose and profile actions
        PhoneUi.setVisible(cmd, Tuiter.SEL_BOTTOM_BAR, true);
        PhoneUi.bindAction(evb, Tuiter.SEL_BOTTOM_POST_BTN, Tuiter.ACTION_COMPOSE);
        PhoneUi.bindAction(evb, Tuiter.SEL_BOTTOM_PROFILE_BTN, Tuiter.ACTION_VIEW_MY_PROFILE);

        // View visibility
        PhoneUi.setVisible(cmd, Tuiter.SEL_FEED_HOLDER, true);
        PhoneUi.setVisible(cmd, Tuiter.SEL_COMPOSE_HOLDER, false);
        PhoneUi.setVisible(cmd, Tuiter.SEL_PROFILE_HOLDER, false);

        // Get feed state
        SyncChannelHandle<TuiterFeedState> channel = ctx.channel(FEED, Tuiter.FEED_CHANNEL_ID);
        TuiterFeedState feed = channel.state();
        TuiterPost[] posts = feed.posts;

        // Clear and populate
        PhoneUi.safeClear(cmd, Tuiter.SEL_FEED_LIST);

        if (posts == null || posts.length == 0) {
            PhoneUi.setVisible(cmd, Tuiter.SEL_FEED_EMPTY, true);
            return;
        }
        PhoneUi.setVisible(cmd, Tuiter.SEL_FEED_EMPTY, false);

        // Posts are stored newest-first (index 0 = newest). Iterate forward so
        // the first item appended (at the top of the scroll list) is the newest.
        // Skip reply posts (parentId non-empty) — they render inside their parent.
        int topIdx = 0;
        for (int i = 0; i < posts.length; i++) {
            TuiterPost post = posts[i];
            // Skip replies — they are rendered inside their parent post entry
            if (post.parentId != null && !post.parentId.isBlank()) continue;

            String row = PhoneUi.appendListItem(cmd, Tuiter.SEL_FEED_LIST, Tuiter.POST_ENTRY_UI, topIdx++);

            // Show current display name (live), falling back to stored name, then number
            String liveName = feed.getDisplayNameForNumber(post.authorNumber);
            String authorDisplay = liveName != null ? liveName : post.authorName;
            PhoneUi.setText(cmd, PhoneUi.child(row, Tuiter.SEL_POST_AUTHOR), authorDisplay);
            PhoneUi.setText(cmd, PhoneUi.child(row, Tuiter.SEL_POST_TIME), relativeTime(post.timestamp));
            PhoneUi.setText(cmd, PhoneUi.child(row, Tuiter.SEL_POST_BODY), post.body);

            // Like button — plain ASCII count, no emoji
            PhoneUi.setText(cmd, PhoneUi.child(row, Tuiter.SEL_POST_LIKES),
                    String.valueOf(post.likeCount()));
            PhoneUi.bindAction(evb, PhoneUi.child(row, Tuiter.SEL_POST_LIKE_BTN),
                    Tuiter.ACTION_LIKE, PhoneUi.params(Tuiter.PARAM_POST_ID, post.id));

            // Reply button + count
            PhoneUi.setText(cmd, PhoneUi.child(row, Tuiter.SEL_POST_REPLY_COUNT),
                    String.valueOf(post.replyCount));
            PhoneUi.bindAction(evb, PhoneUi.child(row, Tuiter.SEL_POST_REPLY_BTN),
                    Tuiter.ACTION_REPLY, PhoneUi.params(Tuiter.PARAM_POST_ID, post.id));

            // Retuit button — plain ASCII count, no emoji
            PhoneUi.setText(cmd, PhoneUi.child(row, Tuiter.SEL_POST_RETUIT_COUNT),
                    String.valueOf(post.retuitCount()));
            PhoneUi.bindAction(evb, PhoneUi.child(row, Tuiter.SEL_POST_RETUIT_BTN),
                    Tuiter.ACTION_RETUIT, PhoneUi.params(Tuiter.PARAM_POST_ID, post.id));

            // Author button: view profile
            PhoneUi.bindAction(evb, PhoneUi.child(row, Tuiter.SEL_POST_AUTHOR_BTN),
                    Tuiter.ACTION_VIEW_PROFILE, PhoneUi.params(Tuiter.PARAM_AUTHOR, post.authorNumber));

            // ── Render replies nested inside this parent post ──────────────
            int replyIdx = 0;
            for (TuiterPost reply : posts) {
                if (reply.parentId != null && reply.parentId.equals(post.id)) {
                    String replyRow = PhoneUi.appendListItem(
                            cmd, PhoneUi.child(row, Tuiter.SEL_REPLIES_LIST),
                            Tuiter.REPLY_ENTRY_UI, replyIdx++);
                    String replyLiveName = feed.getDisplayNameForNumber(reply.authorNumber);
                    String replyDisplay = replyLiveName != null ? replyLiveName : reply.authorName;
                    PhoneUi.setText(cmd, PhoneUi.child(replyRow, Tuiter.SEL_REPLY_AUTHOR), replyDisplay);
                    PhoneUi.setText(cmd, PhoneUi.child(replyRow, Tuiter.SEL_REPLY_TIME), relativeTime(reply.timestamp));
                    PhoneUi.setText(cmd, PhoneUi.child(replyRow, Tuiter.SEL_REPLY_BODY), reply.body);
                }
            }
        }
    }

    // ── Compose rendering ──────────────────────────────────────────────────────

    private void renderCompose(PhoneAppContext ctx, UICommandBuilder cmd, UIEventBuilder evb) {
        // Header
        PhoneUi.setText(cmd, Tuiter.SEL_HEADER_TITLE, "New Tuite");
        PhoneUi.setVisible(cmd, Tuiter.SEL_HEADER_BACK, true);
        PhoneUi.setVisible(cmd, Tuiter.SEL_HEADER_ACTION, false);
        PhoneUi.bindBack(evb, Tuiter.SEL_HEADER_BACK);

        // Hide feed-only chrome
        PhoneUi.setVisible(cmd, Tuiter.SEL_HEADER_SUBTITLE_BAR, false);
        PhoneUi.setVisible(cmd, Tuiter.SEL_BOTTOM_BAR, false);

        // View visibility
        PhoneUi.setVisible(cmd, Tuiter.SEL_FEED_HOLDER, false);
        PhoneUi.setVisible(cmd, Tuiter.SEL_COMPOSE_HOLDER, true);
        PhoneUi.setVisible(cmd, Tuiter.SEL_PROFILE_HOLDER, false);

        // Character count
        PhoneUi.setText(cmd, Tuiter.SEL_CHAR_COUNT, "0/" + Tuiter.MAX_POST_LENGTH);

        // Bind post button with captured input
        PhoneUi.bindCapturedText(evb, Tuiter.SEL_COMPOSE_POST_BTN,
                Tuiter.ACTION_POST, Tuiter.PARAM_POST_BODY, Tuiter.SEL_COMPOSE_INPUT_VALUE);
    }

    // ── Profile rendering ──────────────────────────────────────────────────────

    private void renderProfile(PhoneAppContext ctx, String targetNumber,
                               UICommandBuilder cmd, UIEventBuilder evb) {
        boolean isOwnProfile = targetNumber.equals(ctx.getPhoneNumber());

        // Header
        if (isOwnProfile) {
            PhoneUi.setText(cmd, Tuiter.SEL_HEADER_TITLE, "My Profile");
            PhoneUi.setVisible(cmd, Tuiter.SEL_HEADER_ACTION, true);
            PhoneUi.setText(cmd, Tuiter.SEL_HEADER_ACTION + ".Text", "Edit");
            PhoneUi.bindAction(evb, Tuiter.SEL_HEADER_ACTION, Tuiter.ACTION_EDIT_PROFILE);
        } else {
            PhoneUi.setText(cmd, Tuiter.SEL_HEADER_TITLE, "Profile");
            PhoneUi.setVisible(cmd, Tuiter.SEL_HEADER_ACTION, false);
        }
        PhoneUi.setVisible(cmd, Tuiter.SEL_HEADER_BACK, true);
        PhoneUi.bindBack(evb, Tuiter.SEL_HEADER_BACK);

        // Hide feed-only chrome
        PhoneUi.setVisible(cmd, Tuiter.SEL_HEADER_SUBTITLE_BAR, false);
        PhoneUi.setVisible(cmd, Tuiter.SEL_BOTTOM_BAR, false);

        // View visibility
        PhoneUi.setVisible(cmd, Tuiter.SEL_FEED_HOLDER, false);
        PhoneUi.setVisible(cmd, Tuiter.SEL_COMPOSE_HOLDER, false);
        PhoneUi.setVisible(cmd, Tuiter.SEL_PROFILE_HOLDER, true);

        // Resolve display name — best-effort from feed reverse-map or ECS component
        String displayName = targetNumber;
        String bio = "";

        SyncChannelHandle<TuiterFeedState> channel = ctx.channel(FEED, Tuiter.FEED_CHANNEL_ID);
        TuiterFeedState feed = channel.state();

        // Priority: 1) feed's live displayName map, 2) own ECS component, 3) phone number
        String feedName = feed.getDisplayNameForNumber(targetNumber);
        if (feedName != null) {
            displayName = feedName;
        } else if (isOwnProfile) {
            TuiterProfileComponent myProfile = ctx.getStore()
                    .getComponent(ctx.getRef(), TuiterProfileComponent.getComponentType());
            if (myProfile != null) {
                if (!myProfile.getDisplayName().isBlank()) displayName = myProfile.getDisplayName();
                if (!myProfile.getBio().isBlank()) bio = myProfile.getBio();
            }
        }

        // Display name & number
        PhoneUi.setText(cmd, Tuiter.SEL_PROFILE_NAME, displayName);
        PhoneUi.setText(cmd, Tuiter.SEL_PROFILE_NUMBER, targetNumber);
        PhoneUi.setText(cmd, Tuiter.SEL_PROFILE_BIO, bio);

        // Following count from own component
        TuiterProfileComponent myProfile = ctx.getStore()
                .getComponent(ctx.getRef(), TuiterProfileComponent.getComponentType());
        int followingCount = (myProfile != null) ? myProfile.followingCount() : 0;
        PhoneUi.setText(cmd, Tuiter.SEL_PROFILE_FOLLOWING, "Following: " + followingCount);

        // Post count from feed — includes both authored posts and retweets
        int authoredCount = feed.postCountBy(targetNumber);
        int retuitedCount = feed.retuitCountBy(targetNumber);
        PhoneUi.setText(cmd, Tuiter.SEL_PROFILE_POST_COUNT, "Posts: " + (authoredCount + retuitedCount));

        // Followers: count from the globally-tracked followers map in the feed channel
        int followerCount = feed.followerCountBy(targetNumber);
        PhoneUi.setText(cmd, Tuiter.SEL_PROFILE_FOLLOWERS, "Followers: " + followerCount);

        // Follow/unfollow button (only for other users)
        if (!isOwnProfile && myProfile != null) {
            boolean isFollowing = myProfile.isFollowing(targetNumber);
            if (isFollowing) {
                PhoneUi.setVisible(cmd, Tuiter.SEL_PROFILE_FOLLOW_BTN, true);
                PhoneUi.setText(cmd, Tuiter.SEL_PROFILE_FOLLOW_BTN + ".Text", "Unfollow");
                PhoneUi.bindAction(evb, Tuiter.SEL_PROFILE_FOLLOW_BTN,
                        Tuiter.ACTION_UNFOLLOW, PhoneUi.params(Tuiter.PARAM_AUTHOR, targetNumber));
            } else {
                PhoneUi.setVisible(cmd, Tuiter.SEL_PROFILE_FOLLOW_BTN, true);
                PhoneUi.setText(cmd, Tuiter.SEL_PROFILE_FOLLOW_BTN + ".Text", "Follow");
                PhoneUi.bindAction(evb, Tuiter.SEL_PROFILE_FOLLOW_BTN,
                        Tuiter.ACTION_FOLLOW, PhoneUi.params(Tuiter.PARAM_AUTHOR, targetNumber));
            }
        } else {
            PhoneUi.setVisible(cmd, Tuiter.SEL_PROFILE_FOLLOW_BTN, false);
        }

        // ── Render user's posts + posts they retweeted ────────────────────
        PhoneUi.safeClear(cmd, Tuiter.SEL_PROFILE_POSTS);
        Set<String> displayed = new HashSet<>();
        int idx = 0;
        for (TuiterPost post : feed.posts) {
            boolean isAuthor = post.authorNumber.equals(targetNumber);
            boolean isRetweeted = post.isRetuitedBy(targetNumber);
            // Include both authored posts AND posts the user retweeted
            if (!isAuthor && !isRetweeted) continue;
            // Deduplicate: if the same post is both authored and retweeted, show it once
            if (!displayed.add(post.id)) continue;

            String row = PhoneUi.appendListItem(cmd, Tuiter.SEL_PROFILE_POSTS,
                    Tuiter.POST_ENTRY_UI, idx);

            // ── Retweet indicator ────────────────────────────────────────────
            if (isRetweeted && !isAuthor) {
                PhoneUi.setVisible(cmd, PhoneUi.child(row, Tuiter.SEL_POST_RETUITED_BY_ROW), true);
                PhoneUi.setText(cmd, PhoneUi.child(row, Tuiter.SEL_POST_RETUITED_BY), "Retuited");
            } else {
                PhoneUi.setVisible(cmd, PhoneUi.child(row, Tuiter.SEL_POST_RETUITED_BY_ROW), false);
            }

            // ── Reply context (show original post this replies to) ──────────
            if (post.parentId != null && !post.parentId.isBlank()) {
                TuiterPost parent = feed.findPost(post.parentId);
                if (parent != null) {
                    PhoneUi.setVisible(cmd, PhoneUi.child(row, Tuiter.SEL_POST_REPLYING_TO_ROW), true);
                    String snippet = parent.body.length() > 50
                            ? parent.body.substring(0, 50) + "..."
                            : parent.body;
                    String parentLiveName = feed.getDisplayNameForNumber(parent.authorNumber);
                    String parentDisplay = parentLiveName != null ? parentLiveName : parent.authorName;
                    PhoneUi.setText(cmd, PhoneUi.child(row, Tuiter.SEL_POST_REPLYING_TO),
                            "Replying to @" + parentDisplay + ": " + snippet);
                } else {
                    // Parent was trimmed from the feed — show generic indicator
                    PhoneUi.setVisible(cmd, PhoneUi.child(row, Tuiter.SEL_POST_REPLYING_TO_ROW), true);
                    PhoneUi.setText(cmd, PhoneUi.child(row, Tuiter.SEL_POST_REPLYING_TO),
                            "Replying to a post");
                }
            } else {
                PhoneUi.setVisible(cmd, PhoneUi.child(row, Tuiter.SEL_POST_REPLYING_TO_ROW), false);
            }

            String postLiveName = feed.getDisplayNameForNumber(post.authorNumber);
            String postDisplay = postLiveName != null ? postLiveName : post.authorName;
            PhoneUi.setText(cmd, PhoneUi.child(row, Tuiter.SEL_POST_AUTHOR), postDisplay);
            PhoneUi.setText(cmd, PhoneUi.child(row, Tuiter.SEL_POST_TIME), relativeTime(post.timestamp));
            PhoneUi.setText(cmd, PhoneUi.child(row, Tuiter.SEL_POST_BODY), post.body);

            // Like — plain ASCII count, no emoji
            PhoneUi.setText(cmd, PhoneUi.child(row, Tuiter.SEL_POST_LIKES),
                    String.valueOf(post.likeCount()));
            PhoneUi.bindAction(evb, PhoneUi.child(row, Tuiter.SEL_POST_LIKE_BTN),
                    Tuiter.ACTION_LIKE, PhoneUi.params(Tuiter.PARAM_POST_ID, post.id));

            // Reply count
            PhoneUi.setText(cmd, PhoneUi.child(row, Tuiter.SEL_POST_REPLY_COUNT),
                    String.valueOf(post.replyCount));
            PhoneUi.bindAction(evb, PhoneUi.child(row, Tuiter.SEL_POST_REPLY_BTN),
                    Tuiter.ACTION_REPLY, PhoneUi.params(Tuiter.PARAM_POST_ID, post.id));

            // Retuit — plain ASCII count, no emoji
            PhoneUi.setText(cmd, PhoneUi.child(row, Tuiter.SEL_POST_RETUIT_COUNT),
                    String.valueOf(post.retuitCount()));
            PhoneUi.bindAction(evb, PhoneUi.child(row, Tuiter.SEL_POST_RETUIT_BTN),
                    Tuiter.ACTION_RETUIT, PhoneUi.params(Tuiter.PARAM_POST_ID, post.id));

            // Author profile
            PhoneUi.bindAction(evb, PhoneUi.child(row, Tuiter.SEL_POST_AUTHOR_BTN),
                    Tuiter.ACTION_VIEW_PROFILE, PhoneUi.params(Tuiter.PARAM_AUTHOR, post.authorNumber));

            idx++;
        }
    }

    // ── Edit Profile rendering ──────────────────────────────────────────────

    private void renderEditProfile(PhoneAppContext ctx,
                                   UICommandBuilder cmd, UIEventBuilder evb) {
        // Header
        PhoneUi.setText(cmd, Tuiter.SEL_HEADER_TITLE, "Edit Profile");
        PhoneUi.setVisible(cmd, Tuiter.SEL_HEADER_BACK, true);
        PhoneUi.setVisible(cmd, Tuiter.SEL_HEADER_ACTION, false);
        PhoneUi.bindBack(evb, Tuiter.SEL_HEADER_BACK);

        // Hide feed-only chrome
        PhoneUi.setVisible(cmd, Tuiter.SEL_HEADER_SUBTITLE_BAR, false);
        PhoneUi.setVisible(cmd, Tuiter.SEL_BOTTOM_BAR, false);

        // View visibility — only EditHolder visible
        PhoneUi.setVisible(cmd, Tuiter.SEL_FEED_HOLDER, false);
        PhoneUi.setVisible(cmd, Tuiter.SEL_COMPOSE_HOLDER, false);
        PhoneUi.setVisible(cmd, Tuiter.SEL_PROFILE_HOLDER, false);
        PhoneUi.setVisible(cmd, Tuiter.SEL_EDIT_HOLDER, true);

        // Pre-fill current values from ECS component
        TuiterProfileComponent profile = ctx.getStore()
                .getComponent(ctx.getRef(), TuiterProfileComponent.getComponentType());
        if (profile != null) {
            cmd.set(Tuiter.SEL_EDIT_NAME_INPUT_VALUE, profile.getDisplayName());
            cmd.set(Tuiter.SEL_EDIT_BIO_INPUT_VALUE, profile.getBio());
        }

        // Show validation error if one was stored
        String error = ctx.getState(Tuiter.STATE_EDIT_ERROR);
        if (error != null && !error.isBlank()) {
            PhoneUi.setText(cmd, Tuiter.SEL_EDIT_ERROR, error);
        } else {
            PhoneUi.setText(cmd, Tuiter.SEL_EDIT_ERROR, "");
        }

        // Save button — captures both display name AND bio via raw EventData
        EventData saveData = EventData.of("Action", Tuiter.ACTION_EDIT_PROFILE_SAVE)
                .append("@" + Tuiter.PARAM_NEW_DISPLAY_NAME, Tuiter.SEL_EDIT_NAME_INPUT_VALUE)
                .append("@" + Tuiter.PARAM_NEW_BIO, Tuiter.SEL_EDIT_BIO_INPUT_VALUE);
        evb.addEventBinding(CustomUIEventBindingType.Activating,
                Tuiter.SEL_EDIT_SAVE_BTN, saveData, false);

        // Cancel button
        PhoneUi.bindAction(evb, Tuiter.SEL_EDIT_CANCEL_BTN, Tuiter.ACTION_EDIT_PROFILE_CANCEL);
    }

    // ── Event handling ─────────────────────────────────────────────────────────

    @Override
    public boolean handleEvent(PhoneAppContext ctx, PhoneEvent event,
                               UICommandBuilder cmd, UIEventBuilder evb) {
        String action = event.getAction();
        String myNumber = ctx.getPhoneNumber();
        SyncChannelHandle<TuiterFeedState> channel = ctx.channel(FEED, Tuiter.FEED_CHANNEL_ID);

        LOGGER.at(Level.FINE).log("[TuiterApp] action=%s phone=%s", action, myNumber);

        // ── Compose (switch to compose view) ────────────────────────────────
        if (Tuiter.ACTION_COMPOSE.equals(action)) {
            setState(ctx, State.COMPOSE);
            build(ctx, cmd, evb);
            return true;
        }

        // ── Post (submit new tuite) ─────────────────────────────────────────
        if (Tuiter.ACTION_POST.equals(action)) {
            String body = event.getParam(Tuiter.PARAM_POST_BODY);
            if (body == null || body.isBlank()) {
                build(ctx, cmd, evb);
                return true;
            }
            String trimmed = body.trim();
            if (trimmed.length() > Tuiter.MAX_POST_LENGTH) {
                trimmed = trimmed.substring(0, Tuiter.MAX_POST_LENGTH);
            }

            // Resolve display name from profile component (final copy for lambdas)
            final String resolvedDisplayName;
            TuiterProfileComponent myProfile = ctx.getStore()
                    .getComponent(ctx.getRef(), TuiterProfileComponent.getComponentType());
            if (myProfile != null && !myProfile.getDisplayName().isBlank()) {
                resolvedDisplayName = myProfile.getDisplayName();
            } else {
                resolvedDisplayName = myNumber;
            }

            // Check if this is a reply
            String parentId = ctx.getState(Tuiter.STATE_PARENT_ID);
            ctx.clearState(Tuiter.STATE_PARENT_ID);

            String id = System.currentTimeMillis() + "_" + myNumber;
            TuiterPost post;
            if (parentId != null && !parentId.isBlank()) {
                post = new TuiterPost(id, myNumber, resolvedDisplayName, trimmed, System.currentTimeMillis(), parentId);
                channel.update(state -> state.incrementReplyCount(parentId));
                LOGGER.at(Level.INFO).log("[TuiterApp] reply to=%s id=%s", parentId, id);
            } else {
                post = new TuiterPost(id, myNumber, resolvedDisplayName, trimmed, System.currentTimeMillis());
            }

            channel.update(state -> state.addPost(post));
            // Ensure the reverse display-name map is populated for this author
            channel.update(state -> state.setDisplayNameForNumber(myNumber, resolvedDisplayName));

            // ── Notify followers of the new post ──────────────────────────
            String[] authorFollowers = channel.state().followers.get(myNumber);
            if (authorFollowers != null && authorFollowers.length > 0) {
                String snippet = trimmed.length() > 80 ? trimmed.substring(0, 80) + "..." : trimmed;
                PhoneNotification notification = PhoneNotification
                        .info(Message.raw("New Tuite").color("#46a89f"),
                                Message.raw("@" + resolvedDisplayName + ": " + snippet))
                        .withSound("Notification_Message_Received");
                for (String followerNumber : authorFollowers) {
                    try {
                        // Priority 1: phone UI is open → toast + sound + live push capable
                        PhoneRegistry.OnlineEntry followerEntry =
                                PhoneRegistry.getOnlineEntry(followerNumber);
                        if (followerEntry != null) {
                            PhoneNotifications.send(
                                    followerEntry.playerRef(),
                                    followerEntry.ref(),
                                    followerEntry.store(),
                                    notification);
                            continue;
                        }
                        // Priority 2: connected but phone closed → toast only
                        PlayerRef followerPlayer =
                                TuiterPlugin.getPlayerByPhoneNumber(followerNumber);
                        if (followerPlayer != null) {
                            PhoneNotifications.send(followerPlayer, notification);
                        }
                    } catch (Exception e) {
                        LOGGER.atWarning().withCause(e)
                                .log("[TuiterApp] Failed to notify follower %s", followerNumber);
                    }
                }
            }

            setState(ctx, State.FEED);
            build(ctx, cmd, evb);
            LOGGER.at(Level.INFO).log("[TuiterApp] posted by=%s id=%s", myNumber, id);
            return true;
        }

        // ── Like / Unlike ───────────────────────────────────────────────────
        if (Tuiter.ACTION_LIKE.equals(action)) {
            String postId = event.getParam(Tuiter.PARAM_POST_ID);
            if (postId != null && !postId.isBlank()) {
                channel.update(state -> state.toggleLike(postId, myNumber));
            }
            build(ctx, cmd, evb);
            return true;
        }

        // ── Reply (open compose with parent reference) ──────────────────────
        if (Tuiter.ACTION_REPLY.equals(action)) {
            String postId = event.getParam(Tuiter.PARAM_POST_ID);
            if (postId != null && !postId.isBlank()) {
                ctx.setState(Tuiter.STATE_PARENT_ID, postId);
                setState(ctx, State.COMPOSE);
                build(ctx, cmd, evb);
                return true;
            }
            return false;
        }

        // ── Retuit / Un-retuit ──────────────────────────────────────────────
        if (Tuiter.ACTION_RETUIT.equals(action)) {
            String postId = event.getParam(Tuiter.PARAM_POST_ID);
            if (postId != null && !postId.isBlank()) {
                channel.update(state -> state.toggleRetuit(postId, myNumber));
            }
            build(ctx, cmd, evb);
            return true;
        }

        // ── View another user's profile ─────────────────────────────────────
        if (Tuiter.ACTION_VIEW_PROFILE.equals(action)) {
            String author = event.getParam(Tuiter.PARAM_AUTHOR);
            if (author != null && !author.isBlank()) {
                if (author.equals(myNumber)) {
                    setState(ctx, State.PROFILE);
                } else {
                    ctx.setState(Tuiter.STATE_VIEW_USER, author);
                    setState(ctx, State.USER_PROFILE);
                }
                build(ctx, cmd, evb);
                return true;
            }
            return false;
        }

        // ── View own profile ────────────────────────────────────────────────
        if (Tuiter.ACTION_VIEW_MY_PROFILE.equals(action)) {
            setState(ctx, State.PROFILE);
            build(ctx, cmd, evb);
            return true;
        }

        // ── Follow ──────────────────────────────────────────────────────────
        if (Tuiter.ACTION_FOLLOW.equals(action)) {
            String target = event.getParam(Tuiter.PARAM_AUTHOR);
            if (target != null && !target.isBlank() && !target.equals(myNumber)) {
                Store<EntityStore> store = ctx.getStore();
                Ref<EntityStore> ref = ctx.getRef();
                TuiterProfileComponent profile = store.ensureAndGetComponent(
                        ref, TuiterProfileComponent.getComponentType());
                boolean changed = profile.follow(target);
                if (changed) {
                    store.putComponent(ref, TuiterProfileComponent.getComponentType(), profile);
                    // Update global follower count in the feed channel
                    channel.update(state -> state.addFollower(target, myNumber));
                    LOGGER.at(Level.INFO).log("[TuiterApp] %s now following %s", myNumber, target);
                }
            }
            build(ctx, cmd, evb);
            return true;
        }

        // ── Unfollow ────────────────────────────────────────────────────────
        if (Tuiter.ACTION_UNFOLLOW.equals(action)) {
            String target = event.getParam(Tuiter.PARAM_AUTHOR);
            if (target != null && !target.isBlank()) {
                Store<EntityStore> store = ctx.getStore();
                Ref<EntityStore> ref = ctx.getRef();
                TuiterProfileComponent profile = store.ensureAndGetComponent(
                        ref, TuiterProfileComponent.getComponentType());
                boolean changed = profile.unfollow(target);
                if (changed) {
                    store.putComponent(ref, TuiterProfileComponent.getComponentType(), profile);
                    // Remove follower from global tracking in the feed channel
                    channel.update(state -> state.removeFollower(target, myNumber));
                    LOGGER.at(Level.INFO).log("[TuiterApp] %s unfollowed %s", myNumber, target);
                }
            }
            build(ctx, cmd, evb);
            return true;
        }

        // ── Edit profile (switch to edit view) ──────────────────────────────
        if (Tuiter.ACTION_EDIT_PROFILE.equals(action)) {
            ctx.clearState(Tuiter.STATE_EDIT_ERROR);
            setState(ctx, State.EDIT_PROFILE);
            build(ctx, cmd, evb);
            return true;
        }

        // ── Edit profile save ────────────────────────────────────────────────
        if (Tuiter.ACTION_EDIT_PROFILE_SAVE.equals(action)) {
            String newDisplayName = event.getParam(Tuiter.PARAM_NEW_DISPLAY_NAME);
            String newBio = event.getParam(Tuiter.PARAM_NEW_BIO);

            // Validate: display name is required
            if (newDisplayName == null || newDisplayName.isBlank()) {
                ctx.setState(Tuiter.STATE_EDIT_ERROR, "Display name cannot be empty");
                build(ctx, cmd, evb);
                return true;
            }

            String trimmedName = newDisplayName.trim();
            String trimmedBio = newBio != null ? newBio.trim() : "";

            // Check uniqueness across the feed channel
            boolean taken = channel.state().isDisplayNameTaken(trimmedName, myNumber);
            if (taken) {
                ctx.setState(Tuiter.STATE_EDIT_ERROR, "That display name is already taken");
                build(ctx, cmd, evb);
                return true;
            }

            // Read current profile component
            Store<EntityStore> store = ctx.getStore();
            Ref<EntityStore> ref = ctx.getRef();
            TuiterProfileComponent profile = store.ensureAndGetComponent(
                    ref, TuiterProfileComponent.getComponentType());

            // Release old display name from registry
            String oldName = profile.getDisplayName();
            if (oldName != null && !oldName.isBlank()) {
                channel.update(state -> state.releaseDisplayName(oldName));
            }

            // Update profile component
            profile.setDisplayName(trimmedName);
            profile.setBio(trimmedBio);
            store.putComponent(ref, TuiterProfileComponent.getComponentType(), profile);

            // Claim new display name in registry
            if (!trimmedName.equals(myNumber)) {
                channel.update(state -> state.claimDisplayName(trimmedName, myNumber));
            }

            // Update reverse display-name lookup map
            channel.update(state -> state.setDisplayNameForNumber(myNumber, trimmedName));

            LOGGER.at(Level.INFO).log("[TuiterApp] profile updated %s name=%s bio=%s",
                    myNumber, trimmedName, trimmedBio);

            ctx.clearState(Tuiter.STATE_EDIT_ERROR);
            setState(ctx, State.PROFILE);
            build(ctx, cmd, evb);
            return true;
        }

        // ── Edit profile cancel ───────────────────────────────────────────────
        if (Tuiter.ACTION_EDIT_PROFILE_CANCEL.equals(action)) {
            ctx.clearState(Tuiter.STATE_EDIT_ERROR);
            setState(ctx, State.PROFILE);
            build(ctx, cmd, evb);
            return true;
        }

        // ── Back navigation ─────────────────────────────────────────────────
        if (PhoneEventActions.BACK.equals(action)) {
            switch (getState(ctx)) {
                case COMPOSE, USER_PROFILE, PROFILE, EDIT_PROFILE -> {
                    ctx.clearState(Tuiter.STATE_VIEW_USER);
                    ctx.clearState(Tuiter.STATE_PARENT_ID);
                    ctx.clearState(Tuiter.STATE_EDIT_ERROR);
                    setState(ctx, State.FEED);
                    build(ctx, cmd, evb);
                    return true;
                }
                default -> {
                    return false; // let shell handle it (close app)
                }
            }
        }

        return false;
    }

    // ── Helpers ────────────────────────────────────────────────────────────────

    /**
     * Returns a human-readable relative timestamp string.
     * E.g. "2m ago", "1h ago", "3d ago".
     */
    private static String relativeTime(long timestamp) {
        long now = System.currentTimeMillis();
        long diff = now - timestamp;
        if (diff < 0) return "now";
        long seconds = diff / 1000;
        if (seconds < 60) return seconds + "s ago";
        long minutes = seconds / 60;
        if (minutes < 60) return minutes + "m ago";
        long hours = minutes / 60;
        if (hours < 24) return hours + "h ago";
        long days = hours / 24;
        if (days < 7) return days + "d ago";
        long weeks = days / 7;
        if (weeks < 52) return weeks + "w ago";
        long years = days / 365;
        return years + "y ago";
    }
}
