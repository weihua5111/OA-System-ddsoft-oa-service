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
 * 审核计划（契约 05 卷 §5.7 专项族 audit，表 fe_partner_audit_plan）。
 * 20261116-chenweihua：运行期产生，不补业务种子。
 *
 * <p>纯 POJO；对外字段以附录 A.100.16 为准
 * （id/auditNo/partnerId/type/scope/plannedDate/actualDate/auditor/status/score/conclusion/cancelReason）。
 * plannedDate/actualDate 日期粒度 yyyy-MM-dd，String 承接，PO date 列。score 0–100。
 *
 * <p>planned 待审核 →（start）in_progress 审核中 →（complete）completed 已完成；
 * planned/in_progress 可（cancel）cancelled 已取消。
 */
@Data
@Accessors(chain = true)
public class FePartnerAuditPlan implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 审核编号 AUD-年份-完整雪花 */
    private String auditNo;

    /** 被审核伙伴主档 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** audit_type：onsite/document/special */
    private String type;

    /** 审核范围 */
    private String scope;

    /** 计划日期 yyyy-MM-dd */
    private String plannedDate;

    /** 实际审核日期 yyyy-MM-dd（启动落当日） */
    private String actualDate;

    /** 审核员 */
    private String auditor;

    /** audit_status：planned/in_progress/completed/cancelled */
    private String status;

    /** 审核得分 0–100（完成必填） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal score;

    /** 审核结论（完成必填） */
    private String conclusion;

    /** 取消原因（取消必填） */
    private String cancelReason;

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