package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.vo.RelatedDataVO;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowRelatedDataMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowRelatedDataPO;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Related data application service - provides complete business logic for related data
 *
 * Functions:
 * - CRUD operations for related data
 * - Query by instance step
 * - Data type filtering
 * - Batch operations
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class RelatedDataApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(RelatedDataApplicationService.class);

    private final WorkflowRelatedDataMapper relatedDataMapper;

    private static final String CACHE_NAME = "workflow:relateddata";

    /**
     * Get related data list for process instance
     */
    public List<RelatedDataVO> getByInstId(String instId) {
        log.info("Get process instance related data: instId={}", instId);
        List<WorkflowRelatedDataPO> poList = relatedDataMapper.selectByInstId(instId);
        return WorkflowPOConverter.INSTANCE.toRelatedDataVOList(poList);
    }

    /**
     * Get related data for specific step of process instance
     */
    public List<RelatedDataVO> getByInstIdAndStepId(String instId, String stepId) {
        log.info("Get step related data: instId={}, stepId={}", instId, stepId);
        List<WorkflowRelatedDataPO> poList = relatedDataMapper.selectByInstIdAndStepId(instId, stepId);
        return WorkflowPOConverter.INSTANCE.toRelatedDataVOList(poList);
    }

    /**
     * Get related data detail
     */
    @Cacheable(value = CACHE_NAME, key = "'detail_' + #id")
    public RelatedDataVO getById(Long id) {
        log.info("Get related data detail: id={}", id);
        WorkflowRelatedDataPO po = relatedDataMapper.selectById(id);
        return WorkflowPOConverter.INSTANCE.toRelatedDataVO(po);
    }

    /**
     * Get all related data for specific data type
     */
    public List<RelatedDataVO> getByDataType(String instId, String dataType) {
        log.info("Get type related data: instId={}, dataType={}", instId, dataType);
        List<WorkflowRelatedDataPO> poList = relatedDataMapper.selectByInstIdAndType(instId, dataType);
        return WorkflowPOConverter.INSTANCE.toRelatedDataVOList(poList);
    }

    /**
     * Create related data
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public Long create(RelatedDataCreateRequest request) {
        log.info("Create related data: instId={}, dataType={}, dataKey={}",
                request.getInstId(), request.getDataType(), request.getDataKey());

        WorkflowRelatedDataPO data = new WorkflowRelatedDataPO();
        data.setInstId(request.getInstId());
        data.setStepId(request.getStepId());
        data.setDataType(request.getDataType());
        data.setDataKey(request.getDataKey());
        data.setDataValue(request.getDataValue());
        data.setCreateUser(request.getCreateUser());
        data.setCreateTime(LocalDateTime.now());

        relatedDataMapper.insert(data);
        log.info("Related data created successfully: id={}", data.getId());

        return data.getId();
    }

    /**
     * Update related data
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void update(Long id, RelatedDataUpdateRequest request) {
        log.info("Update related data: id={}", id);

        WorkflowRelatedDataPO data = relatedDataMapper.selectById(id);
        if (data == null) {
            throw new WorkflowBusinessException("Related data not found");
        }

        data.setDataType(request.getDataType());
        data.setDataKey(request.getDataKey());
        data.setDataValue(request.getDataValue());

        relatedDataMapper.updateById(data);
        log.info("Related data updated successfully: id={}", id);
    }

    /**
     * Delete related data
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void delete(Long id) {
        log.info("Delete related data: id={}", id);

        WorkflowRelatedDataPO data = relatedDataMapper.selectById(id);
        if (data == null) {
            throw new WorkflowBusinessException("Related data not found");
        }

        relatedDataMapper.deleteById(id);
        log.info("Related data deleted successfully: id={}", id);
    }

    /**
     * Batch create related data
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public int batchCreate(List<RelatedDataCreateRequest> requests) {
        log.info("Batch create related data: count={}", requests.size());

        int count = 0;
        for (RelatedDataCreateRequest request : requests) {
            try {
                create(request);
                count++;
            } catch (Exception e) {
                log.warn("Create related data failed: dataKey={}, error={}", request.getDataKey(), e.getMessage());
            }
        }

        return count;
    }

    /**
     * Batch delete related data
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public int batchDelete(List<Long> ids) {
        log.info("Batch delete related data: ids={}", ids);

        int count = 0;
        for (Long id : ids) {
            try {
                delete(id);
                count++;
            } catch (Exception e) {
                log.warn("Delete related data failed: id={}, error={}", id, e.getMessage());
            }
        }

        return count;
    }

    /**
     * Query by data type
     */
    public List<WorkflowRelatedDataPO> listByDataType(String instId, String dataType) {
        log.info("Query by data type: instId={}, dataType={}", instId, dataType);
        return relatedDataMapper.selectByInstIdAndType(instId, dataType);
    }

    /**
     * Check if data key exists
     */
    public boolean checkDataKeyExists(String instId, String stepId, String dataKey) {
        List<WorkflowRelatedDataPO> dataList = relatedDataMapper.selectByInstIdAndStepId(instId, stepId);
        return dataList.stream().anyMatch(d -> dataKey.equals(d.getDataKey()));
    }

    /**
     * Delete all related data for process instance
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void deleteByInstId(String instId) {
        log.info("Delete all related data for process instance: instId={}", instId);

        List<WorkflowRelatedDataPO> dataList = relatedDataMapper.selectByInstId(instId);
        for (WorkflowRelatedDataPO data : dataList) {
            relatedDataMapper.deleteById(data.getId());
        }

        log.info("Process instance related data deletion completed: count={}", dataList.size());
    }

    // ==================== Request DTOs ====================

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class RelatedDataCreateRequest {
        private String instId;
        private String stepId;
        private String dataType;
        private String dataKey;
        private String dataValue;
        private Long createUser;
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class RelatedDataUpdateRequest {
        private String dataType;
        private String dataKey;
        private String dataValue;
    }
}
