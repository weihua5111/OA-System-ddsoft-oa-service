package org.flowengine.workflow.domain.service;

import org.flowengine.workflow.domain.model.condition.ConditionConfig;
import org.flowengine.workflow.domain.model.condition.SingleCondition;
import org.flowengine.workflow.domain.model.user.UserResolveContext;

import java.util.List;

/**
 * 条件用户解析领域服务接口
 * 对应oa-jees…系统 ProcessStepUtil.getConditionUser() 逻辑。
 *
 * <p>原直接注入 Infrastructure 组件的实现已移至 Infrastructure 层。
 * 真实实现为 {@code org.flowengine.workflow.infrastructure.service.ConditionUserInfraService}。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface ConditionUserDomainService {

    /**
     * 条件类型: 表单字段
     */
    String CONDITION_TYPE_FIELD = "field";

    /**
     * 条件类型: 步骤审批人
     */
    String CONDITION_TYPE_STEP_APPROVER = "stepApprover";

    /**
     * 条件类型: 用户属性
     */
    String CONDITION_TYPE_USER_ATTR = "userAttr";

    /**
     * 条件连接符: 与
     */
    String LOGIC_AND = "AND";

    /**
     * 条件连接符: 或
     */
    String LOGIC_OR = "OR";

    /**
     * 运算符: 等于
     */
    String OPERATOR_EQ = "EQ";

    /**
     * 运算符: 不等于
     */
    String OPERATOR_NE = "NE";

    /**
     * 运算符: 大于
     */
    String OPERATOR_GT = "GT";

    /**
     * 运算符: 大于等于
     */
    String OPERATOR_GE = "GE";

    /**
     * 运算符: 小于
     */
    String OPERATOR_LT = "LT";

    /**
     * 运算符: 小于等于
     */
    String OPERATOR_LE = "LE";

    /**
     * 运算符: 区间
     */
    String OPERATOR_BETWEEN = "BETWEEN";

    /**
     * 运算符: 包含
     */
    String OPERATOR_IN = "IN";

    /**
     * 运算符: 不包含
     */
    String OPERATOR_NOT_IN = "NOT_IN";

    /**
     * 运算符: 模糊包含
     */
    String OPERATOR_CONTAINS = "CONTAINS";

    /**
     * 运算符: 模糊不包含
     */
    String OPERATOR_NOT_CONTAINS = "NOT_CONTAINS";

    /**
     * 条件用户解析
     * 根据条件配置解析符合条件的用户列表
     *
     * @param config 条件配置
     * @param ctx 用户解析上下文
     * @return 符合条件的用户ID列表
     */
    List<String> resolveConditionUser(ConditionConfig config, UserResolveContext ctx);

    /**
     * 评估表单字段条件
     *
     * @param condition 单个条件
     * @param ctx 用户解析上下文
     * @return 条件评估结果
     */
    ConditionResult evaluateFieldCondition(SingleCondition condition, UserResolveContext ctx);

    /**
     * 评估步骤审批人条件
     *
     * @param condition 单个条件
     * @param ctx 用户解析上下文
     * @return 条件评估结果
     */
    ConditionResult evaluateStepApproverCondition(SingleCondition condition, UserResolveContext ctx);

    /**
     * 评估用户属性条件
     *
     * @param condition 单个条件
     * @param ctx 用户解析上下文
     * @return 条件评估结果
     */
    ConditionResult evaluateUserAttrCondition(SingleCondition condition, UserResolveContext ctx);

    /**
     * 条件评估结果
     */
    record ConditionResult(boolean match, List<String> users) {
        public static ConditionResult of(boolean match) {
            return new ConditionResult(match, java.util.Collections.emptyList());
        }
        public static ConditionResult of(boolean match, List<String> users) {
            return new ConditionResult(match, users != null ? users : java.util.Collections.emptyList());
        }
        public static ConditionResult fail() {
            return new ConditionResult(false, java.util.Collections.emptyList());
        }
        public boolean isMatch() {
            return match;
        }
    }
}
