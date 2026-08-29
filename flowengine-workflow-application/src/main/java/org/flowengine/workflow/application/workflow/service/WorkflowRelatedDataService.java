package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowBookmarkMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowRelatedDataMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowBookmarkPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowRelatedDataPO;
import org.flowengine.workflow.application.workflow.dto.BookmarkDTO;
import org.flowengine.workflow.application.workflow.dto.RelatedDataDTO;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Related data service
 */
@Service
@RequiredArgsConstructor
public class WorkflowRelatedDataService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(WorkflowRelatedDataService.class);

    private final WorkflowRelatedDataMapper relatedDataMapper;
    private final WorkflowBookmarkMapper bookmarkMapper;

    private static final String CACHE_NAME = "workflow:relateddata";

    /**
     * Get related data list
     */
    public List<RelatedDataDTO> list(String instId, String stepId) {
        List<WorkflowRelatedDataPO> dataList;
        if (stepId != null && !stepId.isEmpty()) {
            dataList = relatedDataMapper.selectByInstIdAndStepId(instId, stepId);
        } else {
            dataList = relatedDataMapper.selectByInstId(instId);
        }
        return dataList.stream().map(this::convertToDTO).collect(Collectors.toList());
    }

    /**
     * Add related data
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public Long add(RelatedDataDTO dto) {
        log.info("Add related data: instId={}, dataType={}, dataKey={}", dto.getInstId(), dto.getDataType(), dto.getDataKey());

        WorkflowRelatedDataPO data = new WorkflowRelatedDataPO();
        data.setInstId(dto.getInstId());
        data.setStepId(dto.getStepId());
        data.setDataType(dto.getDataType());
        data.setDataKey(dto.getDataKey());
        data.setDataValue(dto.getDataValue());
        data.setCreateUser(dto.getCreateUser());
        data.setCreateTime(LocalDateTime.now());

        relatedDataMapper.insert(data);
        return data.getId();
    }

    /**
     * Update related data
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void update(Long id, RelatedDataDTO dto) {
        log.info("Update related data: id={}", id);
        WorkflowRelatedDataPO data = relatedDataMapper.selectById(id);
        if (data == null) {
            throw new WorkflowBusinessException("Related data not found");
        }

        data.setDataType(dto.getDataType());
        data.setDataKey(dto.getDataKey());
        data.setDataValue(dto.getDataValue());

        relatedDataMapper.updateById(data);
    }

    /**
     * Delete related data
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void delete(Long id) {
        log.info("Delete related data: id={}", id);
        relatedDataMapper.deleteById(id);
    }

    /**
     * Get bookmark list
     */
    public List<BookmarkDTO> getBookmarks(String instId, Long userId) {
        List<WorkflowBookmarkPO> bookmarks = bookmarkMapper.selectByInstIdAndUserId(instId, userId);
        return bookmarks.stream().map(this::convertBookmarkToDTO).collect(Collectors.toList());
    }

    /**
     * Add bookmark
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public Long addBookmark(BookmarkDTO dto) {
        log.info("Add bookmark: instId={}, bookmarkName={}, userId={}", dto.getInstId(), dto.getBookmarkName(), dto.getUserId());

        WorkflowBookmarkPO bookmark = new WorkflowBookmarkPO();
        bookmark.setInstId(dto.getInstId());
        bookmark.setUserId(dto.getUserId());
        bookmark.setBookmarkName(dto.getBookmarkName());
        bookmark.setBookmarkUrl(dto.getBookmarkUrl());
        bookmark.setCreateTime(LocalDateTime.now());

        bookmarkMapper.insert(bookmark);
        return bookmark.getId();
    }

    /**
     * Delete bookmark
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void deleteBookmark(Long id) {
        log.info("Delete bookmark: id={}", id);
        bookmarkMapper.deleteById(id);
    }

    private RelatedDataDTO convertToDTO(WorkflowRelatedDataPO po) {
        if (po == null) {
            return null;
        }
        RelatedDataDTO dto = new RelatedDataDTO();
        dto.setId(po.getId());
        dto.setInstId(po.getInstId());
        dto.setStepId(po.getStepId());
        dto.setDataType(po.getDataType());
        dto.setDataKey(po.getDataKey());
        dto.setDataValue(po.getDataValue());
        dto.setCreateUser(po.getCreateUser());
        return dto;
    }

    private BookmarkDTO convertBookmarkToDTO(WorkflowBookmarkPO po) {
        if (po == null) {
            return null;
        }
        BookmarkDTO dto = new BookmarkDTO();
        dto.setId(po.getId());
        dto.setInstId(po.getInstId());
        dto.setUserId(po.getUserId());
        dto.setBookmarkName(po.getBookmarkName());
        dto.setBookmarkUrl(po.getBookmarkUrl());
        return dto;
    }
}
