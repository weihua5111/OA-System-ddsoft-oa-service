package org.flowengine.notice.domain.service.notice;

import org.flowengine.notice.domain.model.notice.aggregate.Notice;
import org.flowengine.notice.domain.model.notice.value.NoticeType;
import org.flowengine.notice.domain.repository.notice.NoticeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 通知公告领域服务
 * 负责通知公告的业务逻辑处理
 *
 * @author 陈伟华 Team
 */
@Service
public class NoticeDomainService {

    private static final Logger log = LoggerFactory.getLogger(NoticeDomainService.class);

    private final NoticeRepository noticeRepository;

    public NoticeDomainService(NoticeRepository noticeRepository) {
        this.noticeRepository = noticeRepository;
    }

    /**
     * 创建公告
     */
    public Notice createNotice(String noticeTitle, String noticeContent, String noticeType,
                               String categoryCode, Long authorId, String authorName,
                               String targetType, String targetIds, String tenantId) {
        // 校验类型
        NoticeType type = NoticeType.fromCode(noticeType);

        Notice notice = Notice.create(noticeTitle, noticeContent, noticeType,
            categoryCode, authorId, authorName, tenantId);

        if (targetType != null && targetIds != null) {
            notice.setTarget(targetType, targetIds);
        }

        Notice saved = noticeRepository.save(notice);
        log.info("公告创建成功: noticeId={}, title={}, type={}", saved.getNoticeId(), noticeTitle, noticeType);

        return saved;
    }

    /**
     * 发布公告
     */
    public Notice publishNotice(String noticeId, Long operatorId) {
        Optional<Notice> noticeOpt = noticeRepository.findById(noticeId);
        if (noticeOpt.isEmpty()) {
            throw new IllegalArgumentException("公告不存在: " + noticeId);
        }

        Notice notice = noticeOpt.get();
        notice.publish();

        Notice published = noticeRepository.update(notice);
        log.info("公告发布成功: noticeId={}, publishTime={}", noticeId, published.getPublishTime());

        return published;
    }

    /**
     * 批量发布公告
     */
    public int batchPublish(List<String> noticeIds, Long operatorId) {
        int count = 0;
        for (String noticeId : noticeIds) {
            try {
                publishNotice(noticeId, operatorId);
                count++;
            } catch (Exception e) {
                log.warn("批量发布公告失败: noticeId={}, error={}", noticeId, e.getMessage());
            }
        }
        log.info("批量发布公告完成: total={}, success={}", noticeIds.size(), count);
        return count;
    }

    /**
     * 撤回公告
     */
    public void withdrawNotice(String noticeId, Long operatorId) {
        Optional<Notice> noticeOpt = noticeRepository.findById(noticeId);
        if (noticeOpt.isEmpty()) {
            throw new IllegalArgumentException("公告不存在: " + noticeId);
        }

        Notice notice = noticeOpt.get();
        notice.withdraw();
        notice.setUpdateBy(operatorId);

        noticeRepository.update(notice);
        log.info("公告撤回成功: noticeId={}", noticeId);
    }

    /**
     * 下架公告
     */
    public void offlineNotice(String noticeId, Long operatorId) {
        Optional<Notice> noticeOpt = noticeRepository.findById(noticeId);
        if (noticeOpt.isEmpty()) {
            throw new IllegalArgumentException("公告不存在: " + noticeId);
        }

        Notice notice = noticeOpt.get();
        notice.offline();
        notice.setUpdateBy(operatorId);

        noticeRepository.update(notice);
        log.info("公告下架成功: noticeId={}", noticeId);
    }

    /**
     * 重新发布公告
     */
    public Notice republishNotice(String noticeId, Long operatorId) {
        Optional<Notice> noticeOpt = noticeRepository.findById(noticeId);
        if (noticeOpt.isEmpty()) {
            throw new IllegalArgumentException("公告不存在: " + noticeId);
        }

        Notice notice = noticeOpt.get();
        notice.republish();
        notice.setUpdateBy(operatorId);

        Notice republished = noticeRepository.update(notice);
        log.info("公告重新发布成功: noticeId={}", noticeId);

        return republished;
    }

    /**
     * 更新公告
     */
    public Notice updateNotice(String noticeId, String noticeTitle, String noticeContent,
                                String categoryCode, Integer priority, Long operatorId) {
        Optional<Notice> noticeOpt = noticeRepository.findById(noticeId);
        if (noticeOpt.isEmpty()) {
            throw new IllegalArgumentException("公告不存在: " + noticeId);
        }

        Notice notice = noticeOpt.get();
        notice.updateContent(noticeTitle, noticeContent);

        if (categoryCode != null) {
            notice.setCategoryCode(categoryCode);
        }
        if (priority != null) {
            notice.setPriority(priority);
        }
        notice.setUpdateBy(operatorId);

        Notice updated = noticeRepository.update(notice);
        log.info("公告更新成功: noticeId={}", noticeId);

        return updated;
    }

