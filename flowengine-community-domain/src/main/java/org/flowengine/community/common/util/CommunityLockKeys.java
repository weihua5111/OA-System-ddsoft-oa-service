package org.flowengine.community.common.util;

/**
 * 社区分布式锁 key 生成规则。
 *
 * 纯字符串拼接逻辑，不依赖 Redis，放在领域层供应用层与基础设施层共用，
 * 避免应用为了拿 lock key 而依赖基础设施模块。
 */
public final class CommunityLockKeys {

    private CommunityLockKeys() {}

    public static String articleCreateLockKey(String title) {
        return "article:create:" + title.hashCode();
    }

    public static String articleUpdateLockKey(Long id) {
        return "article:update:" + id;
    }

    public static String commentPublishLockKey(Long articleId, String userId) {
        return "comment:publish:" + articleId + ":" + userId;
    }

    public static String questionCreateLockKey(String title) {
        return "question:create:" + title.hashCode();
    }

    public static String voteSubmitLockKey(Long voteId, String userId) {
        return "vote:submit:" + voteId + ":" + userId;
    }

    public static String activityRegisterLockKey(Long activityId, String userId) {
        return "activity:register:" + activityId + ":" + userId;
    }

    public static String activitySigninLockKey(Long activityId, String userId) {
        return "activity:signin:" + activityId + ":" + userId;
    }
}
