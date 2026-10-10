package org.flowengine.okr.domain.enums;

/**
 * KR 指标方向。
 * 20261010-chenweihua：决定进度公式的符号方向。
 *
 * <p>为什么不用「统一取绝对值」的做法：成本、缺陷数这类 KR 的达成意味着数值<b>下降</b>，
 * 若统一按 increase 算，成本从 100 降到 50 会被算成「进度 50%」——恰好算对了；
 * 但它一旦涨到 150 会算出 150%，被进度条封顶成「已达成」，方向反了却看不出错。
 * 显式声明方向才能在倒退时正确判 0。
 */
public enum KrDirectionEnum {

    /** 越大越好（营收、用户数） */
    INCREASE("increase", "正向"),
    /** 越小越好（成本、缺陷数、响应时长） */
    DECREASE("decrease", "逆向"),
    /** 维持在区间内（可用率、满意度） */
    MAINTAIN("maintain", "保持");

    private final String code;
    private final String label;

    KrDirectionEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 未知值按正向处理：正向是默认语义，且判错只会让进度偏保守而非虚高 */
    public static KrDirectionEnum ofCode(String code) {
        for (KrDirectionEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return INCREASE;
    }
}
