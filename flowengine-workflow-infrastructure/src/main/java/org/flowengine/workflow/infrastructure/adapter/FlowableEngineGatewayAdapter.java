package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.springframework.stereotype.Component;

/**
 * {@link FlowableEngineGateway} 的 infrastructure 实现（薄委托）。
 *
 * <p>把领域端口转接到 {@link FlowableEngineService}。本类<b>刻意不加 {@code @Primary}</b>：
 * 本仓同类适配器（{@code ProcessDefinitionRepositoryAdapter} 等）一律不加，
 * 按接口类型注入即可被 Spring 唯一匹配；加了只会造成主 bean 争夺。
 *
 * <p><b>薄委托是本类的第一约束</b>，具体指三件事：
 * <ol>
 *   <li><b>不加加工</b>：不判空、不 trim、不兜底替换、不加日志分支、不加自己的事务边界；</li>
 *   <li><b>不吞异常</b>：引擎抛什么就往上抛什么，让 application 层决定如何翻译；</li>
 *   <li><b>不改返回值语义</b>：{@code deployProcess} 唯一的加工是
 *       {@code Deployment → String deploymentId} 这一层<b>类型收敛</b>——引擎返回的是
 *       {@code org.flowable.engine.repository.Deployment}，那是 Flowable 的类型，
 *       不能漏进 domain（domain 模块根本没有 flowable 依赖）。
 *       而两个调用方（{@code ModelDesignApplicationService#deploy}）本来就只用 {@code getId()}，
 *       因此这层收敛不丢任何信息。</li>
 * </ol>
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class FlowableEngineGatewayAdapter implements FlowableEngineGateway {

    private final FlowableEngineService flowableEngineService;

    /**
     * {@inheritDoc}
     * <p>四个参数原样转交，{@code modelVersion} 即便为 {@code null} 也不做任何兜底替换
     * （引擎侧本就忽略该参数，这里保持调用契约逐字不变）。
     */
    @Override
    public String deployProcess(String processKey, String processName, String bpmnXml, Integer modelVersion) {
        return flowableEngineService.deployProcess(processKey, processName, bpmnXml, modelVersion).getId();
    }

    /**
     * {@inheritDoc}
     * <p>Key 原样转交，包括 {@code null} / 空白串——幂等判断留在引擎侧，适配器不抢这个决策。
     */
    @Override
    public void undeployProcess(String processDefinitionKey) {
        flowableEngineService.deleteProcessDefinitionByKey(processDefinitionKey);
    }
}
