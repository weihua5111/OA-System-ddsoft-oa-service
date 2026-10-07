package org.flowengine.reservation.domain.enums;

/**
 * 候补状态枚举。
 * 20261007-chenweihua：候补的生命周期是「排队 → 被通知 → 转成订单或超时作废」，
 * offered 这个中间态必须有：递补名额是<b>独占且有时限</b>的，
 * 不标记「已通知」就会被后面的定时任务重复通知同一个人，而首位超时后该给谁也会算错。
 */
public enum WaitingStatusEnum {

    /** 排队中 */
    WAITING("waiting", "排队中"),
    /** 已通知，等待其在 offer_expire_time 前确认 */
    OFFERED("offered", "已通知"),
    /** 已转成正式订单 */
    CONVERTED("converted", "已转订单"),
    /** 超时未确认，顺延下一位 */
    EXPIRED("expired", "已超时"),
    /** 用户主动退出 */
    CANCELLED("cancelled", "已退出");

    private final String code;
    private final String label;

    WaitingStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 只有排队中与已通知的条目占用队列位次，其余不再参与递补 */
    public boolean isActive() {
        return this == WAITING || this == OFFERED;
    }
}
