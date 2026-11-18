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
 * 联合营销活动（契约 04 卷通用资源 marketingCampaign / 附录 A.55，真源 demo/incentive.ts Campaign）。
 * 20261116-chenweihua：owner 档独立归属；owner 为业务负责人姓名字段（与归属 ownerId 并存）。
 */
@Data
@Accessors(chain = true)
public class FePartnerMarketingCampaign implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String name;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** partner_campaign_type：tcma / mdf_coop */
    private String type;

    /** 预算（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal budget;

    /** 已使用（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal usedAmount;

    /** partner_campaign_status：draft / running / settled / closed */
    private String status;

    /** 开始日期 yyyy-MM-dd */
    private String startDate;

    /** 结束日期 yyyy-MM-dd */
    private String endDate;

    /** 线索数 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer leads;

    /** 转化率（0–1） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal conversion;

    /** 业务负责人姓名 */
    private String owner;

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
