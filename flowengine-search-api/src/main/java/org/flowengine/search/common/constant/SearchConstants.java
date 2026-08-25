package org.flowengine.search.common.constant;

/**
 * 搜索模块常量
 *
 * @author 陈伟华
 */
public final class SearchConstants {

    private SearchConstants() {}

    // ========== 搜索类型 ==========
    public static final String SEARCH_TYPE_ALL = "ALL";
    public static final String SEARCH_TYPE_IM = "IM";
    public static final String SEARCH_TYPE_PROJECT = "PROJECT";
    public static final String SEARCH_TYPE_TASK = "TASK";
    public static final String SEARCH_TYPE_MEETING = "MEETING";
    public static final String SEARCH_TYPE_FORM = "FORM";
    public static final String SEARCH_TYPE_DOC = "DOC";

    // ========== 缓存key前缀 ==========
    public static final String CACHE_PREFIX = "search:";
    public static final String CACHE_HISTORY = "history:";
    public static final String CACHE_TRENDING = "trending:";
    public static final String CACHE_FAVORITE = "favorite:";
    public static final String CACHE_SHARE = "share:";
    public static final String CACHE_RESULT = "result:";

    // ========== 缓存过期时间(分钟) ==========
    public static final int CACHE_EXPIRE_SHORT = 1;
    public static final int CACHE_EXPIRE_NORMAL = 5;
    public static final int CACHE_EXPIRE_LONG = 30;

    // ========== 限制 ==========
    public static final int MAX_HISTORY_SIZE = 50;
    public static final int MAX_FAVORITE_SIZE = 100;
    public static final int MAX_SHARE_SIZE = 50;
    public static final int MIN_KEYWORD_LENGTH = 2;
    public static final int MAX_KEYWORD_LENGTH = 500;

    // ========== 分页 ==========
    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAX_PAGE_SIZE = 100;

    // ========== 状态 ==========
    public static final String STATUS_NORMAL = "0";
    public static final String STATUS_DISABLED = "1";
    public static final String READ_STATUS_UNREAD = "0";
    public static final String READ_STATUS_READ = "1";
}
