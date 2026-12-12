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
 * CRM 审批动作流水持久化对象（fe_crm_approval_flow）。
 *
 * <p>规范 R1/R2：表映射注解只允许出现在 infrastructure 侧，领域实体保持纯 POJO。
 *
 * <p><b>tenant_id 故意不在这里赋值</b>：多租户拦截器会在 INSERT 缺该列时自动补当前租户，
 * 与 FeCrmApprovalPO 同口径（理由见那边的注释）。
 */
@Data
@Accessors(chain = true)
@TableName(value = "fe_crm_approval_flow", autoResultMap = true)
public class FeCrmApprovalFlowPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long approvalId;

    private String bizType;

    private Long bizId;

    private Integer stepNo;

    private String stepName;

    private String action;

    private String fromStatus;

    private String toStatus;

    private Long operatorId;

    private String operatorName;

    private Long deptId;

    private String remark;

    private LocalDateTime operateTime;

    private String delFlag;

    private String tenantId;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
