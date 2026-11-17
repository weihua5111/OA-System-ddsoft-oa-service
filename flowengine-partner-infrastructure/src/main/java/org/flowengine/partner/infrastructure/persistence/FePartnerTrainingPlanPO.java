package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 20261116-chenweihua
 * 培训计划持久化对象（fe_partner_training_plan，迁移 42）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 * target_date/created_at/completed_at 是 date 列（demo 日期粒度），用 LocalDate 落库。
 * 派生逾期字段（isPlanOverdue/planOverdueDays）不落库，无对应列。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_training_plan")
public class FePartnerTrainingPlanPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String planNo;

    private Long partnerId;

    private Long courseId;

    private String owner;

    private LocalDate targetDate;

    private String status;

    private LocalDate createdAt;

    private LocalDate completedAt;

    private String note;

    private String remark;

    private String delFlag;

    private String tenantId;

    @Version
    private Integer version;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}