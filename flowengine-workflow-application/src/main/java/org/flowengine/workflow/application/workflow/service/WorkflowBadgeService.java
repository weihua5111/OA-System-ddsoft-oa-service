package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.vo.WorkflowBadgeVO;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowBadgeMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowBadgePO;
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

    private final WorkflowBadgeMapper badgeMapper;

    private static final String CACHE_NAME = "workflow:badge";

    /**
     * 根据流程定义ID获取角标
     */
    @Cacheable(value = CACHE_NAME, key = "'procId:' + #procId")
    public WorkflowBadgeDTO getByProcId(String procId) {
        WorkflowBadgePO po = badgeMapper.selectByProcId(procId);
        return convertToDTO(po);
    }

    /**
     * 批量获取流程定义角标
     */
    public Map<String, Integer> getBatchByProcIds(List<String> procIds) {
        Map<String, Integer> result = new HashMap<>();
        for (String procId : procIds) {
            WorkflowBadgePO po = badgeMapper.selectByProcId(procId);
            result.put(procId, po != null ? po.getTotalCount() : 0);
        }
        return result;
    }

    /**
     * 获取用户总角标数
     */
    public Long getTotalBadge(Long userId) {
        Long total = badgeMapper.selectTotalCountByUserId(userId);
        return total != null ? total : 0L;
    }

    /**
     * 刷新用户角标
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void refreshBadge(Long userId, Integer todoCount, Integer doneCount, Integer ccCount) {
        log.info("刷新用户角标: userId={}, todoCount={}, doneCount={}, ccCount={}", userId, todoCount, doneCount, ccCount);

        Integer totalCount = todoCount + doneCount + ccCount;
        WorkflowBadgePO badge = badgeMapper.selectByUserId(userId).stream()
                .filter(b -> b.getProcId() != null)
                .findFirst()
                .orElse(null);

        if (badge != null) {
            badgeMapper.updateBadge(badge.getProcId(), userId, todoCount, doneCount, ccCount, totalCount);
        }
    }

    /**
     * 获取用户的角标列表
     */
    public List<WorkflowBadgeVO> getUserBadges(Long userId) {
        List<WorkflowBadgePO> poList = badgeMapper.selectByUserId(userId);
        return WorkflowPOConverter.INSTANCE.toWorkflowBadgeVOList(poList);
    }

    /**
     * 保存角标
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void saveBadge(String procId, Long userId, Integer todoCount, Integer doneCount, Integer ccCount) {
        WorkflowBadgePO badge = new WorkflowBadgePO();
        badge.setProcId(procId);
        badge.setUserId(userId);
        badge.setTodoCount(todoCount);
        badge.setDoneCount(doneCount);
        badge.setCcCount(ccCount);
        badge.setTotalCount(todoCount + doneCount + ccCount);
        badge.setUpdateTime(LocalDateTime.now());
        badgeMapper.insert(badge);
    }

    /**
     * 更新角标
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void updateBadge(String procId, Long userId, Integer todoCount, Integer doneCount, Integer ccCount) {
        Integer totalCount = todoCount + doneCount + ccCount;
        badgeMapper.updateBadge(procId, userId, todoCount, doneCount, ccCount, totalCount);
    }

    private WorkflowBadgeDTO convertToDTO(WorkflowBadgePO po) {
        if (po == null) {
            return null;
        }
        WorkflowBadgeDTO dto = new WorkflowBadgeDTO();
        dto.setProcId(po.getProcId());
        dto.setTodoCount(po.getTodoCount());
        dto.setDoneCount(po.getDoneCount());
        dto.setCcCount(po.getCcCount());
        dto.setTotalCount(po.getTotalCount());
        return dto;
    }
}
