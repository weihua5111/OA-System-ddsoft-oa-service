package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.vo.StampVO;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowStampMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowStampPO;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Stamp application service - provides complete business logic for stamps
 *
 * Functions:
 * - CRUD operations for stamps
 * - Default stamp settings
 * - Stamp type management
 * - Stamp usage statistics
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class StampApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(StampApplicationService.class);

    private final WorkflowStampMapper stampMapper;

    private static final String CACHE_NAME = "workflow:stamp";

    /**
     * Get all stamps for user
     */
    public List<StampVO> getUserStamps(Long userId) {
        log.info("Get user stamp list: userId={}", userId);
        List<WorkflowStampPO> poList = stampMapper.selectByUserId(userId);
        return WorkflowPOConverter.INSTANCE.toStampVOList(poList);
    }

    /**
     * Get stamp detail
     */
    @Cacheable(value = CACHE_NAME, key = "'detail_' + #id")
    public StampVO getStampById(Long id) {
        log.info("Get stamp detail: id={}", id);
        WorkflowStampPO po = stampMapper.selectById(id);
        return WorkflowPOConverter.INSTANCE.toStampVO(po);
    }

    /**
     * Get user's default stamp
     */
    public StampVO getDefaultStamp(Long userId) {
        log.info("Get user default stamp: userId={}", userId);
        WorkflowStampPO po = stampMapper.selectDefaultByUserId(userId);
        return WorkflowPOConverter.INSTANCE.toStampVO(po);
    }

    /**
     * Create stamp
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public Long createStamp(StampCreateRequest request) {
        log.info("Create stamp: userId={}, stampName={}", request.getUserId(), request.getStampName());

        // If set as default, clear other defaults first
        if (Boolean.TRUE.equals(request.getIsDefault())) {
            stampMapper.clearDefaultByUserId(request.getUserId());
        }

        WorkflowStampPO stamp = new WorkflowStampPO();
        stamp.setUserId(request.getUserId());
        stamp.setStampName(request.getStampName());
        stamp.setStampPath(request.getStampPath());
        stamp.setStampType(request.getStampType());
        stamp.setIsDefault(request.getIsDefault());
        stamp.setWidth(request.getWidth());
        stamp.setHeight(request.getHeight());
        stamp.setDelFlag(0);
        stamp.setCreateTime(LocalDateTime.now());
        stamp.setUpdateTime(LocalDateTime.now());

        stampMapper.insert(stamp);
        log.info("Stamp created successfully: id={}", stamp.getId());

        return stamp.getId();
    }

    /**
     * Update stamp
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void updateStamp(StampUpdateRequest request) {
        log.info("Update stamp: id={}", request.getId());

        WorkflowStampPO stamp = stampMapper.selectById(request.getId());
        if (stamp == null) {
            throw new WorkflowBusinessException("Stamp not found");
        }

        // If set as default, clear other defaults first
        if (Boolean.TRUE.equals(request.getIsDefault())) {
            stampMapper.clearDefaultByUserId(stamp.getUserId());
        }

        stamp.setStampName(request.getStampName());
        stamp.setStampPath(request.getStampPath());
        stamp.setStampType(request.getStampType());
        stamp.setIsDefault(request.getIsDefault());
        stamp.setWidth(request.getWidth());
        stamp.setHeight(request.getHeight());
        stamp.setUpdateTime(LocalDateTime.now());

        stampMapper.updateById(stamp);
        log.info("Stamp updated successfully: id={}", request.getId());
    }

    /**
     * Delete stamp
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void deleteStamp(Long id, Long userId) {
        log.info("Delete stamp: id={}, userId={}", id, userId);

        WorkflowStampPO stamp = stampMapper.selectById(id);
        if (stamp == null) {
            throw new WorkflowBusinessException("Stamp not found");
        }

        if (!stamp.getUserId().equals(userId)) {
            throw new WorkflowBusinessException("No permission to delete this stamp");
        }

        stamp.setDelFlag(1);
        stamp.setUpdateTime(LocalDateTime.now());
        stampMapper.updateById(stamp);

        log.info("Stamp deleted successfully: id={}", id);
    }

    /**
     * Set default stamp
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void setDefaultStamp(Long id, Long userId) {
        log.info("Set default stamp: id={}, userId={}", id, userId);

        WorkflowStampPO stamp = stampMapper.selectById(id);
        if (stamp == null) {
            throw new WorkflowBusinessException("Stamp not found");
        }

        if (!stamp.getUserId().equals(userId)) {
            throw new WorkflowBusinessException("No permission to operate this stamp");
        }

        // Clear other default stamps for user
        stampMapper.clearDefaultByUserId(userId);

        // Set current stamp as default
        stampMapper.setDefault(id);

        log.info("Default stamp set successfully: id={}", id);
    }

    /**
     * Batch delete stamps
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public int batchDeleteStamps(List<Long> ids, Long userId) {
        log.info("Batch delete stamps: ids={}, userId={}", ids, userId);

        int count = 0;
        for (Long id : ids) {
            try {
                deleteStamp(id, userId);
                count++;
            } catch (Exception e) {
                log.warn("Delete stamp failed: id={}, error={}", id, e.getMessage());
            }
        }

        return count;
    }

    /**
     * Check if stamp name exists
     */
    public boolean checkStampNameExists(Long userId, String stampName, Long excludeId) {
        List<WorkflowStampPO> stamps = stampMapper.selectByUserId(userId);
        return stamps.stream()
                .filter(s -> excludeId == null || !s.getId().equals(excludeId))
                .anyMatch(s -> s.getStampName().equals(stampName));
    }

    // ==================== Request DTOs ====================

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class StampCreateRequest {
        private Long userId;
        private String stampName;
        private String stampPath;
        private String stampType;
        private Boolean isDefault;
        private Integer width;
        private Integer height;
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class StampUpdateRequest {
        private Long id;
        private String stampName;
        private String stampPath;
        private String stampType;
        private Boolean isDefault;
        private Integer width;
        private Integer height;
    }
}
