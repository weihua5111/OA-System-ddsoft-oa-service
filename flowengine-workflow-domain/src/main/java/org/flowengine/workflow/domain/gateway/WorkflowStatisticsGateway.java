package org.flowengine.workflow.domain.gateway;

import org.flowengine.workflow.domain.model.value.ProcessInstanceStatisticsVO;

/**
 * 流程实例统计网关（domain 端口）。
 *
 * <p><b>为什么存在</b>：架构红线 R4 规定「application 层不得依赖 infrastructure 层」。
 * {@code ProcessInstanceStatisticsApplicationService} 此前直接注入
 * {@code org.flowengine.workflow.infrastructure.service.WorkflowStatisticsInfraService}。
 * 本端口把该门面收敛为纯领域语义。
 *
 * <p><b>类型边界</b>：返回值 {@link ProcessInstanceStatisticsVO} 本身就是领域值对象
 * （位于 {@code domain.model.value}），因此本端口不需要在适配器里做任何字段转换，
 * infrastructure 的 {@code InstInfoPO} / Flowable 计数等实现细节全部封在适配器内部。
 *
 * <p><b>绞杀者模式</b>：只搬应用服务真实调用的 3 个方法；
 * {@code getCacheHitRate / recordCacheHit / recordCacheMiss} 是基础设施侧的内部计数，
 * 当前无 application 调用方，刻意不搬。
 *
 * @author chenweihua
 * @since JDK 25
 */
public interface WorkflowStatisticsGateway {

    /**
     * 计算某个用户的实例统计（待办 / 已办 / 我发起 / 进行中 / 已完成 / 已终止 / 已撤回）。
     *
     * @param userId 用户ID
     * @return 统计结果值对象
     */
    ProcessInstanceStatisticsVO computeUserStatistics(String userId);

    /**
     * 计算全流程实例的总体统计。
     *
     * @return 统计结果值对象
     */
    ProcessInstanceStatisticsVO computeOverallStatistics();

    /**
     * 按分组统计实例数量。
     *
     * @param groupId 分组ID
     * @return 统计结果值对象
     */
    ProcessInstanceStatisticsVO computeGroupStatistics(String groupId);
}