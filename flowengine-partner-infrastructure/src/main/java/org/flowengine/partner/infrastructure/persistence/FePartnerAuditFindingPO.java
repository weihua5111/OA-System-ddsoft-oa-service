package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 20261116-chenweihua
 * 审核发现项持久化对象（fe_partner_audit_finding，迁移 47）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 * opened_at/due_date/verified_at/closed_at 是 date 列（demo 日期粒度），用 LocalDate 落库。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_audit_finding")
public class FePartnerAuditFindingPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String findingNo;

    private Long auditId;

    private Long partnerId;

    private String severity;

    private String category;

    private String description;

    private String status;

    private String owner;

    private LocalDate openedAt;

    private LocalDate dueDate;

    /** 验证未通过退回整改（verify pass=false）要清空整改措施说明；全局 updateStrategy=NOT_NULL 会省略 null 列，必须 ALWAYS（资质 review_note 同口径） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String rectifyNote;

    private String verifier;

    private LocalDate verifiedAt;

    private LocalDate closedAt;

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