package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.gateway.WorkflowStatisticsGateway;
import org.flowengine.workflow.domain.model.value.ProcessInstanceStatisticsVO;
import org.flowengine.workflow.infrastructure.service.WorkflowStatisticsInfraService;
import org.springframework.stereotype.Component;

/**
 * {@link WorkflowStatisticsGateway} 的 infrastructure 实现（薄委托）。
 *
 * <p>把领域端口转接到 {@link WorkflowStatisticsInfraService}（统计门面，
 * 内部走 InstInfoMapper 与 FlowableEngineService）。本类只做两件事：
 * <ol>
 *   <li><b>参数原样转交</b>：不判空、不 trim、不兜底替换；</li>
 *   <li><b>类型已是领域类型</b>：基础设施侧返回的 {@link ProcessInstanceStatisticsVO}
 *       本身就是领域值对象，适配器无需做任何字段搬运，也不引入
 *       {@code InstInfoPO} / LambdaQueryWrapper 等实现细节。</li>
 *   <li><b>不吞异常</b>：基础设施抛什么就往上抛什么。</li>
 * </ol>
 * 刻意不加 {@code @Primary}：按接口类型注入即可被 Spring 唯一匹配。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class WorkflowStatisticsGatewayAdapter implements WorkflowStatisticsGateway {

    private final WorkflowStatisticsInfraService statisticsInfraService;

    @Override
    public ProcessInstanceStatisticsVO computeUserStatistics(String userId) {
        return statisticsInfraService.computeUserStatistics(userId);
    }

    @Override
    public ProcessInstanceStatisticsVO computeOverallStatistics() {
        return statisticsInfraService.computeOverallStatistics();
    }

    @Override
    public ProcessInstanceStatisticsVO computeGroupStatistics(String groupId) {
        return statisticsInfraService.computeGroupStatistics(groupId);
    }
}