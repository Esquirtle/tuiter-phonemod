package esq.tuiter.app.helpers;

/**
 * Selector, asset-path, and action constants for the Tuiter UI.
 *
 * <p>Pure constants, referenced by {@link esq.tuiter.app.TuiterApp}
 * so every Tuiter string lives in exactly one place.
 *
 * <p>Tuiter uses a <em>single-root</em> layout ({@code Main.ui}): the
 * same document owns the feed, compose, and profile views. The app
 * switches between them by toggling child visibility and re-filling
 * {@link #SEL_FEED_LIST} / {@link #SEL_PROFILE_POSTS} — it never
 * replaces the shell content area.
 */
public final class Tuiter {

    private Tuiter() {}

    // ── UI file paths ─────────────────────────────────────────────────────────

    /** Home-screen app button. */
    public static final String APP_BUTTON_UI = "Pages/Phone/Tuiter/AppButton.ui";
    /** Main app root layout (contains all views). */
    public static final String MAIN_UI = "Pages/Phone/Tuiter/Main.ui";
    /** One post entry in the feed list. */
    public static final String POST_ENTRY_UI = "Pages/Phone/Tuiter/TuiterPostEntry.ui";
    /** One reply entry nested inside a parent post. */
    public static final String REPLY_ENTRY_UI = "Pages/Phone/Tuiter/TuiterReplyEntry.ui";

    // ── Header (shared by all views) ─────────────────────────────────────────

    /** Title label; shows "Tuiter" in feed, author name in profile, etc. */
    public static final String SEL_HEADER_TITLE = "#TuiterHeader #HeaderTitle.Text";
    /** Back button — visible in compose and profile views. */
    public static final String SEL_HEADER_BACK = "#TuiterHeader #BackButton";
    /** Action button — compose new post in feed, edit profile in profile view. */
    public static final String SEL_HEADER_ACTION = "#TuiterHeader #ActionButton";

    // ── Header subtitle (feed only) ─────────────────────────────────────────

    /** Subtitle label under the header — visible only on feed view. */
    public static final String SEL_HEADER_SUBTITLE = "#HeaderSubtitleBar #HeaderSubtitle.Text";
    /** Subtitle bar container (for visibility toggling). */
    public static final String SEL_HEADER_SUBTITLE_BAR = "#HeaderSubtitleBar";

    // ── Bottom bar (feed only) ──────────────────────────────────────────────

    /** Bottom bar container. */
    public static final String SEL_BOTTOM_BAR = "#TuiterBottomBar";
    /** Profile button in the bottom bar. */
    public static final String SEL_BOTTOM_PROFILE_BTN = "#BottomProfileBtn";
    /** Post button in the bottom bar. */
    public static final String SEL_BOTTOM_POST_BTN = "#BottomPostBtn";

    // ── Themeable root surfaces ───────────────────────────────────────────────

    public static final String SEL_HEADER = "#TuiterHeader";
    public static final String SEL_PANEL = "#TuiterPanel";

    // ── Feed view ────────────────────────────────────────────────────────────

    /** Scrolling list that holds post entries (visible in FEED state). Themeable (role: appContent). */
    public static final String SEL_FEED_LIST = "#TuiterFeed";
    /** Empty-state label shown when there are no posts. */
    public static final String SEL_FEED_EMPTY = "#TuiterFeedEmpty";

    // Post-entry children (relative to an appended POST_ENTRY_UI row).
    /** Author name label. */
    public static final String SEL_POST_AUTHOR = "#Author.Text";
    /** Relative timestamp label. */
    public static final String SEL_POST_TIME = "#Time.Text";
    /** Post body text. */
    public static final String SEL_POST_BODY = "#Body.Text";
    /** Like count label. */
    public static final String SEL_POST_LIKES = "#Likes.Text";
    /** Like/unlike button. */
    public static final String SEL_POST_LIKE_BTN = "#LikeButton";
    /** Reply button. */
    public static final String SEL_POST_REPLY_BTN = "#ReplyButton";
    /** Reply count label. */
    public static final String SEL_POST_REPLY_COUNT = "#Replies.Text";
    /** Retuit (retweet) button. */
    public static final String SEL_POST_RETUIT_BTN = "#RetuitButton";
    /** Retuit count label. */
    public static final String SEL_POST_RETUIT_COUNT = "#Retuits.Text";
    /** Author profile button (tap to view profile). */
    public static final String SEL_POST_AUTHOR_BTN = "#AuthorButton";

    // ── Post-entry indicators (profile: retweet badge + reply context) ────

    /** Retweet indicator container row (for visibility toggling). */
    public static final String SEL_POST_RETUITED_BY_ROW = "#RetuitedByRow";
    /** Retweet indicator label — shows "Retuited" or similar text. */
    public static final String SEL_POST_RETUITED_BY = "#RetuitedBy.Text";
    /** Reply context container row (for visibility toggling). */
    public static final String SEL_POST_REPLYING_TO_ROW = "#ReplyingToRow";
    /** Reply context label — shows "Replying to @author: snippet". */
    public static final String SEL_POST_REPLYING_TO = "#ReplyingTo.Text";

    // ── Reply-entry children (relative to an appended REPLY_ENTRY_UI row) ───

    /** Scroll list inside a post entry where replies are appended. */
    public static final String SEL_REPLIES_LIST = "#RepliesList";
    /** Reply author label. */
    public static final String SEL_REPLY_AUTHOR = "#ReplyAuthor.Text";
    /** Reply relative timestamp. */
    public static final String SEL_REPLY_TIME = "#ReplyTime.Text";
    /** Reply body text. */
    public static final String SEL_REPLY_BODY = "#ReplyBody.Text";

