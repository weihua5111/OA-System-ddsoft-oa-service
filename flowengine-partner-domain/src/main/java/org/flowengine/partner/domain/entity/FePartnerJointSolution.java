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
 * 联合方案（契约 05 卷 §5.2 opportunity 族 / 附录 A.100.9，真源 demo/opportunity.ts JointSolution）。
 * 20261116-chenweihua：owner 档，自有归属列；create 直接 reviewing，审批通过才生效；
 * ourShare/partnerShare 为 0–1 比率，合计必须为 1，伙伴分成不超 SHARE_CAP=0.5。
 */
@Data
@Accessors(chain = true)
public class FePartnerJointSolution implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 方案编号（服务端生成 SOL+雪花） */
    private String solNo;

    /** 方案名称 */
    private String title;

    /** 所属商机 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long oppId;

    /** 伙伴 id（取自所属商机） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** solution_status：draft / reviewing / approved / rejected */
    private String status;

    /** 我方分成（0–1） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal ourShare;

    /** 伙伴分成（0–1，不得超过 SHARE_CAP） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal partnerShare;

    /** 方案金额（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal amount;

    /** 提交人（复核人不得与之相同） */
    private String submittedBy;

    /** 复核人 */
    private String reviewedBy;

    /** 审批意见 */
    private String reviewNote;

    /** 创建日期 yyyy-MM-dd（业务字段） */
    private String createdAt;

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
