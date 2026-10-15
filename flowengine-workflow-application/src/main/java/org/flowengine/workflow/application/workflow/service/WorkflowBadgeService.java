package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.vo.WorkflowBadgeVO;
import org.flowengine.workflow.domain.model.workflow.WorkflowBadge;
import org.flowengine.workflow.domain.repository.WorkflowBadgeRepository;
import org.flowengine.workflow.application.workflow.util.BatchQueryUtil;
import org.flowengine.workflow.application.workflow.dto.WorkflowBadgeDTO;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 角标服务
 */
@Service
@RequiredArgsConstructor
public class WorkflowBadgeService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(WorkflowBadgeService.class);

    private final WorkflowBadgeRepository badgeRepository;

    /**
     * 失效策略（P2-1 整改）：缓存键为 `'procId:' + procId`。saveBadge / updateBadge 均带 procId，
     * 按 procId 精确失效；refreshBadge 只传 userId，受影响的是该用户下全部 procId 键
     * （键集合未知），保留整命名空间失效。
     */
    private static final String CACHE_NAME = "workflow:badge";

    /**
     * 根据流程定义ID获取角标
     */
    @Cacheable(value = CACHE_NAME, key = "'procId:' + #procId")
    public WorkflowBadgeDTO getByProcId(String procId) {
        WorkflowBadge badge = badgeRepository.selectByProcId(procId);
        return convertToDTO(badge);
    }

    /**
     * 批量获取流程定义角标
     * <p>
     * 原先循环 selectByProcId 会按流程条数打库。改为一次批量查回后按 procId 归组：
     * proc_id 与 user_id 是一对多关系，单条查询用 LIMIT 1 取的是「任意一条」，
     * 这里用 putIfAbsent 取到的同样是其中一条，语义一致；查不到的 procId 仍补 0。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    public Map<String, Integer> getBatchByProcIds(List<String> procIds) {
        Map<String, Integer> result = new HashMap<>();
        if (procIds == null || procIds.isEmpty()) {
            return result;
        }
        List<WorkflowBadge> rows = BatchQueryUtil.queryInBatches(
                procIds, BatchQueryUtil.DEFAULT_BATCH_SIZE, badgeRepository::selectByProcIds);
        Map<String, WorkflowBadge> byProcId = new HashMap<>(Math.max(16, rows.size() * 2));
        for (WorkflowBadge row : rows) {
            byProcId.putIfAbsent(row.getProcId(), row);
        }
        for (String procId : procIds) {
            WorkflowBadge badge = byProcId.get(procId);
            result.put(procId, badge != null ? badge.getTotalCount() : 0);
        }
        return result;
    }

    /**
     * 获取用户总角标数
     */
    public Long getTotalBadge(Long userId) {
        Long total = badgeRepository.selectTotalCountByUserId(userId);
        return total != null ? total : 0L;
    }

    /**
     * 刷新用户角标
     */
    // 入参只有 userId，该用户下所有 procId 角标键都可能变更，保留整命名空间失效
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void refreshBadge(Long userId, Integer todoCount, Integer doneCount, Integer ccCount) {
        log.info("刷新用户角标: userId={}, todoCount={}, doneCount={}, ccCount={}", userId, todoCount, doneCount, ccCount);

        Integer totalCount = todoCount + doneCount + ccCount;
        WorkflowBadge badge = badgeRepository.selectByUserId(userId).stream()
                .filter(b -> b.getProcId() != null)
                .findFirst()
                .orElse(null);

        if (badge != null) {
            badgeRepository.updateBadge(badge.getProcId(), userId, todoCount, doneCount, ccCount, totalCount);
        }
    }

    /**
     * 获取用户的角标列表
     */
    public List<WorkflowBadgeVO> getUserBadges(Long userId) {
        List<WorkflowBadge> badgeList = badgeRepository.selectByUserId(userId);
        return WorkflowPOConverter.INSTANCE.toWorkflowBadgeVOListFromDomain(badgeList);
    }

    /**
     * 保存角标
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, key = "'procId:' + #procId")
    public void saveBadge(String procId, Long userId, Integer todoCount, Integer doneCount, Integer ccCount) {
        WorkflowBadge badge = new WorkflowBadge();
        badge.setProcId(procId);
        badge.setUserId(userId);
        badge.setTodoCount(todoCount);
        badge.setDoneCount(doneCount);
        badge.setCcCount(ccCount);
        badge.setTotalCount(todoCount + doneCount + ccCount);
        badge.setUpdateTime(LocalDateTime.now());
        badgeRepository.insert(badge);
    }

    /**
     * 更新角标
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, key = "'procId:' + #procId")
    public void updateBadge(String procId, Long userId, Integer todoCount, Integer doneCount, Integer ccCount) {
        Integer totalCount = todoCount + doneCount + ccCount;
        badgeRepository.updateBadge(procId, userId, todoCount, doneCount, ccCount, totalCount);
    }

    private WorkflowBadgeDTO convertToDTO(WorkflowBadge badge) {
        if (badge == null) {
            return null;
        }
        WorkflowBadgeDTO dto = new WorkflowBadgeDTO();
        dto.setProcId(badge.getProcId());
        dto.setTodoCount(badge.getTodoCount());
        dto.setDoneCount(badge.getDoneCount());
        dto.setCcCount(badge.getCcCount());
        dto.setTotalCount(badge.getTotalCount());
        return dto;
    }
}
