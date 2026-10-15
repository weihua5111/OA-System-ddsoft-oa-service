package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.vo.RelatedDataVO;
import org.flowengine.workflow.domain.model.instance.WorkflowRelatedData;
import org.flowengine.workflow.domain.repository.WorkflowRelatedDataRepository;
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

    private final WorkflowRelatedDataRepository relatedDataRepository;

    /**
     * 失效策略（P2-1 整改）：新增不产生失效，改删按主键精确失效；
     * batchCreate / batchDelete / deleteByInstId 影响的键集合未知（且循环内为同类自调用），
     * 保留整命名空间失效。注意该命名空间与 WorkflowRelatedDataService 共用。
     */
    private static final String CACHE_NAME = "workflow:relateddata";

    /**
     * Get related data list for process instance
     */
    public List<RelatedDataVO> getByInstId(String instId) {
        log.info("Get process instance related data: instId={}", instId);
        List<WorkflowRelatedData> dataList = relatedDataRepository.findByInstId(instId);
        return WorkflowPOConverter.INSTANCE.toRelatedDataVOListFromDomain(dataList);
    }

    /**
     * Get related data for specific step of process instance
     */
    public List<RelatedDataVO> getByInstIdAndStepId(String instId, String stepId) {
        log.info("Get step related data: instId={}, stepId={}", instId, stepId);
        List<WorkflowRelatedData> dataList = relatedDataRepository.findByInstIdAndStepId(instId, stepId);
        return WorkflowPOConverter.INSTANCE.toRelatedDataVOListFromDomain(dataList);
    }

    /**
     * Get related data detail
     */
    @Cacheable(value = CACHE_NAME, key = "'detail_' + #id")
    public RelatedDataVO getById(Long id) {
        log.info("Get related data detail: id={}", id);
        WorkflowRelatedData data = relatedDataRepository.findById(id);
        return WorkflowPOConverter.INSTANCE.toRelatedDataVOFromDomain(data);
    }

    /**
     * Get all related data for specific data type
     */
    public List<RelatedDataVO> getByDataType(String instId, String dataType) {
        log.info("Get type related data: instId={}, dataType={}", instId, dataType);
        List<WorkflowRelatedData> dataList = relatedDataRepository.findByInstIdAndDataType(instId, dataType);
        return WorkflowPOConverter.INSTANCE.toRelatedDataVOListFromDomain(dataList);
    }

    /**
     * Create related data
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(RelatedDataCreateRequest request) {
        log.info("Create related data: instId={}, dataType={}, dataKey={}",
                request.getInstId(), request.getDataType(), request.getDataKey());

        WorkflowRelatedData data = new WorkflowRelatedData();
        data.setInstId(request.getInstId());
        data.setStepId(request.getStepId());
        data.setDataType(request.getDataType());
        data.setDataKey(request.getDataKey());
        data.setDataValue(request.getDataValue());
        data.setCreateUser(request.getCreateUser());
        data.setCreateTime(LocalDateTime.now());

        data = relatedDataRepository.insert(data);
        log.info("Related data created successfully: id={}", data.getId());

        return data.getId();
    }

    /**
     * Update related data
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, key = "'detail_' + #id")
    public void update(Long id, RelatedDataUpdateRequest request) {
        log.info("Update related data: id={}", id);

        WorkflowRelatedData data = relatedDataRepository.findById(id);
        if (data == null) {
            throw new WorkflowBusinessException("Related data not found");
        }

        data.setDataType(request.getDataType());
        data.setDataKey(request.getDataKey());
        data.setDataValue(request.getDataValue());

        relatedDataRepository.update(data);
        log.info("Related data updated successfully: id={}", id);
    }

    /**
     * Delete related data
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, key = "'detail_' + #id")
    public void delete(Long id) {
        log.info("Delete related data: id={}", id);

        WorkflowRelatedData data = relatedDataRepository.findById(id);
        if (data == null) {
            throw new WorkflowBusinessException("Related data not found");
        }

        relatedDataRepository.deleteById(id);
        log.info("Related data deleted successfully: id={}", id);
    }

    /**
     * Batch create related data
     */
    // 批量写：新记录无历史缓存条目，循环内为同类自调用，保留整命名空间失效以防列表类缓存未来接入后失效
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
    // 批量写：影响 N 个详情键，循环内为同类自调用，保留整命名空间失效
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
    public List<WorkflowRelatedData> listByDataType(String instId, String dataType) {
        log.info("Query by data type: instId={}, dataType={}", instId, dataType);
        return relatedDataRepository.findByInstIdAndDataType(instId, dataType);
    }

    /**
     * Check if data key exists
     */
    public boolean checkDataKeyExists(String instId, String stepId, String dataKey) {
        List<WorkflowRelatedData> dataList = relatedDataRepository.findByInstIdAndStepId(instId, stepId);
        return dataList.stream().anyMatch(d -> dataKey.equals(d.getDataKey()));
    }

    /**
     * Delete all related data for process instance
     */
    // 批量写：按 instId 删除，受影响的详情键集合未知，保留整命名空间失效
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void deleteByInstId(String instId) {
        log.info("Delete all related data for process instance: instId={}", instId);

        List<WorkflowRelatedData> dataList = relatedDataRepository.findByInstId(instId);
        for (WorkflowRelatedData data : dataList) {
            relatedDataRepository.deleteById(data.getId());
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
