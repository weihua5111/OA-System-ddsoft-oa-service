package org.flowengine.crm.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * CRM 业务变更流水持久化对象（fe_crm_biz_change_log）。
 *
 * <p>规范 R1/R2：表映射注解只允许出现在 infrastructure 侧，领域实体保持纯 POJO。
 *
 * <p><b>tenant_id 故意不在这里赋值</b>：多租户拦截器会在 INSERT 语句里缺少该列时自动补上当前租户。
 */
@Data
@Accessors(chain = true)
@TableName(value = "fe_crm_biz_change_log", autoResultMap = true)
public class FeCrmBizChangeLogPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String bizType;

    private Long bizId;

    private String bizName;

    private String changeType;

    private String changeField;

    private String oldValue;

    private String newValue;

    private String reason;

    private Long operatorId;

    private String operatorName;

    private Long deptId;

    private String delFlag;

    private String tenantId;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
