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
 * 审核计划持久化对象（fe_partner_audit_plan，迁移 47）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 * planned_date/actual_date 是 date 列（demo 日期粒度），用 LocalDate 落库。score numeric(5,2)。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_audit_plan")
public class FePartnerAuditPlanPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String auditNo;

    private Long partnerId;

    private String type;

    private String scope;

    private LocalDate plannedDate;

    private LocalDate actualDate;

    private String auditor;

    private String status;

    private BigDecimal score;

    private String conclusion;

    private String cancelReason;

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