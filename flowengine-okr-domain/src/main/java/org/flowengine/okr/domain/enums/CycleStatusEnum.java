package org.flowengine.okr.domain.enums;

/**
 * 周期状态机。
 * 20261010-chenweihua：方案 §4 M1「状态机、归档只读」。
 *
 * <p>四态<b>单向不可逆</b>：draft → active → scoring → archived。
 * 归档后全周期只读，这是「历史季度不可篡改」的落地方式。
 * 允许回退会让「上季度数据被改」这类问题永远无法排查 —— 因为无法证明改动发生在归档后。
 */
public enum CycleStatusEnum {

    /** 草稿：可增删改目标，不对全员可见 */
    DRAFT("draft", "草稿"),
    /** 进行中：可打卡、可建目标 */
    ACTIVE("active", "进行中"),
    /** 评分中：停止新建，进入评分定稿 */
    SCORING("scoring", "评分中"),
    /** 已归档：全周期只读 */
    ARCHIVED("archived", "已归档");

    private final String code;
    private final String label;

    CycleStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static CycleStatusEnum ofCode(String code) {
        for (CycleStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return DRAFT;
    }

    /**
     * 判断能否从当前状态流转到目标状态。
     * 20261010-chenweihua：只允许前进一步或原地不动，禁止跳跃（draft 直接进 scoring）
     * 与回退。实现写在枚举上而非服务层，是为了让「状态机」这件事有单一可信来源 ——
     * 服务层各写一遍 if 必然出现两处口径不一致。
     *
     * @param target 目标状态
     * @return true 允许流转
     */
    public boolean canTransitionTo(CycleStatusEnum target) {
        if (target == null || target == this) {
            return target == this;
        }
        return target.ordinal() == this.ordinal() + 1;
    }

    /** 归档态是否只读：任何写操作前先问这个，而不是在每处硬编码比较字符串 */
    public boolean isReadOnly() {
        return this == ARCHIVED;
    }
}
