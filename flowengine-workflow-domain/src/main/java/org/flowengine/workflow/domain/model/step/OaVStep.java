package org.flowengine.workflow.domain.model.step;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * OA 虚拟步骤领域模型 - 对应 fe_wf_oa_vstep 表
 * <p>
 * 字段与 {@code OaVStepPO} 逐字同名同序，保留 modelid / stepid / vstepid / vstepname /
 * conditionExpr / assignType / assignValue 这一历史小写命名，不做任何驼峰化"优化"。
 * <p>
 * 与 {@link OaStep}（fe_wf_oa_step）是两张表：OaStep 是真实步骤与虚拟步骤的绑定关系，
 * OaVStep 是虚拟步骤自身的定义（类型/条件/分配规则），二者不可合并。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OaVStep {

    /** 主键 */
    private Long id;

    /** 模型ID - DB 列名为 modelid */
    private String modelid;

    /** 步骤ID - DB 列名为 stepid */
    private String stepid;

    /** 虚拟步骤ID - DB 列名为 vstepid */
    private Integer vstepid;

    /** 虚拟步骤名称 - DB 列名为 vstepname */
    private String vstepname;

    /** 类型: normal-普通, condition-条件, end-结束 */
    private String type;

    /** 条件表达式 - DB 列名为 condition_expr */
    private String conditionExpr;

    /** 分配类型: user-指定用户, role-指定角色, dept-指定部门 - DB 列名为 assign_type */
    private String assignType;

    /** 分配值 - DB 列名为 assign_value */
    private String assignValue;

    /** 步骤配置JSON */
    private String stepConfig;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
