package org.flowengine.crm.domain.enums;

/**
 * 祝福发送状态（BP-07）。
 *
 * <p>20261102-chenweihua：原型《祝福记录》与《客户关怀》的「祝福发送记录」页签
 * 有一列「发送状态」，此前该列在 fe_crm_customer_care 上没有对应列，
 * 前端只能恒显示「—」。
 *
 * <p><b>没有「发送中」这一档</b>：本项目的发送是落库模拟 ——
 * 状态要么是发送成功，要么是发送失败，不存在中间态。
 * 留一个中间态只会让页面显示一个永远转不完的圈。
 */
public enum BlessingSendStatusEnum {

    /** 发送成功 */
    SENT("sent", "发送成功"),
    /** 发送失败 */
    FAILED("failed", "发送失败");

    private final String code;
    private final String label;

    BlessingSendStatusEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 按 code 取枚举，未知 code 返回 null（由调用方决定是报错还是忽略） */
    public static BlessingSendStatusEnum ofCode(String code) {
        if (code == null) {
            return null;
        }
        for (BlessingSendStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
