package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 授权续期申请（契约 03 卷 §3.2 / 附录 A.100.5，真源 demo/authorization.ts AuthRenewal）。
 * 20261116-chenweihua：oldValidTo 是申请时失效日快照 —— 审批通过会回写授权，
 * 旧值不能从当前值读，否则显示「新 → 新」。日期均 yyyy-MM-dd。
 */
@Data
@Accessors(chain = true)
public class FePartnerAuthRenewal implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long authId;

    /** 申请时失效日快照 yyyy-MM-dd */
    private String oldValidTo;

    /** 续期后失效日 yyyy-MM-dd */
    private String newValidTo;

    /** 续期原因（必填） */
    private String reason;

    /** 申请人（登录人展示名） */
    private String applicant;

    /** 申请日期 yyyy-MM-dd */
    private String appliedAt;

    /** partner_renewal_status 枚举：pending / approved / rejected */
    private String status;

    /** 复核人（不得等于申请人） */
    private String reviewer;

    /** 复核日期 yyyy-MM-dd */
    private String reviewedAt;

    /** 审批意见（必填，留痕） */
    private String opinion;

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