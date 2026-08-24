package org.flowengine.workflow.domain.step;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 步骤定义持久化对象
 * 对应 fe_wf_step_definition 表
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@TableName("fe_wf_step_definition")
public class StepDefinitionPO implements Serializable {

    private static final long serialVersionUID = 1L;

    // ==================== 主键和业务标识 ====================

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 步骤ID */
    private String stepId;

    /** 流程定义ID */
    private String definitionId;

    /** 流程ID（冗余字段，兼容历史系统） */
    private String procId;

    // ==================== 步骤基本信息 ====================

    /** 步骤名称 */
    private String stepName;

    /** 步骤Key */
    private String stepKey;

    /** 步骤类型: NORMAL-普通, SIGN-会签, COUNTERSIGN-加签 */
    private String stepType;

    /** 步骤顺序 */
    private Integer stepOrder;

    // ==================== 办理人配置 ====================

    /** 办理人类型: USER-用户, ROLE-角色, DEPT-部门, EXPRESSION-表达式*/
    private String assigneeType;

    /** 办理人值（JSON数组或具体值） */
    private String assigneeValue;

    /** 候选用户（逗号分隔的用户ID，）*/
    private String candidateUsers;

    /** 候选角色（逗号分隔的角色ID，）*/
    private String candidateGroups;

    // ==================== 时限配置 ====================

    /** 时限（分钟） */
    private Integer dueDate;

    /** 超时动作 */
    private String timeoutAction;

    /** 优先级: 1-低 2-中 3-高 4-紧急。注：旧代码注释说字符串枚举，实际表中是 INTEGER DEFAULT 50。 */
    @TableField(value = "priority", insertStrategy = com.baomidou.mybatisplus.annotation.FieldStrategy.NOT_NULL)
    private Integer priority;

    // ==================== 表单配置 ====================

    /** 表单ID */
    private String formId;

    /** 表单自定义路径*/
    private String formCustomPath;

    // ==================== 操作配置 ====================

    /** 操作按钮配置（JSON）*/
    private String actionConfigs;

    // ==================== 流转配置 ====================

    /** 条件表达式*/
    private String conditionExpression;

    /** 允许退回*/
    private Boolean allowBack;

    /** 允许委托 */
    private Boolean allowDelegate;

    /** 允许转派 */
    private Boolean allowTransfer;

    /** 允许加签 */
    private Boolean allowAddSign;

    /** 允许减签 */
    private Boolean allowRemoveSign;

    // ==================== 会签配置 ====================

    /** 会签策略: ALL-全部通过, ONE-一人通过即通过, MAJORITY-多数通过 */
    private String signStrategy;

    /** 多实例子类型: NONE-非多实例, PARALLEL-并行, SEQUENTIAL-串行 */
    private String multiInstanceType;

    /** 会签完成条件表达式*/
    private String signCompleteCondition;

    // ==================== 监听器配置 ====================

    /** 执行监听器（JSON数组，）*/
    private String executionListeners;

    /** 扩展元素（JSON）*/
    private String extensionElements;

    // ==================== 排序和状态 ====================

    /** 排序号*/
    private Integer sortOrder;

    /** 状态: DRAFT-草稿, ACTIVE-激活, DISABLED-禁用
     * 【修复】DB 表 fe_wf_step_definition 没有 status 列，MyBatis-Plus 默认会把所有 PO 字段当作表列名。
     * 加 exist=false 告知 MP 忽略此字段，避免 insert 时抛 "column status does not exist"。 */
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String status;

    // ==================== 系统字段 ====================

    /** 创建者*/
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者*/
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常, 1-已删除*/
    private Integer delFlag;

    /** 备注 */
    private String remark;
}
