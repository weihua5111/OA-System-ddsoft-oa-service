package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 体外报备（契约 04 卷通用资源 offPortalDeal / 附录 A.56，真源 demo/incentive.ts OffPortalDeal）。
 * 20261116-chenweihua：owner 档独立归属；受理/归因动作含机会号归因合计 ≤100% 与保护期查重守卫。
 */
@Data
@Accessors(chain = true)
public class FePartnerOffPortalDeal implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 报备伙伴名称（冗余展示） */
    private String partnerName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 终端客户名称 */
    private String customer;

    /** 机会号（归因合计按此聚合） */
    private String opportunityId;

    private String contact;

    /** 预计金额（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal amount;

    /** partner_deal_source：email / link / im */
    private String source;

    /** 提交时间 yyyy-MM-dd */
    private String submittedAt;

    /** partner_deal_status：submitted / accepted / rejected */
    private String status;

    /** partner_deal_attribution：sourced / influenced */
    private String attributionType;

    /** 归因比例（0–100） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal attributionPercent;

    /** 门户令牌 */
    private String token;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;

    private String ownerName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    private String deptName;

    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

    private String remark;

    @JsonIgnore
    private String delFlag;

    @JsonIgnore
    private String tenantId;

    @JsonIgnore
    private String createBy;

    @JsonIgnore
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}
