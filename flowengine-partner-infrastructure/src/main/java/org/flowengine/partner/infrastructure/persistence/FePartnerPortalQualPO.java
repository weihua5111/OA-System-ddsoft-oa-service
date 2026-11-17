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
 * 门户资质持久化对象（fe_partner_portal_qual，迁移 46）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 * valid_to/submitted_at 是 date 列（demo 日期粒度），用 LocalDate 落库。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_portal_qual")
public class FePartnerPortalQualPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long partnerId;

    private String name;

    private String qualNo;

    private LocalDate validTo;

    private String status;

    private LocalDate submittedAt;

    private String fileName;

    private String reviewedBy;

    /** 驳回重提（resubmit）要清空审核意见；全局 updateStrategy=NOT_NULL 会省略 null 列，必须 ALWAYS（crm/authorization 同口径） */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String reviewNote;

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