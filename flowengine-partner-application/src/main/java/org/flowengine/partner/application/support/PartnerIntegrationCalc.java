package org.flowengine.partner.application.support;

/**
 * 外部集成纯计算（契约 05 卷 §5.9 专项族 integration，真源 demo/integration.ts successRateOf / judgeStatus）。
 * 20261116-chenweihua：纯函数、无状态、不依赖 Spring。
 *
 * <p>成功率 = (syncCount − failCount) / syncCount（0–1）；syncCount 为 0/null 按 1 兜底（无同步视为健康）。
 * 状态判定（口径单一来源 judgeStatus）：未启用 → paused；失败次数 ≥ SYNC_FAIL_DISCONNECT(3) → disconnected；
 * 成功率 &lt; SYNC_SUCCESS_ALERT(0.95) → degraded；否则 connected。
 * 单次手动同步累加 SYNC_BATCH(32) 条（demo syncIntegration 逐字）。
 */
public final class PartnerIntegrationCalc {

    /** 成功率告警线（0–1）：低于该值判定降级（demo SYNC_SUCCESS_ALERT） */
    public static final double SYNC_SUCCESS_ALERT = 0.95;
    /** 同步健康判定：失败次数达到该值判定断开（demo SYNC_FAIL_DISCONNECT） */
    public static final long SYNC_FAIL_DISCONNECT = 3L;
    /** 单次手动同步条数（demo syncIntegration it.syncCount += 32） */
    public static final long SYNC_BATCH = 32L;

    private PartnerIntegrationCalc() {
    }

    /** 接口成功率 0–1（按累计成功/失败次数）；syncCount 0/null → 1 */
    public static double successRateOf(Long syncCount, Long failCount) {
        long total = syncCount == null ? 0L : syncCount;
        if (total == 0L) {
            return 1d;
        }
        long fail = failCount == null ? 0L : failCount;
        return (total - fail) / (double) total;
    }

    /** 接口状态判定（demo judgeStatus 逐字）：paused / disconnected / degraded / connected */
    public static String judgeStatus(Boolean enabled, Long syncCount, Long failCount) {
        if (!Boolean.TRUE.equals(enabled)) {
            return "paused";
        }
        long fail = failCount == null ? 0L : failCount;
        if (fail >= SYNC_FAIL_DISCONNECT) {
            return "disconnected";
        }
        if (successRateOf(syncCount, failCount) < SYNC_SUCCESS_ALERT) {
            return "degraded";
        }
        return "connected";
    }
}
