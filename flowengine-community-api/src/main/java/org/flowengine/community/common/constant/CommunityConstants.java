package org.flowengine.community.common.constant;

/**
 * 社区模块常量定义
 * <p>
 * 对齐《SpringBoot 大型企业后台高性能架构约束文档》第五章5.3节要求：
 * - 常量需放在本模块专属常量类中
 * </p>
 */
public class CommunityConstants {

    private CommunityConstants() {}

    // ==================== 删除标志 ====================
    /** 正常 */
    public static final String DEL_FLAG_NORMAL = "0";
    /** 删除 */
    public static final String DEL_FLAG_DELETED = "1";

    // ==================== 审核状态 ====================
    /** 待审批 */
    public static final String AUDIT_STATUS_PENDING = "0";
    /** 审批通过 */
    public static final String AUDIT_STATUS_APPROVED = "1";
    /** 审批退回 */
    public static final String AUDIT_STATUS_REJECTED = "2";

    // ==================== 置顶/加精 ====================
    /** 取消置顶 */
    public static final String TOP_FLAG_OFF = "0";
    /** 置顶 */
    public static final String TOP_FLAG_ON = "1";
    /** 取消加精 */
    public static final String ELITE_FLAG_OFF = "0";
    /** 加精 */
    public static final String ELITE_FLAG_ON = "1";

    // ==================== 是/否 ====================
    public static final String YES = "1";
    public static final String NO = "0";

    // ==================== 发布状态 ====================
    /** 未发布 */
    public static final int PUBLISH_STATUS_UNPUBLISHED = 1;
    /** 已发布 */
    public static final int PUBLISH_STATUS_PUBLISHED = 2;
    /** 已开始 */
    public static final int PUBLISH_STATUS_STARTED = 3;
    /** 已结束 */
    public static final int PUBLISH_STATUS_ENDED = 4;

    // ==================== 活动状态 ====================
    public static final String ACTIVITY_STATUS_DRAFT = "draft";
    public static final String ACTIVITY_STATUS_PUBLISHED = "published";
    public static final String ACTIVITY_STATUS_ONGOING = "ongoing";
    public static final String ACTIVITY_STATUS_ENDED = "ended";
    public static final String ACTIVITY_STATUS_CANCELLED = "cancelled";

    // ==================== 活动报名状态 ====================
    public static final String REGISTRATION_STATUS_REGISTERED = "registered";
    public static final String REGISTRATION_STATUS_CANCELLED = "cancelled";
    public static final String REGISTRATION_STATUS_CHECKED_IN = "checked_in";
    public static final String REGISTRATION_STATUS_ATTENDED = "attended";

    // ==================== 活动作品状态 ====================
    public static final String WORK_STATUS_PENDING = "pending";
    public static final String WORK_STATUS_APPROVED = "approved";
    public static final String WORK_STATUS_REJECTED = "rejected";

    // ==================== 互动类型 ====================
    public static final String INTERACTION_TYPE_VIEW = "view";
    public static final String INTERACTION_TYPE_LIKE = "like";
    public static final String INTERACTION_TYPE_FAVORITE = "favorite";
    public static final String INTERACTION_TYPE_FORWARD = "forward";
    public static final String INTERACTION_TYPE_SHARE = "share";
    public static final String INTERACTION_TYPE_COMMENT = "comment";

    // ==================== 通知类型 ====================
    public static final String NOTICE_TYPE_ARTICLE_LIKE = "article_like";
    public static final String NOTICE_TYPE_ARTICLE_COMMENT = "article_comment";
    public static final String NOTICE_TYPE_ARTICLE_FOLLOW = "article_follow";
    public static final String NOTICE_TYPE_ACTIVITY_APPLY = "activity_apply";
    public static final String NOTICE_TYPE_WORK_SUBMIT = "work_submit";
    public static final String NOTICE_TYPE_WORK_AUDIT = "work_audit";
    public static final String NOTICE_TYPE_MENTION = "mention";
    public static final String NOTICE_TYPE_SYSTEM = "system";

