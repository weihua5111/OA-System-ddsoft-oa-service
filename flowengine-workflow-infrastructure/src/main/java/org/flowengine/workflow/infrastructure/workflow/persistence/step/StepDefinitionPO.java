package org.flowengine.workflow.infrastructure.workflow.persistence.step;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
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
 * <p><b>为什么在 infrastructure 层</b>：本类原位于 {@code domain.step}，但字段直接标注
 * {@code @TableName} / {@code @TableId}，属于典型持久化模型。放在领域层会让领域模块
 * 硬依赖 MyBatis-Plus，DDL 变更直接击穿领域层、且领域模型无法脱离 Spring 容器单测。
 * 按 P1-6 整改要求整体迁入 infrastructure，领域层不再出现任何 {@code com.baomidou} 引用。
 *
 * <p><b>与同名类的区别</b>：{@code persistence.StepDefinitionPO} 是另一套表结构的映射
 * （字段含 {@code assigneeExpression/formKey/tenantId} 等，31 字段），与本类（38 字段）不是同一张表，
 * 两者刻意分属 {@code persistence.step} 与 {@code persistence} 两个包，互不干扰。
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
    @TableField("model_id")
    private String procId;

    // ==================== 步骤基本信息 ====================

    /** 步骤名称 */
    private String stepName;

    /** 步骤Key */
    private String stepKey;

    /** 步骤类型: NORMAL-普通, SIGN-会签, COUNTERSIGN-加签 */
    private String stepType;

    /** 步骤顺序 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @TableField(exist = false)
    private Integer stepOrder;

    // ==================== 办理人配置 ====================

    /** 办理人类型: USER-用户, ROLE-角色, DEPT-部门, EXPRESSION-表达式*/
    private String assigneeType;

    /** 办理人值（JSON数组或具体值） */
    @TableField("assignee_expression")
    private String assigneeValue;

    /** 候选用户（逗号分隔的用户ID，）*/
    private String candidateUsers;

    /** 候选角色（逗号分隔的角色ID，）*/
    private String candidateGroups;

    // ==================== 时限配置 ====================

    /** 时限（分钟） */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @TableField(exist = false)
    private Integer dueDate;

    /** 超时动作 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @TableField(exist = false)
    private String timeoutAction;

    /** 优先级: 1-低 2-中 3-高 4-紧急。注：旧代码注释说字符串枚举，实际表中是 INTEGER DEFAULT 50。 */
    @TableField(value = "priority", insertStrategy = FieldStrategy.NOT_NULL)
    private Integer priority;

    // ==================== 表单配置 ====================

    /** 表单ID */
    @TableField("form_key")
    private String formId;

    /** 表单自定义路径*/
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @TableField(exist = false)
    private String formCustomPath;

    // ==================== 操作配置 ====================

    /** 操作按钮配置（JSON）*/
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @TableField(exist = false)
    private String actionConfigs;

    // ==================== 流转配置 ====================

    /** 条件表达式*/
    @TableField("skip_expression")
    private String conditionExpression;

    /** 允许退回*/
    private Boolean allowBack;

    /** 允许委托 */
    private Boolean allowDelegate;

    /** 允许转派 */
    private Boolean allowTransfer;

    /** 允许加签 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @TableField(exist = false)
    private Boolean allowAddSign;

    /** 允许减签 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @TableField(exist = false)
    private Boolean allowRemoveSign;

    // ==================== 会签配置 ====================

    /** 会签策略: ALL-全部通过, ONE-一人通过即通过, MAJORITY-多数通过 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @TableField(exist = false)
    private String signStrategy;

    /** 多实例子类型: NONE-非多实例, PARALLEL-并行, SEQUENTIAL-串行 */
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @TableField(exist = false)
    private String multiInstanceType;

    /** 会签完成条件表达式*/
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @TableField(exist = false)
    private String signCompleteCondition;

    // ==================== 监听器配置 ====================

    /** 执行监听器（JSON数组，）*/
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @TableField(exist = false)
    private String executionListeners;

    /** 扩展元素（JSON）*/
    @TableField("extension")
    private String extensionElements;

    // ==================== 排序和状态 ====================

    /** 排序号*/
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @TableField(exist = false)
    private Integer sortOrder;

    /** 状态: DRAFT-草稿, ACTIVE-激活, DISABLED-禁用
     * 【修复】DB 表 fe_wf_step_definition 没有 status 列，MyBatis-Plus 默认会把所有 PO 字段当作表列名。
     * 加 exist=false 告知 MP 忽略此字段，避免 insert 时抛 "column status does not exist"。 */
    @TableField(exist = false)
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
    // 20261022-chenweihua：实表无此列（旧结构遗留），不参与 SQL 投影
    @TableField(exist = false)
    private String remark;
}
