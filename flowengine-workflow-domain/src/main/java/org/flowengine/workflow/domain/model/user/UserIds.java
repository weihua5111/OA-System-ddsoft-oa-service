package org.flowengine.workflow.domain.model.user;

/**
 * 用户ID纯规则：租户前缀归一化与操作人兜底选择。
 *
 * <p>20261212-chenweihua：归一化原在 TaskSupportService.normalizeUserId，
 * 「登录态优先、传入值兜底」原在 TaskSignService / TaskForwardService /
 * TaskExecutionService 各写一遍。收拢到此保证委托/转发/加签按同一口径
 * 比对 fe_wf_step_sign_user.user_id，避免多套规则漂移导致误判。
 */
public final class UserIds {

    private UserIds() {
    }

    /**
     * 去掉租户前缀（形如 {@code 123:456} → {@code 456}）。
     * 空/空白原样返回；取最后一个冒号之后的部分，冒号在末尾时不截取。
     */
    public static String normalize(String userId) {
        if (userId == null || userId.isBlank()) {
            return userId;
        }
        String pure = userId.trim();
        int idx = pure.lastIndexOf(':');
        if (idx >= 0 && idx < pure.length() - 1) {
            pure = pure.substring(idx + 1);
        }
        return pure;
    }

    /**
     * 操作人兜底：登录态优先，调用方传入值仅在登录态取不到时生效。
     * 都取不到返回 null，由各入口按自己的文案拒绝——判定统一在此，
     * 拒绝文案是不同入口对用户的不同说明，留在调用方。
     */
    public static String firstPresent(String preferred, String fallback) {
        if (preferred != null && !preferred.isBlank()) {
            return preferred;
        }
        if (fallback != null && !fallback.isBlank()) {
            return fallback;
        }
        return null;
    }
}