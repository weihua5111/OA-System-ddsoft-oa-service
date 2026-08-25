package org.flowengine.notice.domain.repository.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.notice.domain.model.notice.aggregate.Notice;
import org.flowengine.notice.domain.repository.notice.NoticeRepository;
import org.flowengine.notice.infrastructure.notice.mapper.NoticeMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 通知公告仓储实现（DDD Infrastructure 层）
 * <p>
 * 实现 NoticeRepository 接口，委托 NoticeMapper 操作 notice_announcement 表。
 * NoticeMapper 的 XML resultMap / @Select 直接映射到 Notice 聚合根（无 PO 包装层）。
 *
 * @author 陈伟华
 * @date 2026-04-13
 */
@Repository("flowengineNoticeRepositoryImpl")
@RequiredArgsConstructor
public class NoticeRepositoryImpl implements NoticeRepository {

    private static final Logger log = LoggerFactory.getLogger(NoticeRepositoryImpl.class);

    private final NoticeMapper noticeMapper;

    @Override
    public Optional<Notice> findById(String noticeId) {
        Notice record = noticeMapper.selectById(noticeId);
        return Optional.ofNullable(record);
    }

    @Override
    public Optional<Notice> findByTitle(String noticeTitle) {
        Notice record = noticeMapper.selectByTitle(noticeTitle);
        return Optional.ofNullable(record);
    }

    @Override
    public List<Notice> findByNoticeType(String noticeType) {
        return noticeMapper.selectByNoticeType(noticeType);
    }

    @Override
    public List<Notice> findByCategoryCode(String categoryCode) {
        return noticeMapper.selectByCategoryCode(categoryCode);
    }

    @Override
    public List<Notice> findByAuthorId(Long authorId) {
        return noticeMapper.selectByAuthorId(authorId);
    }

    @Override
    public List<Notice> findPublished(java.time.LocalDateTime beforeTime, int limit) {
        return noticeMapper.selectPublished(beforeTime, limit);
    }

    @Override
    public List<Notice> findExpiring(java.time.LocalDateTime now, java.time.LocalDateTime expireTime, int limit) {
        return noticeMapper.selectExpiring(now, expireTime, limit);
    }

    @Override
    public List<Notice> findTopNotices(int limit) {
        return noticeMapper.selectTopNotices(limit);
    }

    @Override
    public List<Notice> findRecommendNotices(int limit) {
        return noticeMapper.selectRecommendNotices(limit);
    }

    @Override
    public List<Notice> search(String keyword, String noticeType, int page, int pageSize) {
        int offset = (page - 1) * pageSize;
        return noticeMapper.search(keyword, noticeType, offset, pageSize);
    }

    @Override
    public Notice save(Notice notice) {
        noticeMapper.insert(notice);
        log.debug("公告已保存: noticeId={}", notice.getNoticeId());
        return notice;
    }

    @Override
    public Notice update(Notice notice) {
        noticeMapper.updateById(notice);
        log.debug("公告已更新: noticeId={}", notice.getNoticeId());
        return notice;
    }

    @Override
    public void deleteById(String noticeId) {
        noticeMapper.deleteById(noticeId);
        log.debug("公告已删除: noticeId={}", noticeId);
    }

    @Override
    public void deleteByIds(List<String> noticeIds) {
        for (String id : noticeIds) {
            noticeMapper.deleteById(id);
        }
        log.debug("公告批量删除: count={}", noticeIds.size());
    }

    @Override
    public void incrementViewCount(String noticeId) {
        noticeMapper.incrementViewCount(noticeId);
        log.debug("公告浏览量已递增: noticeId={}", noticeId);
    }

    @Override
    public long countByNoticeType(String noticeType) {
        return noticeMapper.countByNoticeType(noticeType);
    }

    @Override
    public long countByAuthorId(Long authorId) {
        return noticeMapper.countByAuthorId(authorId);
    }

    @Override
    public boolean existsByTitle(String noticeTitle) {
        return noticeMapper.existsByTitle(noticeTitle);
    }

    @Override
    public List<Notice> findByPage(String noticeType, String status, int pageNum, int pageSize) {
        int offset = Math.max(pageNum - 1, 0) * pageSize;
        return noticeMapper.selectByPage(noticeType, status, offset, pageSize);
    }

    @Override
    public long countByConditions(String noticeType, String status) {
        return noticeMapper.countByConditions(noticeType, status);
    }
}
