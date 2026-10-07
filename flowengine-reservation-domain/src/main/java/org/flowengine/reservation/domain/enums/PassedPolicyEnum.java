package org.flowengine.reservation.domain.enums;

/**
 * 过号处理策略枚举
 * 20261007-chenweihua：依据功能方案 §5.6 定义。
 *
 * <p>过号 ≠ 爽约：过号是「人已到但错过叫号/签到窗口」，爽约是「人没来」。
 * 两者的处理代价完全不同——爽约要进限制名单，过号不该惩罚用户，所以必须分开建模。
 */
public enum PassedPolicyEnum {

    /** 重排末位：回到队列尾部继续叫号（政务大厅、医院分诊默认） */
    REQUEUE("requeue", "重排末位"),
    /** 作废：直接置已过号终态，需用户重新预约 */
    VOID("void", "作废"),
    /** 改约：引导用户改到新时段 */
    RESCHEDULE("reschedule", "改约");

    private final String code;
    private final String label;

    PassedPolicyEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }
}