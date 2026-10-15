package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.vo.BookmarkVO;
import org.flowengine.workflow.domain.model.workflow.WorkflowBookmark;
import org.flowengine.workflow.domain.repository.WorkflowBookmarkRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Bookmark application service
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class BookmarkApplicationService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(BookmarkApplicationService.class);

    private final WorkflowBookmarkRepository bookmarkRepository;

    /**
     * 失效策略（P2-1 整改）：新增不产生失效（新主键无历史缓存条目），改删按主键精确失效；
     * batchDelete 为同类自调用 deleteBookmark（注解不生效）且影响 N 个键，保留整命名空间失效。
     */
    private static final String CACHE_NAME = "workflow:bookmark";

    /**
     * Get user bookmark list
     */
    public List<BookmarkVO> getUserBookmarks(Long userId, String bookmarkType) {
        log.info("Get user bookmarks: userId={}, bookmarkType={}", userId, bookmarkType);
        List<WorkflowBookmark> bookmarkList = bookmarkRepository.selectByUserId(userId);
        return WorkflowPOConverter.INSTANCE.toBookmarkVOListFromDomain(bookmarkList);
    }

    /**
     * Add bookmark
     */
    @Transactional(rollbackFor = Exception.class)
    public Long addBookmark(BookmarkAddRequest request) {
        log.info("Add bookmark: userId={}, name={}", request.getUserId(), request.getBookmarkName());

        WorkflowBookmark bookmark = new WorkflowBookmark();
        bookmark.setInstId(request.getInstId());
        bookmark.setProcId(request.getProcId());
        bookmark.setUserId(request.getUserId());
        bookmark.setBookmarkName(request.getBookmarkName());
        bookmark.setBookmarkUrl(request.getBookmarkUrl());
        bookmark.setBookmarkType(request.getBookmarkType());
        bookmark.setDescription(request.getDescription());
        bookmark.setCreateTime(LocalDateTime.now());
        bookmark.setDelFlag(0);

        bookmarkRepository.insert(bookmark);
        log.info("Bookmark added successfully: id={}", bookmark.getId());

        return bookmark.getId();
    }

    /**
     * Update bookmark
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, key = "'detail_' + #request.id")
    public void updateBookmark(BookmarkUpdateRequest request) {
        log.info("Update bookmark: id={}", request.getId());

        WorkflowBookmark bookmark = bookmarkRepository.selectById(request.getId());
        if (bookmark == null) {
            throw new WorkflowBusinessException("Bookmark not found");
        }

        bookmark.setBookmarkName(request.getBookmarkName());
        bookmark.setBookmarkUrl(request.getBookmarkUrl());
        bookmark.setBookmarkType(request.getBookmarkType());
        bookmark.setDescription(request.getDescription());
        bookmark.setUpdateTime(LocalDateTime.now());

        bookmarkRepository.updateById(bookmark);
        log.info("Bookmark updated successfully: id={}", request.getId());
    }

    /**
     * Delete bookmark
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, key = "'detail_' + #id")
    public void deleteBookmark(Long id, Long userId) {
        log.info("Delete bookmark: id={}, userId={}", id, userId);

        WorkflowBookmark bookmark = bookmarkRepository.selectById(id);
        if (bookmark == null) {
            throw new WorkflowBusinessException("Bookmark not found");
        }

        if (!bookmark.getUserId().equals(userId)) {
            throw new WorkflowBusinessException("No permission to delete this bookmark");
        }

        bookmark.setDelFlag(1);
        bookmark.setUpdateTime(LocalDateTime.now());
        bookmarkRepository.updateById(bookmark);

        log.info("Bookmark deleted successfully: id={}", id);
    }

    /**
     * Get bookmark detail
     */
    @Cacheable(value = CACHE_NAME, key = "'detail_' + #id")
    public BookmarkVO getBookmarkById(Long id) {
        log.info("Get bookmark detail: id={}", id);
        WorkflowBookmark bookmark = bookmarkRepository.selectById(id);
        return WorkflowPOConverter.INSTANCE.toBookmarkVOFromDomain(bookmark);
    }

    /**
     * Check if bookmark exists
     */
    public boolean checkBookmarkExists(Long userId, String instId, String procId) {
        log.info("Check bookmark exists: userId={}, instId={}, procId={}", userId, instId, procId);
        return bookmarkRepository.countByUserAndTarget(userId, instId, procId) > 0;
    }

    /**
     * Batch delete bookmarks
     */
    // 批量写：循环内为同类自调用，逐键失效不生效，保留整命名空间失效
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public int batchDelete(List<Long> ids, Long userId) {
        log.info("Batch delete bookmarks: ids={}, userId={}", ids, userId);
        int count = 0;
        for (Long id : ids) {
            try {
                deleteBookmark(id, userId);
                count++;
            } catch (Exception e) {
                log.warn("Delete bookmark failed: id={}, error={}", id, e.getMessage());
            }
        }
        return count;
    }

    // ==================== Request DTOs ====================

    @lombok.Data
    public static class BookmarkAddRequest {
        private Long userId;
        private String instId;
        private String procId;
        private String bookmarkName;
        private String bookmarkUrl;
        private String bookmarkType;
        private String description;
    }

    @lombok.Data
    public static class BookmarkUpdateRequest {
        private Long id;
        private Long userId;
        private String bookmarkName;
        private String bookmarkUrl;
        private String bookmarkType;
        private String description;
    }
}
