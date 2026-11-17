package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 20261116-chenweihua
 * 统一审批待办持久化对象（fe_partner_approval_task，迁移 53）。
 * 雪花主键；附录 A.100.20 未列 version ⇒ 无 @Version，update 不做乐观锁。零 XML、零裸 SQL。
 * submitted_at 是 date 列（demo 日期粒度），用 LocalDate 落库；amount 万元 numeric(18,2)；trail text JSON 数组。
 * slaResult 为后端派生 transient 字段，附录无此列 ⇒ PO 无该字段、converter 不映射。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_approval_task")
public class FePartnerApprovalTaskPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String bizNo;

    private String source;

    private Long partnerId;

    private String title;

    private BigDecimal amount;

    private String submitter;

    private LocalDate submittedAt;

    private String currentNode;

    private String status;

    private String delegateTo;

    private String trail;

    private String remark;

    private String delFlag;

    private String tenantId;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}