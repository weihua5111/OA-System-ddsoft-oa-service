package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceStatisticsDTO;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstCCMapper;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * 流程徽章应用服务
 * 对接真实待办/已办/发起/收藏/抄送统计，供门户角标使用。
 *
 * 开发时间：2026-09-11
 * 作者：chenweihua
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowBadgeApplicationService {

    private final ProcessInstanceStatisticsService statisticsService;
    private final FavoriteProcessApplicationService favoriteProcessApplicationService;
    private final InstCCMapper instCCMapper;
    private final FlowableEngineService flowableEngineService;

    /**
     * 获取待办数量
     */
    public long getTodoCount(String userId) {
        Long todo = safeStats(userId).getTodoCount();
        return todo != null ? todo : 0L;
    }

    /**
     * 获取已办数量
     */
    public long getDoneCount(String userId) {
        Long done = safeStats(userId).getDoneCount();
        return done != null ? done : 0L;
    }

    /**
     * 获取发起数量
     */
    public long getApplyCount(String userId) {
        Long apply = safeStats(userId).getMyStartCount();
        return apply != null ? apply : 0L;
    }

    /**
     * 获取收藏数量（流程定义收藏）
     */
    public long getFavoriteCount(String userId) {
        if (userId == null || userId.isBlank()) {
            return 0L;
        }
        return favoriteProcessApplicationService.getFavoriteCount(userId);
    }

    /**
     * 获取抄送数量（抄送给我且有效）
     */
    public long getCcCount(String userId) {
        if (userId == null || userId.isBlank()) {
            return 0L;
        }
        return instCCMapper.countCcToUserActive(userId);
    }

    /**
     * 获取所有徽章统计（一次取统计结果，避免重复查缓存）
     */
    public Map<String, Object> getAllBadges(String userId) {
        log.debug("获取所有徽章统计: userId={}", userId);
        ProcessInstanceStatisticsDTO stats = safeStats(userId);
        Map<String, Object> result = new HashMap<>(8);
        result.put("todoCount", stats.getTodoCount() != null ? stats.getTodoCount() : 0L);
        result.put("doneCount", stats.getDoneCount() != null ? stats.getDoneCount() : 0L);
        result.put("applyCount", stats.getMyStartCount() != null ? stats.getMyStartCount() : 0L);
        result.put("favoriteCount", getFavoriteCount(userId));
        result.put("ccCount", getCcCount(userId));
        return result;
    }

    /**
     * 刷新徽章缓存（复用统计服务缓存刷新）
     */
    public void refreshBadge(String userId) {
        if (userId == null || userId.isBlank()) {
            return;
        }
        log.info("刷新徽章缓存: userId={}", userId);
        statisticsService.refreshUserCache(userId);
    }

    /**
     * 获取指定流程定义下的待办数量
     */
    public long getProcessTodoCount(String procKey, String userId) {
        if (procKey == null || procKey.isBlank() || userId == null || userId.isBlank()) {
            return 0L;
        }
        return flowableEngineService.countTasksByAssigneeAndProcKey(userId, procKey);
    }

    private ProcessInstanceStatisticsDTO safeStats(String userId) {
        if (userId == null || userId.isBlank()) {
            ProcessInstanceStatisticsDTO empty = new ProcessInstanceStatisticsDTO();
            empty.setTodoCount(0L);
            empty.setDoneCount(0L);
            empty.setMyStartCount(0L);
            return empty;
        }
        return statisticsService.countDoAndDealInstNum(userId);
    }
}
