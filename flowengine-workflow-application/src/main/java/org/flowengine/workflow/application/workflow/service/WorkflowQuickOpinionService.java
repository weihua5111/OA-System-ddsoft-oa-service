package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.opinion.QuickOpinion;
import org.flowengine.workflow.domain.model.opinion.QuickOpinionGroup;
import org.flowengine.workflow.domain.repository.QuickOpinionGroupRepository;
import org.flowengine.workflow.domain.repository.QuickOpinionRepository;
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

    private final QuickOpinionRepository opinionRepository;
    private final QuickOpinionGroupRepository groupRepository;

    private static final String CACHE_NAME = "workflow:quickopinion";

    /**
     * Get user's quick opinion list
     */
    public List<QuickOpinionDTO> list(Long userId) {
        List<QuickOpinion> opinions = opinionRepository.selectByUserId(userId);
        return opinions.stream().map(this::convertToDTO).collect(Collectors.toList());
    }

    /**
     * Get user's opinion group list
     */
    public List<QuickOpinionGroupDTO> groupList(Long userId) {
        List<QuickOpinionGroup> groups = groupRepository.selectByUserId(userId);
        return groups.stream().map(this::convertGroupToDTO).collect(Collectors.toList());
    }

    /**
     * Save quick opinion
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public Long save(QuickOpinionDTO dto) {
        log.info("Save quick opinion: userId={}, opinionText={}", dto.getUserId(), dto.getOpinionText());

        QuickOpinion opinion = new QuickOpinion();
        opinion.setUserId(dto.getUserId());
        opinion.setGroupId(dto.getGroupId());
        opinion.setOpinionText(dto.getOpinionText());
        opinion.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);
        opinion.setCreateTime(LocalDateTime.now());
        opinion.setUpdateTime(LocalDateTime.now());

        return opinionRepository.insert(opinion).getId();
    }

    /**
     * Save opinion group
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public Long saveGroup(QuickOpinionGroupDTO dto) {
        log.info("Save opinion group: userId={}, groupName={}", dto.getUserId(), dto.getGroupName());

        QuickOpinionGroup group = new QuickOpinionGroup();
        group.setUserId(dto.getUserId());
        group.setGroupName(dto.getGroupName());
        group.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);
        group.setCreateTime(LocalDateTime.now());

        return groupRepository.insert(group).getId();
    }

    /**
     * Update quick opinion
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void update(Long opinionId, QuickOpinionDTO dto) {
        log.info("Update quick opinion: opinionId={}", opinionId);
        QuickOpinion opinion = opinionRepository.selectById(opinionId);
        if (opinion == null) {
            throw new WorkflowBusinessException("Quick opinion not found");
        }

        opinion.setOpinionText(dto.getOpinionText());
        opinion.setGroupId(dto.getGroupId());
        opinion.setSortOrder(dto.getSortOrder());
        opinion.setUpdateTime(LocalDateTime.now());

        opinionRepository.updateById(opinion);
    }

    /**
     * Update opinion group
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void updateGroup(Long groupId, QuickOpinionGroupDTO dto) {
        log.info("Update opinion group: groupId={}", groupId);
        QuickOpinionGroup group = groupRepository.selectById(groupId);
        if (group == null) {
            throw new WorkflowBusinessException("Opinion group not found");
        }

        group.setGroupName(dto.getGroupName());
        group.setSortOrder(dto.getSortOrder());

        groupRepository.updateById(group);
    }

    /**
     * Delete quick opinion
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void delete(Long opinionId) {
        log.info("Delete quick opinion: opinionId={}", opinionId);
        opinionRepository.deleteById(opinionId);
    }

    /**
     * Delete opinion group
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void deleteGroup(Long groupId) {
        log.info("Delete opinion group: groupId={}", groupId);
        groupRepository.deleteById(groupId);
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

        QuickOpinionGroup defaultGroup = new QuickOpinionGroup();
        defaultGroup.setUserId(userId);
        defaultGroup.setGroupName("Default Group");
        defaultGroup.setSortOrder(0);
        defaultGroup.setCreateTime(LocalDateTime.now());
        defaultGroup = groupRepository.insert(defaultGroup);

        for (int i = 0; i < defaultOpinions.size(); i++) {
            QuickOpinion opinion = new QuickOpinion();
            opinion.setUserId(userId);
            opinion.setGroupId(defaultGroup.getId());
            opinion.setOpinionText(defaultOpinions.get(i));
            opinion.setSortOrder(i);
            opinion.setCreateTime(LocalDateTime.now());
            opinion.setUpdateTime(LocalDateTime.now());
            opinionRepository.insert(opinion);
        }
    }

    private QuickOpinionDTO convertToDTO(QuickOpinion po) {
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
            QuickOpinionGroup group = groupRepository.selectById(po.getGroupId());
            if (group != null) {
                dto.setGroupName(group.getGroupName());
            }
        }
        return dto;
    }

    private QuickOpinionGroupDTO convertGroupToDTO(QuickOpinionGroup po) {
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
