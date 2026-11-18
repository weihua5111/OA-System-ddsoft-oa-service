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
 * 联合商机快照（契约 05 卷 §5.1 桥接 jointOpp / 附录 A.48，真源 demo/business.ts JointOpp）。
 * 20261116-chenweihua：owner 档；owner 为业务负责人文本列（与归属 ownerId 并存，marketingCampaign 先例）；
 * 与专项商机 FePartnerOpportunity 是两套形状，不复用。
 */
@Data
@Accessors(chain = true)
public class FePartnerJointOpportunity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 伙伴名称文本 */
    private String partner;

    /** 联合商机名称 */
    private String name;

    /** partner_joint_opp_stage：lead / proposal / negotiation / won / lost */
    private String stage;

    /** 预计金额（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal amount;

    /** 业务负责人姓名文本 */
    private String owner;

    /** CRM 商机号文本 */
    private String crmOpp;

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