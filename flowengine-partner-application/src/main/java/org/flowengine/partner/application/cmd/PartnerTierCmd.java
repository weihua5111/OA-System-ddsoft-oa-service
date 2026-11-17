package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 伙伴 Kraljic 分层新增/修改入参（契约 01 卷资源 partnerTier 通用桥接）。
 * 20261116-chenweihua：同时用作 POST /partner/partnerTier/update 动作的 patch 类型
 * （Partial&lt;PartnerTier&gt; 语义：非 null 字段才应用；patch 里的 id/partnerId/version 被忽略）。
 *
 * <p>quadrant 非空时触发 policyOf 重算 7 政策字段（tierCode/tierName/governanceLevel/
 * reviewCycle/approvalLevel/paymentTerm/qbrEnabled），显式传入的政策字段会被重算覆盖。
 * updatedAt 系统维护（映射 update_time），不接受客户端入参。
 */
@Data
public class PartnerTierCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 所属伙伴（仅新建生效；修改/patch 忽略，分层不允许跨伙伴迁移） */
    private Long partnerId;

    /** 角色维度：partner_role_type 枚举 */
    private String roleType;

    /** Kraljic 象限：strategic / leverage / bottleneck / routine */
    private String quadrant;

    private String tierCode;

    private String tierName;

    /** 年度采购额（万元） */
    private BigDecimal spendAmount;

    /** 供应风险评分 0~100 */
    private Integer riskLevel;

    private String governanceLevel;

    /** 复审周期（月） */
    private Integer reviewCycle;

    private String approvalLevel;

    /** 付款账期（天） */
    private Integer paymentTerm;

    private Boolean qbrEnabled;

    /** 分层负责人姓名 */
    private String owner;

    /** 乐观锁版本号：通用修改必带；update 动作不要求（用存量版本） */
    private Integer version;
}