package org.flowengine.workflow.infrastructure.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.model.value.ProcessInstanceStatisticsVO;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.springframework.stereotype.Service;

import java.util.concurrent.atomic.AtomicLong;

/**
 * 流程实例统计基础设施服务
 * 负责统计数据的查询与聚合，实现类属于 Infrastructure 层，
 * 通过 Domain 层定义的 {@link ProcessInstanceStatisticsVO} 值对象返回结果。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowStatisticsInfraService {

    private final InstInfoMapper instInfoMapper;
    private final FlowableEngineService flowableEngineService;

    private final AtomicLong cacheHitCount = new AtomicLong(0);
    private final AtomicLong cacheMissCount = new AtomicLong(0);

    public ProcessInstanceStatisticsVO computeUserStatistics(String userId) {
        log.debug("Infra服务-计算用户统计: userId={}", userId);

        ProcessInstanceStatisticsVO result = ProcessInstanceStatisticsVO.builder()
                .userId(userId)
                .timestamp(System.currentTimeMillis())
                .build();

        result.setTodoCount(flowableEngineService.countTasksByAssignee(userId));
        result.setDoneCount(flowableEngineService.countHistoricTasksByAssignee(userId));
        result.setRunningCount(flowableEngineService.countRunningInstancesByStarter(userId));
        result.setCompletedCount(flowableEngineService.countCompletedInstancesByStarter(userId));
        result.setMyStartCount(flowableEngineService.countHistoricProcessInstancesByStarter(userId));

        result.setTerminatedCount(instInfoMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>()
                        .eq(InstInfoPO::getStarter, userId)
                        .eq(InstInfoPO::getStatus, 9)
                        .eq(InstInfoPO::getDeleteStatus, 0)
        ));

        result.setWithdrawnCount(instInfoMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>()
                        .eq(InstInfoPO::getStarter, userId)
                        .eq(InstInfoPO::getStatus, 0)
                        .eq(InstInfoPO::getDeleteStatus, 0)
        ));

        result.setTotalCount(result.getTodoCount() + result.getDoneCount() + result.getMyStartCount() + result.getTerminatedCount());

        return result;
    }

    public ProcessInstanceStatisticsVO computeOverallStatistics() {
        log.debug("Infra服务-计算全局统计");

        ProcessInstanceStatisticsVO result = ProcessInstanceStatisticsVO.builder()
                .timestamp(System.currentTimeMillis())
                .build();

        result.setTodoCount(instInfoMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>()
                        .in(InstInfoPO::getStatus, 1, 2)
                        .eq(InstInfoPO::getDeleteStatus, 0)
        ));

        result.setRunningCount(instInfoMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>()
                        .in(InstInfoPO::getStatus, 1, 2)
                        .eq(InstInfoPO::getDeleteStatus, 0)
        ));

        result.setCompletedCount(instInfoMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>()
                        .eq(InstInfoPO::getStatus, 3)
                        .eq(InstInfoPO::getDeleteStatus, 0)
        ));

        result.setTotalCount(instInfoMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>()
                        .eq(InstInfoPO::getDeleteStatus, 0)
        ));

        return result;
    }

    public ProcessInstanceStatisticsVO computeGroupStatistics(String groupId) {
        log.debug("Infra服务-计算分组统计: groupId={}", groupId);

        ProcessInstanceStatisticsVO result = ProcessInstanceStatisticsVO.builder()
                .groupId(groupId)
                .timestamp(System.currentTimeMillis())
                .build();

        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
        wrapper.eq(InstInfoPO::getDeleteStatus, 0);
        result.setTotalCount(instInfoMapper.selectCount(wrapper));

        var runningWrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
        runningWrapper.eq(InstInfoPO::getDeleteStatus, 0)
                .in(InstInfoPO::getStatus, 1, 2);
        result.setRunningCount(instInfoMapper.selectCount(runningWrapper));

        var completedWrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
        completedWrapper.eq(InstInfoPO::getDeleteStatus, 0)
                .eq(InstInfoPO::getStatus, 3);
        result.setCompletedCount(instInfoMapper.selectCount(completedWrapper));

        return result;
    }

    public double getCacheHitRate() {
        long hits = cacheHitCount.get();
        long misses = cacheMissCount.get();
        long total = hits + misses;
        return total > 0 ? (double) hits / total : 0.0;
    }

    public void recordCacheHit() {
        cacheHitCount.incrementAndGet();
    }

    public void recordCacheMiss() {
        cacheMissCount.incrementAndGet();
    }
}
