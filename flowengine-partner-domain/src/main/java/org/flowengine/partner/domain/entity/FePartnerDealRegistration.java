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
 * 商机报备快照（契约 05 卷 §5.1 桥接 dealReg / 附录 A.44，真源 demo/business.ts DealReg）。
 * 20261116-chenweihua：owner 档；与专项商机 FePartnerOpportunity 是两套形状，不复用。
 */
@Data
@Accessors(chain = true)
public class FePartnerDealRegistration implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 伙伴名称文本 */
    private String partner;

    /** 客户名称文本 */
    private String customer;

    /** 项目名称文本 */
    private String project;

    /** 预计金额（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal amount;

    /** 预计成交日期 yyyy-MM-dd */
    private String expectedDate;

    /** 保护期截止 yyyy-MM-dd */
    private String protectUntil;

    /** partner_deal_reg_status：protected / expired / conflict / won */
    private String status;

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