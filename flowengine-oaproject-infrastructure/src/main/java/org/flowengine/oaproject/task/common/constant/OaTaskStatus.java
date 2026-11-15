package org.flowengine.oaproject.task.common.constant;

/**
 * 协同任务状态机常量（9 态，B-P0-01）
 *
 * <p>状态流转（非经允许禁止跳跃：除"已结束/已取消/已暂停"旁路外采用顺序流转）：
 * <pre>
 *   草稿(1) → 待开始(2) → 进行中(3) → 待提交(4) → 待验收(5) → 已完成(6)
 *   旁路暂停(7)：进行中 ↔ 暂停     取消(8)：草稿/待开始/进行中 → 已取消
 *   结束作废(9)：任意非完成态(可强制结束,填原因)
 *   重开：已完成(6) → 进行中(3)（20261115-chenweihua：原 COMPLETED 出边全禁导致
 *   /unfinish 必然抛「非法状态流转」；重开是合法业务动作，取消/作废仍为终态）
 * </pre>
 *
 * @author 陈伟华
 * @since JDK 25
 */
public final class OaTaskStatus {

    /** 草稿 */
    public static final int DRAFT = 1;
    /** 待开始 */
    public static final int PENDING = 2;
    /** 进行中 */
    public static final int IN_PROGRESS = 3;
    /** 待提交 */
    public static final int SUBMITTED = 4;
    /** 待验收 */
    public static final int ACCEPTING = 5;
    /** 已完成 */
    public static final int COMPLETED = 6;
    /** 已暂停 */
    public static final int PAUSED = 7;
    /** 已取消 */
    public static final int CANCELLED = 8;
    /** 已结束(作废) */
    public static final int CLOSED = 9;

    private OaTaskStatus() {
    }

    /**
     * 状态名称映射（供前端展示）
     */
    public static String nameOf(Integer status) {
        if (status == null) {
            return "";
        }
        return switch (status) {
            case DRAFT -> "草稿";
            case PENDING -> "待开始";
            case IN_PROGRESS -> "进行中";
            case SUBMITTED -> "待提交";
            case ACCEPTING -> "待验收";
            case COMPLETED -> "已完成";
            case PAUSED -> "已暂停";
            case CANCELLED -> "已取消";
            case CLOSED -> "已结束";
            default -> "未知";
        };
    }

    /**
     * 是否允许由当前状态流转到目标状态（域内校验，防止非法跳跃）。
     *
     * @param from 当前状态
     * @param to   目标状态
     */
    public static boolean canTransition(Integer from, Integer to) {
        if (from == null || to == null || from.equals(to)) {
            return false;
        }
        return switch (from) {
            case DRAFT -> to == PENDING || to == CANCELLED || to == CLOSED;
            case PENDING -> to == IN_PROGRESS || to == CANCELLED || to == CLOSED;
            case IN_PROGRESS -> to == SUBMITTED || to == PAUSED || to == CANCELLED || to == CLOSED;
            case SUBMITTED -> to == ACCEPTING || to == IN_PROGRESS || to == CLOSED;
            case ACCEPTING -> to == COMPLETED || to == IN_PROGRESS || to == CLOSED;
            case PAUSED -> to == IN_PROGRESS || to == CLOSED;
            case COMPLETED -> to == IN_PROGRESS;
            case CANCELLED, CLOSED -> false;
            default -> false;
        };
    }
}