    /**
     * 删除公告
     */
    public void deleteNotice(String noticeId, Long operatorId) {
        Optional<Notice> noticeOpt = noticeRepository.findById(noticeId);
        if (noticeOpt.isEmpty()) {
            throw new IllegalArgumentException("公告不存在: " + noticeId);
        }

        Notice notice = noticeOpt.get();
        notice.markDeleted();

        noticeRepository.deleteById(noticeId);
        log.info("公告删除成功: noticeId={}", noticeId);
    }

    /**
     * 批量删除公告
     */
    public int batchDelete(List<String> noticeIds, Long operatorId) {
        // 批量操作保护（避免一次性操作过大）
        validateBatchSize(noticeIds.size(), "批量删除公告");
        for (String noticeId : noticeIds) {
            try {
                deleteNotice(noticeId, operatorId);
            } catch (Exception e) {
                log.warn("批量删除公告失败: noticeId={}, error={}", noticeId, e.getMessage());
            }
        }
        log.info("批量删除公告完成: count={}", noticeIds.size());
        return noticeIds.size();
    }

    /**
     * 获取公告详情
     */
    public Notice getNoticeDetail(String noticeId) {
        Optional<Notice> noticeOpt = noticeRepository.findById(noticeId);
        if (noticeOpt.isEmpty()) {
            throw new IllegalArgumentException("公告不存在: " + noticeId);
        }

        Notice notice = noticeOpt.get();
        // 增加浏览次数
        notice.incrementViewCount();
        noticeRepository.incrementViewCount(noticeId);

        return notice;
    }

    /**
     * 获取公告列表（已发布）
     */
    public List<Notice> getPublishedNotices(int limit) {
        return noticeRepository.findPublished(LocalDateTime.now(), limit);
    }

    /**
     * 获取置顶公告
     */
    public List<Notice> getTopNotices(int limit) {
        return noticeRepository.findTopNotices(limit);
    }

    /**
     * 获取推荐公告
     */
    public List<Notice> getRecommendNotices(int limit) {
        return noticeRepository.findRecommendNotices(limit);
    }

    /**
     * 根据类型获取公告
     */
    public List<Notice> getNoticesByType(String noticeType, int page, int pageSize) {
        return noticeRepository.search(null, noticeType, page, pageSize);
    }

    /**
     * 搜索公告
     */
    public List<Notice> searchNotices(String keyword, String noticeType, int page, int pageSize) {
        return noticeRepository.search(keyword, noticeType, page, pageSize);
    }

    /**
     * 置顶/取消置顶公告
     */
    public void setNoticeTop(String noticeId, boolean isTop) {
        Optional<Notice> noticeOpt = noticeRepository.findById(noticeId);
        if (noticeOpt.isEmpty()) {
            throw new IllegalArgumentException("公告不存在: " + noticeId);
        }

        Notice notice = noticeOpt.get();
        notice.setTop(isTop);

        noticeRepository.update(notice);
        log.info("公告置顶状态更新: noticeId={}, isTop={}", noticeId, isTop);
    }

    /**
     * 设置公告推荐
     */
    public void setNoticeRecommend(String noticeId, boolean isRecommend) {
        Optional<Notice> noticeOpt = noticeRepository.findById(noticeId);
        if (noticeOpt.isEmpty()) {
            throw new IllegalArgumentException("公告不存在: " + noticeId);
        }

        Notice notice = noticeOpt.get();
        notice.setRecommend(isRecommend);

        noticeRepository.update(notice);
        log.info("公告推荐状态更新: noticeId={}, isRecommend={}", noticeId, isRecommend);
    }

    /**
     * 获取作者发布的公告
     */
    public List<Notice> getNoticesByAuthor(Long authorId) {
        return noticeRepository.findByAuthorId(authorId);
    }

    /**
     * 获取即将过期的公告
     */
    public List<Notice> getExpiringNotices(int hours) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expireTime = now.plusHours(hours);
        return noticeRepository.findExpiring(now, expireTime, 100);
    }

    private static void validateBatchSize(int size, String operation) {
        if (size <= 0) {
            throw new IllegalArgumentException(operation + "：列表不能为空");
        }
        if (size > 1000) {
            throw new IllegalArgumentException(operation + "：单次最多处理1000条，当前=" + size);
        }
    }
}
