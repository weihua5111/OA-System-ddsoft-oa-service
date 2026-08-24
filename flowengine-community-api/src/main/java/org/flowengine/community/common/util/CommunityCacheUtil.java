package org.flowengine.community.common.util;

import org.flowengine.community.config.CommunityRedisConfig;

/**
 * 社区模块缓存Key工具类
 * <p>
 * 对齐《SpringBoot 大型企业后台高性能架构约束文档》第四章4.3节要求：
 * - 缓存Key遵循规范：community:业务域:主键
 * </p>
 */
public class CommunityCacheUtil {

    private CommunityCacheUtil() {}

    // ==================== 文章 ====================

    public static String articleDetailKey(Long id) {
        return CommunityRedisConfig.CACHE_ARTICLE + "detail:" + id;
    }

    public static String articleListKey(String keyword, Long columnId, int pageNo, int pageSize) {
        return CommunityRedisConfig.CACHE_ARTICLE + "list:" + columnId + ":" + keyword + ":" + pageNo + ":" + pageSize;
    }

    public static String articleHotKey(Long moduleId, int limit) {
        return CommunityRedisConfig.CACHE_ARTICLE + "hot:" + moduleId + ":" + limit;
    }

    // ==================== 评论 ====================

    public static String commentListKey(Long articleId, int pageNo, int pageSize) {
        return CommunityRedisConfig.CACHE_COMMENT + "list:" + articleId + ":" + pageNo + ":" + pageSize;
    }

    public static String commentCountKey(Long articleId) {
        return CommunityRedisConfig.CACHE_COMMENT + "count:" + articleId;
    }

    // ==================== 问答 ====================

    public static String questionDetailKey(Long id) {
        return CommunityRedisConfig.CACHE_QUESTION + "detail:" + id;
    }

    public static String questionListKey(String keyword, Long columnId, int pageNo, int pageSize) {
        return CommunityRedisConfig.CACHE_QUESTION + "list:" + columnId + ":" + keyword + ":" + pageNo + ":" + pageSize;
    }

    public static String answerListKey(Long questionId) {
        return CommunityRedisConfig.CACHE_QUESTION + "answer:" + questionId;
    }

    // ==================== 投票 ====================

    public static String voteDetailKey(Long id) {
        return CommunityRedisConfig.CACHE_VOTE + "detail:" + id;
    }

    public static String voteActiveKey() {
        return CommunityRedisConfig.CACHE_VOTE + "active";
    }

    // ==================== 活动 ====================

    public static String activityDetailKey(Long id) {
        return CommunityRedisConfig.CACHE_ACTIVITY + "detail:" + id;
    }

    public static String activityListKey(String keyword, String status, int pageNo, int pageSize) {
        return CommunityRedisConfig.CACHE_ACTIVITY + "list:" + status + ":" + keyword + ":" + pageNo + ":" + pageSize;
    }

    // ==================== 通知 ====================

    public static String noticeListKey(Long userId, int pageNo, int pageSize) {
        return CommunityRedisConfig.CACHE_NOTICE + "list:" + userId + ":" + pageNo + ":" + pageSize;
    }

    public static String noticeUnreadCountKey(Long userId) {
        return CommunityRedisConfig.CACHE_NOTICE + "unread:" + userId;
    }

    // ==================== 用户信息 ====================

    public static String userInfoKey(String userId) {
        return CommunityRedisConfig.CACHE_USER + "info:" + userId;
    }

    public static String userFollowCountKey(String userId) {
        return CommunityRedisConfig.CACHE_USER + "follow:" + userId;
    }

    public static String userFansCountKey(String userId) {
        return CommunityRedisConfig.CACHE_USER + "fans:" + userId;
    }

    // ==================== 问卷/试卷 ====================

    public static String questionnaireDetailKey(Long id) {
        return CommunityRedisConfig.CACHE_QUESTIONNAIRE + "detail:" + id;
    }

    public static String testpaperDetailKey(Long id) {
        return CommunityRedisConfig.CACHE_TESTPAPER + "detail:" + id;
    }

    // ==================== 电子书 ====================

    public static String ebookDetailKey(Long id) {
        return CommunityRedisConfig.CACHE_EBOOK + "detail:" + id;
    }

    public static String ebookListKey(String keyword, String categoryId, int pageNo, int pageSize) {
        return CommunityRedisConfig.CACHE_EBOOK + "list:" + categoryId + ":" + keyword + ":" + pageNo + ":" + pageSize;
    }

    public static String ebookChapterListKey(Long ebookId) {
        return CommunityRedisConfig.CACHE_EBOOK + "chapters:" + ebookId;
    }

    public static String ebookChapterContentKey(Long chapterId) {
        return CommunityRedisConfig.CACHE_EBOOK + "chapter:" + chapterId;
    }

    public static String ebookShelfKey(String userId) {
        return CommunityRedisConfig.CACHE_EBOOK + "shelf:" + userId;
    }

    public static String ebookFavoriteKey(String userId) {
        return CommunityRedisConfig.CACHE_EBOOK + "favorite:" + userId;
    }

    // ==================== 统计 ====================

    public static String statsKey(String statType, String date) {
        return CommunityRedisConfig.CACHE_STATS + statType + ":" + date;
    }

    // ==================== 互动 ====================

    public static String interactionLikeKey(Long articleId) {
        return CommunityRedisConfig.CACHE_INTERACTION + "like:" + articleId;
    }

    public static String interactionFavoriteKey(Long articleId) {
        return CommunityRedisConfig.CACHE_INTERACTION + "favorite:" + articleId;
    }
}
