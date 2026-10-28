package org.flowengine.crm.domain.enums;

/**
 * 群发任务状态（短信群发 / 邮件群发共用一套，契约 §3.7）。
 * 20261026-chenweihua：两个渠道的状态流转完全一致，拆成两套枚举会出现
 * 「短信能审核、邮件不能」这种只有一个人记得的分叉，所以合共用一个。
 *
 * <p>状态含义决定按钮可见性：只有 PENDING_AUDIT 能进审核，
 * 审核通过才进 PENDING_SEND，驳回落 AUDIT_FAILED。
 */
public enum MassSendStatusEnum {

    /** 未提交 */
    DRAFT("draft", "未提交"),
    /** 待审核 */
    PENDING_AUDIT("pending_audit", "待审核"),
    /** 未通过（审核驳回） */
    AUDIT_FAILED("audit_failed", "未通过"),
    /** 待发送（审核已通过） */
    PENDING_SEND("pending_send", "待发送"),
    /** 已发送 */
    SENT("sent", "已发送");

    private final String code;
    private final String label;

    MassSendStatusEnum(String code, String label) {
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
    public static MassSendStatusEnum ofCode(String code) {
        if (code == null) {
            return null;
        }
        for (MassSendStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
