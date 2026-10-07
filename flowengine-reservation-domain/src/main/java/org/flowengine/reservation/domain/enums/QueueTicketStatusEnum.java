package org.flowengine.reservation.domain.enums;

/**
 * 排队叫号票状态枚举。
 * 20261007-chenweihua：叫号大屏与叫号接口共用这四个状态。
 *
 * <p>passed（过号）与 done（完成）必须分开：过号是「叫了没来」，完成是「办完了」，
 * 前者要按策略重排或作废，后者要腾出窗口。合成一个状态会让大屏无法回答
 * 「3 号为什么又出现在屏幕上」这类最常被问的问题。
 */
public enum QueueTicketStatusEnum {

    /** 等待叫号 */
    WAITING("waiting", "等待中"),
    /** 当前正在呼叫 */
    CALLING("calling", "呼叫中"),
    /** 已过号，等待按策略处理 */
    PASSED("passed", "已过号"),
    /** 业务办理完成 */
    DONE("done", "已完成");

    private final String code;
    private final String label;

    QueueTicketStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 仍占队列位次的状态：过号若按重排策略处理会回到 waiting */
    public boolean isQueued() {
        return this == WAITING || this == CALLING;
    }
}
