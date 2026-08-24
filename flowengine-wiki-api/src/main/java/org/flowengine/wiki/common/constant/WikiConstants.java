package org.flowengine.wiki.common.constant;

/**
 * 知识库常量
 */
public class WikiConstants {

    /** 词条状态 */
    public static final String STATUS_DRAFT = "draft";
    public static final String STATUS_PUBLISHED = "published";
    public static final String STATUS_DELETED = "deleted";

    /** 审核状态 */
    public static final String AUDIT_PENDING = "pending";
    public static final String AUDIT_APPROVED = "approved";
    public static final String AUDIT_REJECTED = "rejected";

    /** 置顶/精华状态 */
    public static final String YES = "1";
    public static final String NO = "0";

    /** 缓存Key前缀 */
    public static final String CACHE_KEY_ARTICLE = "wiki:article:";
    public static final String CACHE_KEY_ARTICLE_LIST = "wiki:article:list:";
    public static final String CACHE_KEY_CATEGORY = "wiki:category:";
    public static final String CACHE_KEY_HOT = "wiki:hot";
    public static final String CACHE_KEY_LATEST = "wiki:latest";
    public static final String CACHE_KEY_CONTRIBUTOR = "wiki:contributor:";

    /** 缓存超时时间(分钟) */
    public static final long CACHE_TTL_SHORT = 5L;
    public static final long CACHE_TTL_MEDIUM = 30L;
    public static final long CACHE_TTL_LONG = 120L;

    /** 默认分页参数 */
    public static final int DEFAULT_PAGE_NO = 1;
    public static final int DEFAULT_PAGE_SIZE = 12;
    public static final int MAX_PAGE_SIZE = 100;

    /** 贡献度积分计算 */
    public static final int SCORE_PER_ENTRY = 10;
    public static final int SCORE_PER_EDIT = 2;
    public static final int SCORE_PER_LIKE = 1;
    public static final int SCORE_PER_FAVORITE = 1;
}
