package org.flowengine.reservation.domain.enums;

/**
 * 数字凭证类型枚举
 * 20261007-chenweihua：依据功能方案 §5.11 定义。
 *
 * <p>访客通行码、报名电子票、服务核销码<b>共用一张凭证表</b>，靠本枚举区分。
 * 合规基线：明文姓名与证件号绝不进入 token 与二维码 payload，只放随机令牌与签名串。
 */
public enum CredentialTypeEnum {

    /** 访客通行码：确认后下发，受 zones 限定可通行区域，门禁/道口核验 */
    VISITOR_PASS("visitor_pass", "访客通行码"),
    /** 报名电子票：报名确认后生成，可离线显示入场二维码，重复扫码拒绝 */
    REGISTRATION_TICKET("registration_ticket", "报名电子票"),
    /** 服务核销码：到店扫码核销用，一次性 */
    SERVICE_VOUCHER("service_voucher", "服务核销码");

    private final String code;
    private final String label;

    CredentialTypeEnum(String code, String label) {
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