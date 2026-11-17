package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 20261116-chenweihua
 * 伙伴复审计划持久化对象（fe_partner_review_plan）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 * last/next_review_date 是 date 列，用 LocalDate 落库；process_inst_id 是审批预留列（决策 D1）。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_review_plan")
public class FePartnerReviewPlanPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long partnerId;

    private String reviewType;

    private LocalDate lastReviewDate;

    private LocalDate nextReviewDate;

    private String reviewer;

    private String status;

    private String result;

    private BigDecimal score;

    private String notes;

    /** 审批流程实例 id 预留（决策 D1：只预留不实现） */
    private String processInstId;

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
