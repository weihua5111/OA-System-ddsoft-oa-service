package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowQuickOpinionGroupMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowQuickOpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowQuickOpinionGroupPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowQuickOpinionPO;
import org.flowengine.workflow.application.workflow.dto.QuickOpinionDTO;
import org.flowengine.workflow.application.workflow.dto.QuickOpinionGroupDTO;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Quick opinion service
 */
@Service
@RequiredArgsConstructor
public class WorkflowQuickOpinionService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(WorkflowQuickOpinionService.class);

    private final WorkflowQuickOpinionMapper opinionMapper;
    private final WorkflowQuickOpinionGroupMapper groupMapper;

    private static final String CACHE_NAME = "workflow:quickopinion";

    /**
     * Get user's quick opinion list
     */
    public List<QuickOpinionDTO> list(Long userId) {
        List<WorkflowQuickOpinionPO> opinions = opinionMapper.selectByUserId(userId);
        return opinions.stream().map(this::convertToDTO).collect(Collectors.toList());
    }

    /**
     * Get user's opinion group list
     */
    public List<QuickOpinionGroupDTO> groupList(Long userId) {
        List<WorkflowQuickOpinionGroupPO> groups = groupMapper.selectByUserId(userId);
        return groups.stream().map(this::convertGroupToDTO).collect(Collectors.toList());
    }

    /**
     * Save quick opinion
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public Long save(QuickOpinionDTO dto) {
        log.info("Save quick opinion: userId={}, opinionText={}", dto.getUserId(), dto.getOpinionText());

        WorkflowQuickOpinionPO opinion = new WorkflowQuickOpinionPO();
        opinion.setUserId(dto.getUserId());
        opinion.setGroupId(dto.getGroupId());
        opinion.setOpinionText(dto.getOpinionText());
        opinion.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);
        opinion.setCreateTime(LocalDateTime.now());
        opinion.setUpdateTime(LocalDateTime.now());

        opinionMapper.insert(opinion);
        return opinion.getId();
    }

    /**
     * Save opinion group
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public Long saveGroup(QuickOpinionGroupDTO dto) {
        log.info("Save opinion group: userId={}, groupName={}", dto.getUserId(), dto.getGroupName());

        WorkflowQuickOpinionGroupPO group = new WorkflowQuickOpinionGroupPO();
        group.setUserId(dto.getUserId());
        group.setGroupName(dto.getGroupName());
        group.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);
        group.setCreateTime(LocalDateTime.now());

        groupMapper.insert(group);
        return group.getId();
    }

    /**
     * Update quick opinion
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void update(Long opinionId, QuickOpinionDTO dto) {
        log.info("Update quick opinion: opinionId={}", opinionId);
        WorkflowQuickOpinionPO opinion = opinionMapper.selectById(opinionId);
        if (opinion == null) {
            throw new WorkflowBusinessException("Quick opinion not found");
        }

        opinion.setOpinionText(dto.getOpinionText());
        opinion.setGroupId(dto.getGroupId());
        opinion.setSortOrder(dto.getSortOrder());
        opinion.setUpdateTime(LocalDateTime.now());

        opinionMapper.updateById(opinion);
    }

    /**
     * Update opinion group
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void updateGroup(Long groupId, QuickOpinionGroupDTO dto) {
        log.info("Update opinion group: groupId={}", groupId);
        WorkflowQuickOpinionGroupPO group = groupMapper.selectById(groupId);
        if (group == null) {
            throw new WorkflowBusinessException("Opinion group not found");
        }

        group.setGroupName(dto.getGroupName());
        group.setSortOrder(dto.getSortOrder());

        groupMapper.updateById(group);
    }

    /**
     * Delete quick opinion
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void delete(Long opinionId) {
        log.info("Delete quick opinion: opinionId={}", opinionId);
        opinionMapper.deleteById(opinionId);
    }

    /**
     * Delete opinion group
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void deleteGroup(Long groupId) {
        log.info("Delete opinion group: groupId={}", groupId);
        groupMapper.deleteById(groupId);
    }

    /**
     * Reset to default
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void resetToDefault(Long userId) {
        log.info("Reset quick opinion to default: userId={}", userId);

        List<String> defaultOpinions = Arrays.asList(
            "Approve",
            "Reject",
            "Conditional Approval",
            "Please handle per process",
            "Reviewed",
            "Confirmed",
            "Please verify"
        );

        WorkflowQuickOpinionGroupPO defaultGroup = new WorkflowQuickOpinionGroupPO();
        defaultGroup.setUserId(userId);
        defaultGroup.setGroupName("Default Group");
        defaultGroup.setSortOrder(0);
        defaultGroup.setCreateTime(LocalDateTime.now());
        groupMapper.insert(defaultGroup);

        for (int i = 0; i < defaultOpinions.size(); i++) {
            WorkflowQuickOpinionPO opinion = new WorkflowQuickOpinionPO();
            opinion.setUserId(userId);
            opinion.setGroupId(defaultGroup.getId());
            opinion.setOpinionText(defaultOpinions.get(i));
            opinion.setSortOrder(i);
            opinion.setCreateTime(LocalDateTime.now());
            opinion.setUpdateTime(LocalDateTime.now());
            opinionMapper.insert(opinion);
        }
    }

    private QuickOpinionDTO convertToDTO(WorkflowQuickOpinionPO po) {
        if (po == null) {
            return null;
        }
        QuickOpinionDTO dto = new QuickOpinionDTO();
        dto.setId(po.getId());
        dto.setUserId(po.getUserId());
        dto.setGroupId(po.getGroupId());
        dto.setOpinionText(po.getOpinionText());
        dto.setSortOrder(po.getSortOrder());

        if (po.getGroupId() != null) {
            WorkflowQuickOpinionGroupPO group = groupMapper.selectById(po.getGroupId());
            if (group != null) {
                dto.setGroupName(group.getGroupName());
            }
        }
        return dto;
    }

    private QuickOpinionGroupDTO convertGroupToDTO(WorkflowQuickOpinionGroupPO po) {
        if (po == null) {
            return null;
        }
        QuickOpinionGroupDTO dto = new QuickOpinionGroupDTO();
        dto.setId(po.getId());
        dto.setUserId(po.getUserId());
        dto.setGroupName(po.getGroupName());
        dto.setSortOrder(po.getSortOrder());
        return dto;
    }
}
