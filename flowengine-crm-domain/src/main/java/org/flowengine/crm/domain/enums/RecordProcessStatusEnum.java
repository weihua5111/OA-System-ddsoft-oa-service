package org.flowengine.crm.domain.enums;

/**
 * 导入 / 导出记录的处理状态（契约 §3.7，两个模块共用一套）。
 * 20261026-chenweihua：导入与导出的状态流转完全相同（处理中 → 成功 / 失败），
 * 拆两套枚举会出现两边文案不一致，列表页的标签渲染就得分叉，所以合共用一个。
 */
public enum RecordProcessStatusEnum {

    /** 处理中 */
    PROCESSING("processing", "处理中"),
    /** 成功 */
    SUCCESS("success", "成功"),
    /** 失败 */
    FAILED("failed", "失败");

    private final String code;
    private final String label;

    RecordProcessStatusEnum(String code, String label) {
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
    public static RecordProcessStatusEnum ofCode(String code) {
        if (code == null) {
            return null;
        }
        for (RecordProcessStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
