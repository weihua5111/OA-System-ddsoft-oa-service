package org.flowengine.okr.domain.enums;

/**
 * 信心度（打卡时填写）。
 * 20261010-chenweihua：方案 §4 M4 明确「信心度不惩罚」——它是信号，不是考核项。
 *
 * <p>为什么必须单独成枚举而不是让用户填百分比：数值型信心度会让「我不确定」变成
 * 一个可以被平均、被排名、被考核的数字。一旦有人因为报了 at_risk 而被约谈，
 * 下一次所有人都会报 on_track，风险看板就彻底失效了。
 * 三档枚举把语义固定在「信号」层面。
 */
public enum ConfidenceEnum {

    /** 正常推进 */
    ON_TRACK("on_track", "正常"),
    /** 有风险，需要关注 */
    AT_RISK("at_risk", "有风险"),
    /** 已偏航，需要干预 */
    OFF_TRACK("off_track", "已偏航");

    private final String code;
    private final String label;

    ConfidenceEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 未知值按正常处理，避免脏数据把整个风险看板刷红 */
    public static ConfidenceEnum ofCode(String code) {
        for (ConfidenceEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return ON_TRACK;
    }
}
