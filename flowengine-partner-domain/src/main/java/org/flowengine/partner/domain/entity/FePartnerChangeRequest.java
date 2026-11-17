package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 变更申请（契约 05 卷 §5.9 专项族 change，表 fe_partner_change_request，迁移 52）。
 * 20261116-chenweihua：种子 18 条 cr01–cr18（id 9241–9258），运行期 submit/review/implement。
 *
 * <p>纯 POJO；对外字段以附录 A.100.21 为准
 * （id/changeNo/partnerId/type/category/title/fieldName?/oldValue?/newValue?/reason/impact/submitter/
 * submittedAt/status/approver?/opinion?/approvedAt?/implementedAt?/effectiveDate?/implementNote?）。
 * 附录未列 version ⇒ 无 version 字段、PO 无 @Version、update 不做乐观锁。
 * 各日期均日期粒度 yyyy-MM-dd，String 承接，PO date 列。operator 只校验不落库（无 operator 字段）。
 *
 * <p>pending 待审批 →（review）approved 已批准·待实施 / rejected 已驳回；approved →（implement）implemented 已实施。
 */
@Data
@Accessors(chain = true)
public class FePartnerChangeRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 变更单号 CR-年份-完整雪花 */
    private String changeNo;

    /** 关联伙伴主档 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** change_type：info/ecn */
    private String type;

    /** 变更分类（info: basic/contact/qualification/address；ecn: process/material/drawing/package） */
    private String category;

    /** 变更标题 */
    private String title;

    /** 变更字段名（可空） */
    private String fieldName;

    /** 原值（可空） */
    private String oldValue;

    /** 新值（可空） */
    private String newValue;

    /** 变更原因 */
    private String reason;

    /** change_impact：low/medium/high */
    private String impact;

    /** 提交人（审批人不得与之相同） */
    private String submitter;

    /** 提交日期 yyyy-MM-dd（创建落当日） */
    private String submittedAt;

    /** change_status：pending/approved/rejected/implemented */
    private String status;

    /** 审批人（可空） */
    private String approver;

    /** 审批意见（可空） */
    private String opinion;

    /** 审批日期 yyyy-MM-dd（可空） */
    private String approvedAt;

    /** 实施日期 yyyy-MM-dd（可空） */
    private String implementedAt;

    /** 生效日期 yyyy-MM-dd（可空） */
    private String effectiveDate;

    /** 实施说明（可空） */
    private String implementNote;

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