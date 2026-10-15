package org.flowengine.workflow.infrastructure.workflow.persistence.step;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 步骤操作配置持久化对象 - 对应 fe_wf_step_operation_config 表
 *
 * <p><b>为什么在 infrastructure 层</b>：字段直接标注 {@code @TableName} / {@code @TableId}，
 * 属持久化模型。原位于 {@code domain.step} 使领域模块硬依赖 MyBatis-Plus，
 * 按 P1-6 整改要求整体迁入 infrastructure。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@TableName("fe_wf_step_operation_config")
public class StepOperationConfigPO {

    /**
     * 主键ID - 雪花算法生成
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long configId;

    /**
     * 步骤ID
     */
    private String stepId;

    /**
     * 流程定义ID
     */
    private String definitionId;

    /**
     * 流程实例ID
     */
    private String procId;

    /**
     * 操作类型: COMPLETE-完成, REJECT-驳回, REJECT_TO_STEP-驳回到步骤
     * WITHDRAW-撤回, DELEGATE-委托, TRANSFER-转交, ADD_SIGN-加签,
     * REMOVE_SIGN-减签, FORWARD-转发, CC-抄送, URGENT-催办, PRINT-打印等
     */
    private String operationType;

    /**
     * 操作编码
     */
    private String operationCode;

    /**
     * 操作名称
     */
    private String operationName;

    /**
     * 是否启用: 0-禁用, 1-启用
     */
    private Integer isEnabled;

    /**
     * 权限类型: ALL-所有人, SPECIFIC-指定人, ROLE-角色, DEPARTMENT-部门
     */
    private String permissionType;

    /**
     * 权限值（根据permissionType存储用户ID/角色ID/部门ID等）
     */
    private String permissionValue;

    /**
     * 配置参数(JSON格式存储额外配置)
     */
    private String configParams;

    /**
     * 排序号
     */
    private Integer sortOrder;

    /**
     * 创建人
     */
    private String createBy;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新人
     */
    private String updateBy;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 删除标志: 0-未删除, 1-已删除
     */
    private Integer delFlag;

    /**
     * 备注
     */
    private String remark;
}
