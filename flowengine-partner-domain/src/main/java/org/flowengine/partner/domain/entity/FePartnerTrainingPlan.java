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
 * 培训计划（契约 05 卷 §5.5 专项族 training，表 fe_partner_training_plan）。
 * 20261116-chenweihua：运行期交易数据（createPlan 产生），不补业务种子。
 *
 * <p>纯 POJO；对外字段以附录 A.100.12 为准
 * （id/planNo/partnerId/courseId/owner/targetDate/status/createdAt/completedAt/note）。
 * targetDate/createdAt/completedAt 是日期粒度 yyyy-MM-dd，String 承接，PO date 列。
 *
 * <p>状态机 planned→in_progress→completed/cancelled；完成须对应报名已结业（跨域门禁）。
 * isPlanOverdue/planOverdueDays 是派生字段（TrainingCalc 按 targetDate 算，不落库）。
 */
@Data
@Accessors(chain = true)
public class FePartnerTrainingPlan implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 计划编号 TP-{年}-{雪花 id} */
    private String planNo;

    /** 伙伴主档 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 课程目录 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long courseId;

    /** 负责人 */
    private String owner;

    /** 目标完成日期 yyyy-MM-dd */
    private String targetDate;

    /** training_plan_status：planned/in_progress/completed/cancelled */
    private String status;

    /** 创建日期 yyyy-MM-dd */
    private String createdAt;

    /** 完成日期 yyyy-MM-dd */
    private String completedAt;

    /** 备注（取消时落「取消原因：{reason}」） */
    private String note;

    /** 派生：是否逾期（未完成未取消且目标日期已过，TrainingCalc 填充，不落库） */
    private Boolean isPlanOverdue;

    /** 派生：逾期天数（未逾期为 0，TrainingCalc 填充，不落库） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer planOverdueDays;

    /** 乐观锁版本号 */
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