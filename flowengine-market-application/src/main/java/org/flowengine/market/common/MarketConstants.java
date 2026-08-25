package org.flowengine.market.common;

/**
 * 市场模块常量
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class MarketConstants {

    private MarketConstants() {}

    // ==================== 限流 ====================
    public static final String RATE_LIMIT_DEFAULT = "default";

    // ==================== 缓存 Key ====================
    public static final String CACHE_KEY_FORUM = "forum:";
    public static final String CACHE_KEY_NOTICE = "notice:";
    public static final String CACHE_KEY_COURSE = "course:";
    public static final String CACHE_KEY_QUESTION = "question:";
    public static final String CACHE_KEY_TENDER = "tender:";
    public static final String CACHE_KEY_BOOK = "book:";
    public static final String CACHE_KEY_ENTRY = "entry:";
    public static final String CACHE_KEY_APP = "app:";
    public static final String CACHE_KEY_CATEGORY = "category:";
    public static final String CACHE_KEY_RANKING = "ranking:";

    // ==================== 锁 Key ====================
    public static final String LOCK_BOOK_FAVORITE = "lock:book:favorite:";
    public static final String LOCK_BOOK_DOWNLOAD = "lock:book:download:";
    public static final String LOCK_WIKI_UPDATE = "lock:wiki:update:";
    public static final String LOCK_TENDER_UPDATE = "lock:tender:update:";
    public static final String LOCK_TENDER_DELETE = "lock:tender:delete:";
    public static final String LOCK_TENDER_FAVORITE = "lock:tender:favorite:";
    public static final String LOCK_APP_DOWNLOAD = "lock:app:download:";

    // ==================== 论坛帖子锁 Key ====================
    public static final String LOCK_FORUM_POST_CREATE = "lock:forum:post:create:";
    public static final String LOCK_FORUM_POST_REPLY = "lock:forum:post:reply:";
    public static final String LOCK_FORUM_POST_VIEW = "lock:forum:post:view:";

    // ==================== 排序方式 ====================
    public static final String SORT_BY_NEW = "new";
    public static final String SORT_BY_HOT = "hot";
    public static final String SORT_BY_UNANSWERED = "unanswered";

    // ==================== 状态常量 ====================
    // 问答状态
    public static final int QUESTION_STATUS_PUBLISHED = 1;
    public static final int QUESTION_STATUS_DRAFT = 0;
    public static final int QUESTION_STATUS_DELETED = -1;
    public static final int ANSWER_STATUS_PUBLISHED = 1;
    public static final int ANSWER_STATUS_ACCEPTED = 2;
    public static final int ANSWER_STATUS_DELETED = -1;

    // App 状态
    public static final int APP_STATUS_PUBLISHED = 1;
    public static final int APP_STATUS_PENDING = 0;
    public static final int APP_STATUS_REJECTED = -1;

    // 课程状态
    public static final int COURSE_STATUS_PUBLISHED = 1;
    public static final int COURSE_STATUS_DRAFT = 0;

    // 百科状态
    public static final int WIKI_STATUS_PUBLISHED = 1;
    public static final int WIKI_STATUS_DRAFT = 0;

    // 招标状态
    public static final int TENDER_STATUS_PENDING = 0;
    public static final int TENDER_STATUS_REGISTRATION = 1;
    public static final int BID_STATUS_PENDING = 0;
}
