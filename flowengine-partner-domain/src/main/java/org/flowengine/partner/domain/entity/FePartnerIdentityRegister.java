package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.partner.domain.common.JsonTextSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 门户注册申请（契约 05 卷 §5.6 专项族 identity，表 fe_partner_identity_register）。
 * 20261116-chenweihua：注册前主体数据（无 partnerId / 无 qualified 闸），不补业务种子。
 *
 * <p>纯 POJO；对外字段以附录 A.100.15 为准
 * （id/role/partySnapshot/attachments/status/conclusion/rejectReason/fixHistory/submittedAt/decidedAt/decidedBy/admissionId）。
 * attachments/fixHistory 为 JSON 数组（text 列承接，String + JsonTextSerializer 出参，契约 00 卷口径）；
 * 05 卷 fixHistory 恒空 []（fixRegister 补正属 06 卷）。submittedAt/decidedAt 日期粒度 yyyy-MM-dd。
 *
 * <p>提交（submitted）→ 审批通过（approved，conclusion 缺省「资料齐全，核验通过，已入库」）/
 * 驳回（rejected，rejectReason 必填）。admissionId 简化引用本单 id（跨域准入队列属 06 卷）。
 * RegisterInput.unifiedCode/contact 收入参但不落库（demo 忽略，Party 创建属 06 卷）。
 */
@Data
@Accessors(chain = true)
public class FePartnerIdentityRegister implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 门户身份角色 portal_role：guest/supplier/dealer/partner/expert/judge/agent/buyer/supervisor */
    private String role;

    /** 企业/机构名称快照（注册必填） */
    private String partySnapshot;

    /** 注册附件 JSON 数组（text 列承接） */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String attachments;

    /** register_status：submitted/reviewing/approved/rejected/needs_fix */
    private String status;

    /** 通过结论 */
    private String conclusion;

    /** 驳回理由（驳回必填） */
    private String rejectReason;

    /** 补正历史 JSON 数组 {at,note}（text 列承接；05 卷恒空 []） */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String fixHistory;

    /** 提交日期 yyyy-MM-dd */
    private String submittedAt;

    /** 审批日期 yyyy-MM-dd */
    private String decidedAt;

    /** 审批人（缺省当前登录态 PartnerAudit） */
    private String decidedBy;

    /** 准入队列单号（05 卷简化引用本单 id） */
    private String admissionId;

    /** 乐观锁版本号：新建置 1，修改必带 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

    @JsonIgnore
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