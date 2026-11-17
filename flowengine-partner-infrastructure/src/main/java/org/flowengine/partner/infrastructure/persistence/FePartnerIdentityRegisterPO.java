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
 * 门户注册申请持久化对象（fe_partner_identity_register，迁移 46）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 * attachments/fix_history 是 JSON 数组 text 列（String 承接）；submitted_at/decided_at 是 date 列，用 LocalDate 落库。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_identity_register")
public class FePartnerIdentityRegisterPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String role;

    private String partySnapshot;

    private String attachments;

    private String status;

    private String conclusion;

    private String rejectReason;

    private String fixHistory;

    private LocalDate submittedAt;

    private LocalDate decidedAt;

    private String decidedBy;

    private String admissionId;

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