package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.gateway.ConditionUserGateway;
import org.flowengine.workflow.domain.model.condition.ConditionConfig;
import org.flowengine.workflow.domain.model.condition.SingleCondition;
import org.flowengine.workflow.domain.model.user.UserResolveContext;
import org.flowengine.workflow.domain.service.ConditionUserDomainService;
import org.flowengine.workflow.infrastructure.service.ConditionUserInfraService;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * {@link ConditionUserGateway} 的 infrastructure 实现（薄委托）。
 *
 * <p>把领域端口转接到 {@link ConditionUserInfraService}（条件用户解析门面，
 * 内部走 OpinionMapper / FormDataFacade / UserResolveDomainService）。本类只做两件事：
 * <ol>
 *   <li><b>参数原样转交</b>：不判空、不 trim、不兜底替换，空值判断与异常处理仍留在原实现里；</li>
 *   <li><b>不吞异常</b>：基础设施抛什么就往上抛什么。</li>
 * </ol>
 * {@link ConditionUserInfraService.ConditionResult} 与领域接口上的
 * {@link ConditionUserDomainService.ConditionResult} 是同一个嵌套 record
 * （实现类继承了领域接口的嵌套类型），因此这里无需任何转换。
 * <p>
 * 刻意不加 {@code @Primary}：按接口类型注入即可被 Spring 唯一匹配。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class ConditionUserGatewayAdapter implements ConditionUserGateway {

    private final ConditionUserInfraService conditionUserInfraService;

    @Override
    public List<String> resolveConditionUser(ConditionConfig config, UserResolveContext ctx) {
        return conditionUserInfraService.resolveConditionUser(config, ctx);
    }

    @Override
    public ConditionUserDomainService.ConditionResult evaluateFieldCondition(SingleCondition condition, UserResolveContext ctx) {
        return conditionUserInfraService.evaluateFieldCondition(condition, ctx);
    }

    @Override
    public ConditionUserDomainService.ConditionResult evaluateStepApproverCondition(SingleCondition condition, UserResolveContext ctx) {
        return conditionUserInfraService.evaluateStepApproverCondition(condition, ctx);
    }

    @Override
    public ConditionUserDomainService.ConditionResult evaluateUserAttrCondition(SingleCondition condition, UserResolveContext ctx) {
        return conditionUserInfraService.evaluateUserAttrCondition(condition, ctx);
    }
}