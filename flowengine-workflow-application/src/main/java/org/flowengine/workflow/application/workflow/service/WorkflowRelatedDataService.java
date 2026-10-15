package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.WorkflowRelatedData;
import org.flowengine.workflow.domain.model.workflow.WorkflowBookmark;
import org.flowengine.workflow.domain.repository.WorkflowBookmarkRepository;
import org.flowengine.workflow.domain.repository.WorkflowRelatedDataRepository;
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

    private final WorkflowRelatedDataRepository relatedDataRepository;
    private final WorkflowBookmarkRepository bookmarkRepository;

    /**
     * 失效策略（P2-1 整改）：与 RelatedDataApplicationService 共用同一命名空间，
     * 缓存键为 `'detail_' + id`。改删按主键精确失效，新增不产生失效。
     */
    private static final String CACHE_NAME = "workflow:relateddata";

    /**
     * 书签详情缓存命名空间：本类操作的是书签实体，原先误用了 relateddata 命名空间
     * （清了 unrelated 的键、真正需要失效的书签缓存反而没清），此处一并纠正。
     */
    private static final String BOOKMARK_CACHE_NAME = "workflow:bookmark";

    /**
     * Get related data list
     */
    public List<RelatedDataDTO> list(String instId, String stepId) {
        List<WorkflowRelatedData> dataList;
        if (stepId != null && !stepId.isEmpty()) {
            dataList = relatedDataRepository.findByInstIdAndStepId(instId, stepId);
        } else {
            dataList = relatedDataRepository.findByInstId(instId);
        }
        return dataList.stream().map(this::convertToDTO).collect(Collectors.toList());
    }

    /**
     * Add related data
     */
    @Transactional(rollbackFor = Exception.class)
    public Long add(RelatedDataDTO dto) {
        log.info("Add related data: instId={}, dataType={}, dataKey={}", dto.getInstId(), dto.getDataType(), dto.getDataKey());

        WorkflowRelatedData data = new WorkflowRelatedData();
        data.setInstId(dto.getInstId());
        data.setStepId(dto.getStepId());
        data.setDataType(dto.getDataType());
        data.setDataKey(dto.getDataKey());
        data.setDataValue(dto.getDataValue());
        data.setCreateUser(dto.getCreateUser());
        data.setCreateTime(LocalDateTime.now());

        return relatedDataRepository.insert(data).getId();
    }

    /**
     * Update related data
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, key = "'detail_' + #id")
    public void update(Long id, RelatedDataDTO dto) {
        log.info("Update related data: id={}", id);
        WorkflowRelatedData data = relatedDataRepository.findById(id);
        if (data == null) {
            throw new WorkflowBusinessException("Related data not found");
        }

        data.setDataType(dto.getDataType());
        data.setDataKey(dto.getDataKey());
        data.setDataValue(dto.getDataValue());

        relatedDataRepository.update(data);
    }

    /**
     * Delete related data
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, key = "'detail_' + #id")
    public void delete(Long id) {
        log.info("Delete related data: id={}", id);
        relatedDataRepository.deleteById(id);
    }

    /**
     * Get bookmark list
     */
    public List<BookmarkDTO> getBookmarks(String instId, Long userId) {
        List<WorkflowBookmark> bookmarks = bookmarkRepository.selectByInstIdAndUserId(instId, userId);
        return bookmarks.stream().map(this::convertBookmarkToDTO).collect(Collectors.toList());
    }

    /**
     * Add bookmark
     */
    @Transactional(rollbackFor = Exception.class)
    public Long addBookmark(BookmarkDTO dto) {
        log.info("Add bookmark: instId={}, bookmarkName={}, userId={}", dto.getInstId(), dto.getBookmarkName(), dto.getUserId());

        WorkflowBookmark bookmark = new WorkflowBookmark();
        bookmark.setInstId(dto.getInstId());
        bookmark.setUserId(dto.getUserId());
        bookmark.setBookmarkName(dto.getBookmarkName());
        bookmark.setBookmarkUrl(dto.getBookmarkUrl());
        bookmark.setCreateTime(LocalDateTime.now());

        return bookmarkRepository.insertAndReturn(bookmark).getId();
    }

    /**
     * Delete bookmark
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = BOOKMARK_CACHE_NAME, key = "'detail_' + #id")
    public void deleteBookmark(Long id) {
        log.info("Delete bookmark: id={}", id);
        bookmarkRepository.deleteById(id);
    }

    private RelatedDataDTO convertToDTO(WorkflowRelatedData po) {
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

    private BookmarkDTO convertBookmarkToDTO(WorkflowBookmark po) {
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
