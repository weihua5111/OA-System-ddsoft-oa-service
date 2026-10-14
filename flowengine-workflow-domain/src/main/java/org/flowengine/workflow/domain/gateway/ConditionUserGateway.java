package org.flowengine.workflow.domain.gateway;

import org.flowengine.workflow.domain.model.condition.ConditionConfig;
import org.flowengine.workflow.domain.model.condition.SingleCondition;
import org.flowengine.workflow.domain.model.user.UserResolveContext;
import org.flowengine.workflow.domain.service.ConditionUserDomainService;

import java.util.List;

/**
 * 条件用户解析网关（domain 端口）。
 *
 * <p><b>为什么存在</b>：架构红线 R4 规定「application 层不得依赖 infrastructure 层」。
 * {@code ConditionUserAppService} 此前直接注入
 * {@code org.flowengine.workflow.infrastructure.service.ConditionUserInfraService}，
 * 并用 infrastructure 类名限定返回值 {@code ConditionUserInfraService.ConditionResult}
 * （实际是领域接口 {@link ConditionUserDomainService} 的嵌套 record），
 * 构成 application → infrastructure 的反向依赖。本端口把这层依赖收敛为纯领域语义。
 *
 * <p><b>类型边界</b>：本接口所有参数与返回值均为 domain 类型
 * （{@link ConditionConfig} / {@link SingleCondition} / {@link UserResolveContext} /
 * {@link ConditionUserDomainService.ConditionResult}），不含任何 infrastructure 类型。
 *
 * <p><b>绞杀者模式</b>：只搬 {@code ConditionUserAppService} 真实调用的 4 个方法，
 * 与基础设施侧一一对应，不多不少。
 *
 * @author chenweihua
 * @since JDK 25
 */
public interface ConditionUserGateway {

    /**
     * 条件用户解析：按条件配置（可含 AND / OR 组合）解析出符合条件的用户ID列表。
     *
     * @param config 条件配置
     * @param ctx 用户解析上下文
     * @return 符合条件的用户ID列表
     */
    List<String> resolveConditionUser(ConditionConfig config, UserResolveContext ctx);

    /**
     * 评估表单字段条件（EQ/NE/GT/GE/LT/LE/BETWEEN/IN/NOT_IN/CONTAINS/NOT_CONTAINS）。
     *
     * @param condition 单个条件
     * @param ctx 用户解析上下文
     * @return 条件评估结果
     */
    ConditionUserDomainService.ConditionResult evaluateFieldCondition(SingleCondition condition, UserResolveContext ctx);

    /**
     * 评估步骤审批人条件（判断目标用户是否为指定步骤的审批人）。
     *
     * @param condition 单个条件
     * @param ctx 用户解析上下文
     * @return 条件评估结果
     */
    ConditionUserDomainService.ConditionResult evaluateStepApproverCondition(SingleCondition condition, UserResolveContext ctx);

    /**
     * 评估用户属性条件。
     *
     * @param condition 单个条件
     * @param ctx 用户解析上下文
     * @return 条件评估结果
     */
    ConditionUserDomainService.ConditionResult evaluateUserAttrCondition(SingleCondition condition, UserResolveContext ctx);
}