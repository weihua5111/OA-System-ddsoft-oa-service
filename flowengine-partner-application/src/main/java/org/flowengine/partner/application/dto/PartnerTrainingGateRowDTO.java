package org.flowengine.partner.application.dto;

import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;

/**
 * 认证门禁总表行（契约 05 卷 §5.5 闸门后端判定，training.ts GateRow 逐字 12 字段）。
 * 20261116-chenweihua：行以生态认证为键（每证一行）；requiredDone/requiredTotal 必修有效结业门数；
 * gold/compliance 闸门判定由后端算好返回，前端只展示；complianceRequired 是否触发合规门禁。
 */
@Data
@Accessors(chain = true)
public class PartnerTrainingGateRowDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 伙伴简称，无则回退 partnerId 字符串（demo shortName ?? id 逐字） */
    private String partner;

    /** 认证等级中文标签（注册伙伴/认证伙伴/金牌伙伴/战略伙伴） */
    private String certLevel;

    /** 认证状态：active/expired/suspended */
    private String certStatus;

    /** 认证失效日期 yyyy-MM-dd */
    private String certValidTo;

    /** 必修有效结业门数（completed 且证书未过期） */
    private Integer requiredDone;

    /** 必修课程总门数 */
    private Integer requiredTotal;

    /** 金牌门禁（≥2 门必修有效结业） */
    private PartnerTrainingGateResultDTO gold;

    /** 合规门禁（合规课有效结业） */
    private PartnerTrainingGateResultDTO compliance;

    /** 是否触发合规门禁（持有效 certified+ 认证） */
    private Boolean complianceRequired;

    /** 临期证书数（剩余 ≤60 天） */
    private Integer expiringCerts;
}