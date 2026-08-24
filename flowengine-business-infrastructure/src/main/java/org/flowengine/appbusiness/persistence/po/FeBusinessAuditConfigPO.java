package org.flowengine.appbusiness.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 业务审核配置实体
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("fe_business_audit_config")
public class FeBusinessAuditConfigPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 业务ID */
    private Long businessId;

    /** 业务类型 */
    private String businessType;

    /** 审核类型：1-自动审核 2-人工审核 3-混合审核 */
    private Integer auditType;

    /** 审核流程定义ID */
    private String flowDefinitionId;

    /** 审核配置JSON */
    private String auditConfig;

    /** 是否启用：0-禁用 1-启用 */
    private Boolean enabled;

    /** 备注 */
    private String remark;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Boolean delFlag;
}