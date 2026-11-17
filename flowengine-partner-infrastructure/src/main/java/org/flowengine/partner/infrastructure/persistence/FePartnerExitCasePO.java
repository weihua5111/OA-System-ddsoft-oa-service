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
 * 退出案件持久化对象（fe_partner_exit_case，迁移 48）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 * initiated_at/approved_at/started_at/completed_at/cancelled_at 是 date 列（demo 日期粒度），用 LocalDate 落库。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_exit_case")
public class FePartnerExitCasePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String exitNo;

    private Long partnerId;

    private String type;

    private String reason;

    private String status;

    private String initiator;

    private LocalDate initiatedAt;

    private String retainStrategy;

    private String approver;

    private LocalDate approvedAt;

    private String opinion;

    private LocalDate startedAt;

    private LocalDate completedAt;

    private String completeNote;

    private LocalDate cancelledAt;

    private String cancelOperator;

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