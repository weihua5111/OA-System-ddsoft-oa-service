package org.flowengine.partner.procurement.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 报名持久化对象（fe_tender_registration，迁移 58）。20261117-chenweihua：applied_at timestamp；documents text JSON。
 * qualify_result/reject_reason 资格审查可清空 ⇒ ALWAYS（全局 NOT_NULL 会省略 null）。附录未列 version。
 */
@Data
@Accessors(chain = true)
@TableName("fe_tender_registration")
public class FeTenderRegistrationPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long projectId;
    private Long lotId;
    private Long supplierId;
    private LocalDateTime appliedAt;
    private String status;
    private String channel;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String qualifyResult;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String rejectReason;
    private String documents;
    private Long depositId;
    private String remark;
    private String delFlag;
    private String tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}