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
 * 20261115-chenweihua
 * 伙伴黑名单/灰名单持久化对象（fe_partner_blacklist）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 * effective_date 是 date 列用 LocalDate；release_time 是 timestamp 内部留痕列。
 * 同一伙伴至多一条 active（部分唯一索引 uk_partner_blacklist_active 兜底）。remark 不映射。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_blacklist")
public class FePartnerBlacklistPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long partnerId;

    private String partnerName;

    private String type;

    private String reason;

    private LocalDate effectiveDate;

    private String status;

    private String scope;

    private String releaseReason;

    private String releaseBy;

    private LocalDateTime releaseTime;

    private String processInstId;

    private String delFlag;

    private String tenantId;

    @Version
    private Integer version;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}