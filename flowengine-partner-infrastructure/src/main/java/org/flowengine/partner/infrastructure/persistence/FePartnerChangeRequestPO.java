package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 20261116-chenweihua
 * 变更申请持久化对象（fe_partner_change_request，迁移 52）。
 * 雪花主键；附录 A.100.21 未列 version ⇒ 无 @Version，update 不做乐观锁。零 XML、零裸 SQL。
 * submitted_at/approved_at/implemented_at/effective_date 是 date 列（demo 日期粒度），用 LocalDate 落库。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_change_request")
public class FePartnerChangeRequestPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String changeNo;

    private Long partnerId;

    private String type;

    private String category;

    private String title;

    private String fieldName;

    private String oldValue;

    private String newValue;

    private String reason;

    private String impact;

    private String submitter;

    private LocalDate submittedAt;

    private String status;

    private String approver;

    private String opinion;

    private LocalDate approvedAt;

    private LocalDate implementedAt;

    private LocalDate effectiveDate;

    private String implementNote;

    private String remark;

    private String delFlag;

    private String tenantId;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}