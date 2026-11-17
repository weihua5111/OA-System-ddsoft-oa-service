package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 20261116-chenweihua
 * 伙伴敏感变更持久化对象（fe_partner_sensitive_change）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 *
 * <p>submit_time/approve_time/effect_at 是 timestamp 列，用 LocalDateTime 落库；
 * 对外形状 submitTime/approveTime 为 yyyy-MM-dd、effectAt 为 yyyy-MM-dd HH:mm（demo 逐字），
 * 格式口径由 Converter 边界转换。remark 是驳回原因留痕列。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_sensitive_change")
public class FePartnerSensitiveChangePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long partnerId;

    private String fieldType;

    private String oldValue;

    private String newValue;

    private String reason;

    private String submitter;

    private LocalDateTime submitTime;

    private String status;

    private String approver;

    private LocalDateTime approveTime;

    private Boolean dualConfirmed;

    private Boolean notifyOldContact;

    private Integer coolingHours;

    private LocalDateTime effectAt;

    /** 驳回原因留痕（内部列） */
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