    // ==================== 收藏/点赞/关注 操作类型 ====================
    public static final String ACTION_TYPE_LIKE = "1";
    public static final String ACTION_TYPE_UNLIKE = "2";
    public static final String ACTION_TYPE_FAVORITE = "1";
    public static final String ACTION_TYPE_UNFAVORITE = "2";
    public static final String ACTION_TYPE_FOLLOW = "1";
    public static final String ACTION_TYPE_UNFOLLOW = "2";

    // ==================== 粉丝关注状态 ====================
    public static final String FANS_STATUS_PENDING = "0";
    public static final String FANS_STATUS_FOLLOWED = "1";
    public static final String FANS_STATUS_REJECTED = "2";

    // ==================== 分享类型 ====================
    public static final String SHARE_TYPE_INNER = "inner";
    public static final String SHARE_TYPE_WECHAT = "wechat";
    public static final String SHARE_TYPE_FRIEND = "friend";
    public static final String SHARE_TYPE_MORE = "more";

    // ==================== 问卷/试卷题目类型 ====================
    public static final int QUESTION_TYPE_RADIO = 1;
    public static final int QUESTION_TYPE_MULTI = 2;
    public static final int QUESTION_TYPE_JUDGE = 3;
    public static final int QUESTION_TYPE_ESSAY = 4;

    // ==================== 知识库管理权限 ====================
    public static final String MANAGER_AUTH_ELITE = "1";
    public static final String MANAGER_AUTH_TOP = "2";
    public static final String MANAGER_AUTH_DELETE_COMMENT = "3";
    public static final String MANAGER_AUTH_TOP_COMMENT = "4";

    // ==================== 缓存TTL（秒） ====================
    /** 文章详情缓存：30分钟 */
    public static final long CACHE_TTL_ARTICLE_DETAIL = 1800;
    /** 文章列表缓存：5分钟 */
    public static final long CACHE_TTL_ARTICLE_LIST = 300;
    /** 问答详情缓存：10分钟 */
    public static final long CACHE_TTL_QUESTION_DETAIL = 600;
    /** 问答列表缓存：5分钟 */
    public static final long CACHE_TTL_QUESTION_LIST = 300;
    /** 投票缓存：10分钟 */
    public static final long CACHE_TTL_VOTE = 600;
    /** 活动缓存：10分钟 */
    public static final long CACHE_TTL_ACTIVITY = 600;
    /** 用户信息缓存：30分钟 */
    public static final long CACHE_TTL_USER_INFO = 1800;
    /** 通知缓存：5分钟 */
    public static final long CACHE_TTL_NOTICE = 300;
    /** 统计缓存：10分钟 */
    public static final long CACHE_TTL_STATS = 600;

    // ==================== 问卷缓存TTL（秒） ====================
    /** 问卷详情缓存：5分钟（L2 Redis） */
    public static final long CACHE_TTL_QUESTIONNAIRE_DETAIL = 300;
    /** 问卷列表缓存：5分钟 */
    public static final long CACHE_TTL_QUESTIONNAIRE_LIST = 300;
    /** 问卷统计缓存：10分钟 */
    public static final long CACHE_TTL_QUESTIONNAIRE_STATS = 600;

    // ==================== 电子书缓存TTL（秒） ====================
    /** 电子书详情缓存：5分钟（L2 Redis） */
    public static final long CACHE_TTL_EBOOK_DETAIL = 300;
    /** 电子书列表缓存：5分钟 */
    public static final long CACHE_TTL_EBOOK_LIST = 300;
    /** 电子书章节缓存：10分钟 */
    public static final long CACHE_TTL_EBOOK_CHAPTER = 600;

    // ==================== 默认值 ====================
    /** 默认每页条数 */
    public static final Integer DEFAULT_PAGE_SIZE = 20;
    /** 最大每页条数 */
    public static final Integer MAX_PAGE_SIZE = 100;
    /** 默认排序值 */
    public static final Integer DEFAULT_SORT = 0;
}
