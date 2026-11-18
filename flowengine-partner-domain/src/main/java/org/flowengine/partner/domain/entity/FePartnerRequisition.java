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
 * 请购单（契约 02 卷 §2.1 通用资源 requisition / 附录 A.27，真源 demo/business.ts）。
 *
 * <p>srm.vue 通用实体工作区消费的独立 owner 档。
 * 状态 draft/approved/sourced，工作流流转（reqWf：draft→approved→sourced）
 * 由前端按钮发起 PUT 改 status，后端只做枚举合法性校验。预算万元。</p>
 */
@Data
@Accessors(chain = true)
public class FePartnerRequisition implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    /** 需求单号 REQ2026+序号 */
    private String reqNo;
    /** 需求部门 */
    private String dept;
    /** 物料/服务名称 */
    private String material;
    /** 数量 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal qty;
    /** 预算（万元，超预算需升级审批） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal budget;
    /** 需求日期 yyyy-MM-dd */
    private String needDate;
    /** 状态：draft/approved/sourced */
    private String status;
    /** 申请人姓名 */
    private String requester;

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