    // ── Compose view ─────────────────────────────────────────────────────────

    /** Text input for new post body. */
    public static final String SEL_COMPOSE_INPUT_VALUE = "#ComposeInput.Value";
    /** Post submission button. */
    public static final String SEL_COMPOSE_POST_BTN = "#ComposePostButton";
    /** Character count label. */
    public static final String SEL_CHAR_COUNT = "#CharCount.Text";

    // ── Profile view ─────────────────────────────────────────────────────────

    /** Profile display name. */
    public static final String SEL_PROFILE_NAME = "#ProfileName.Text";
    /** Profile phone number. */
    public static final String SEL_PROFILE_NUMBER = "#ProfileNumber.Text";
    /** Profile bio text. */
    public static final String SEL_PROFILE_BIO = "#ProfileBio.Text";
    /** Following count label. */
    public static final String SEL_PROFILE_FOLLOWING = "#ProfileFollowing.Text";
    /** Followers count label. */
    public static final String SEL_PROFILE_FOLLOWERS = "#ProfileFollowers.Text";
    /** Follow/unfollow button (visible in USER_PROFILE view). */
    public static final String SEL_PROFILE_FOLLOW_BTN = "#FollowButton";
    /** Post count label. */
    public static final String SEL_PROFILE_POST_COUNT = "#ProfilePostCount.Text";
    /** Scrolling list of user's own posts. */
    public static final String SEL_PROFILE_POSTS = "#ProfilePosts";

    // ── Edit Profile view ────────────────────────────────────────────────────

    /** Edit profile view container. */
    public static final String SEL_EDIT_HOLDER = "#EditHolder";
    /** Display name input field value. */
    public static final String SEL_EDIT_NAME_INPUT_VALUE = "#EditNameInput.Value";
    /** Bio input field value. */
    public static final String SEL_EDIT_BIO_INPUT_VALUE = "#EditBioInput.Value";
    /** Error message label. */
    public static final String SEL_EDIT_ERROR = "#EditError.Text";
    /** Save button. */
    public static final String SEL_EDIT_SAVE_BTN = "#EditSaveBtn";
    /** Cancel button. */
    public static final String SEL_EDIT_CANCEL_BTN = "#EditCancelBtn";

    // ── Visibility holders (view containers) ─────────────────────────────────

    public static final String SEL_FEED_HOLDER = "#FeedHolder";
    public static final String SEL_COMPOSE_HOLDER = "#ComposeHolder";
    public static final String SEL_PROFILE_HOLDER = "#ProfileHolder";

    // ── Action constants ──────────────────────────────────────────────────────

    /** Switch to compose view. */
    public static final String ACTION_COMPOSE = "tuiter_compose";
    /** Submit a new post. Captured param: {@link #PARAM_POST_BODY}. */
    public static final String ACTION_POST = "tuiter_post";
    /** Toggle like on a post. Param: {@link #PARAM_POST_ID}. */
    public static final String ACTION_LIKE = "tuiter_like";
    /** View a user's profile. Param: {@link #PARAM_AUTHOR}. */
    public static final String ACTION_VIEW_PROFILE = "tuiter_view_profile";
    /** View own profile. */
    public static final String ACTION_VIEW_MY_PROFILE = "tuiter_view_my_profile";
    /** Follow a user. Param: {@link #PARAM_AUTHOR}. */
    public static final String ACTION_FOLLOW = "tuiter_follow";
    /** Unfollow a user. Param: {@link #PARAM_AUTHOR}. */
    public static final String ACTION_UNFOLLOW = "tuiter_unfollow";
    /** Reply to a post. Param: {@link #PARAM_POST_ID}. */
    public static final String ACTION_REPLY = "tuiter_reply";
    /** Retuit (retweet) a post. Param: {@link #PARAM_POST_ID}. */
    public static final String ACTION_RETUIT = "tuiter_retuit";
    /** Edit own profile (future). */
    public static final String ACTION_EDIT_PROFILE = "tuiter_edit_profile";
    /** Save profile edits. Captures both display name and bio. */
    public static final String ACTION_EDIT_PROFILE_SAVE = "tuiter_edit_save";
    /** Cancel profile editing. */
    public static final String ACTION_EDIT_PROFILE_CANCEL = "tuiter_edit_cancel";

    // ── Param keys ────────────────────────────────────────────────────────────

    /** Post ID for like/view actions. */
    public static final String PARAM_POST_ID = "PostId";
    /** Author phone number for profile viewing. */
    public static final String PARAM_AUTHOR = "Author";
    /** Captured post body from compose input. */
    public static final String PARAM_POST_BODY = "PostBody";
    /** Parent post ID for replies. */
    public static final String PARAM_PARENT_ID = "ParentId";
    /** New display name from edit profile form. */
    public static final String PARAM_NEW_DISPLAY_NAME = "NewDisplayName";
    /** New bio from edit profile form. */
    public static final String PARAM_NEW_BIO = "NewBio";

    // ── App state keys (stored in PhoneAppContext) ────────────────────────────

    /** Phone number of the user whose profile is being viewed. */
    public static final String STATE_VIEW_USER = "viewUser";
    /** Parent post ID when composing a reply. */
    public static final String STATE_PARENT_ID = "parentId";
    /** Error message stored during edit profile validation. */
    public static final String STATE_EDIT_ERROR = "editError";

    // ── Constants ────────────────────────────────────────────────────────────

    /** Maximum length of a post body. */
    public static final int MAX_POST_LENGTH = 280;

    /** The single feed channel ID. */
    public static final String FEED_CHANNEL_ID = "global";
}
