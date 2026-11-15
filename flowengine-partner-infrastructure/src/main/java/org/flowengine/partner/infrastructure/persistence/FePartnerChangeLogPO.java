package org.flowengine.partner.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 20261115-chenweihua
 * 伙伴变更流水持久化对象（fe_partner_change_log）。
 * 雪花主键 + @Version 全局乐观锁；零 XML、零裸 SQL。
 * create_time 即契约「变更时间 createTime」；reason_code 是内部列（N10）；remark 列不在对外形状，不映射。
 * 只写不改：仓储实现不提供 update/delete（@Version 仅为公共列形状保留）。
 */
@Data
@Accessors(chain = true)
@TableName("fe_partner_change_log")
public class FePartnerChangeLogPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long partnerId;

    private String changeType;

    private String fieldName;

    private String oldValue;

    private String newValue;

    private String operator;

    private String reasonCode;

    private String delFlag;

    private String tenantId;

    @Version
    private Integer version;

    private String createBy;

    /** 契约 createTime（变更时间）映射此列 */
    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}