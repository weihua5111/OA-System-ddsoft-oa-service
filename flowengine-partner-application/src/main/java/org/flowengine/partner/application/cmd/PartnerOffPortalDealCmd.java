package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 门户外报备新增/修改入参（契约 04 卷通用资源 offPortalDeal / 附录 A.56，owner 档）。
 * 20261116-chenweihua：status 由 accept 动作落（submitted/accepted/rejected），通用修改不收；
 * 归因调整走 attribution 动作（带 100% 合计守卫），通用修改仅运维修正基础字段。
 * submittedAt 为 yyyy-MM-dd 字符串；attributionPercent 为 0–100 百分数。
 */
@Data
public class PartnerOffPortalDealCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 伙伴名称文本（必填） */
    private String partnerName;

    /** 伙伴 id（必填） */
    private Long partnerId;

    /** 客户名称（必填） */
    private String customer;

    /** 机会号（必填，不可变归因桶） */
    private String opportunityId;

    /** 联系人（缺省空串） */
    private String contact;

    /** 报备金额（万元，缺省 0） */
    private BigDecimal amount;

    /** 来源：email/link/im（必填） */
    private String source;

    /** 报备日期 yyyy-MM-dd（必填） */
    private String submittedAt;

    /** 归因类型：sourced/influenced，缺省 sourced */
    private String attributionType;

    /** 归因比例 0–100（缺省 0） */
    private BigDecimal attributionPercent;

    /** 门户令牌（缺省空串） */
    private String token;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}