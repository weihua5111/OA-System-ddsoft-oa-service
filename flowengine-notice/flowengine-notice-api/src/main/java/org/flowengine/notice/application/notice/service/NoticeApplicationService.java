package org.flowengine.notice.application.notice.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.notice.domain.model.notice.aggregate.Notice;
import org.flowengine.notice.domain.service.notice.NoticeDomainService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 通知公告应用服务
 * <p>
 * 封装通知公告相关的业务用例，负责事务管理和用例编排。
 * Domain Service处理业务逻辑，Application Service处理事务边界。
 * </p>
 *
 * @author 陈伟华 Team
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NoticeApplicationService {

    private final NoticeDomainService domainService;

    // ==================== 写操作（需要事务） ====================

    /**
     * 创建公告
     */
    @Transactional(rollbackFor = Exception.class)
    public Notice createNotice(String noticeTitle, String noticeContent, String noticeType,
                               String categoryCode, Long authorId, String authorName,
                               String targetType, String targetIds, String tenantId) {
        log.info("[NoticeApplicationService] 创建公告, title={}, type={}", noticeTitle, noticeType);
        return domainService.createNotice(noticeTitle, noticeContent, noticeType,
            categoryCode, authorId, authorName, targetType, targetIds, tenantId);
    }

    /**
     * 发布公告
     */
    @Transactional(rollbackFor = Exception.class)
    public Notice publishNotice(String noticeId, Long operatorId) {
        log.info("[NoticeApplicationService] 发布公告, noticeId={}", noticeId);
        return domainService.publishNotice(noticeId, operatorId);
    }

    /**
     * 批量发布公告
     */
    @Transactional(rollbackFor = Exception.class)
    public int batchPublish(List<String> noticeIds, Long operatorId) {
        log.info("[NoticeApplicationService] 批量发布公告, count={}", noticeIds.size());
        return domainService.batchPublish(noticeIds, operatorId);
    }

    /**
     * 撤回公告
     */
    @Transactional(rollbackFor = Exception.class)
    public void withdrawNotice(String noticeId, Long operatorId) {
        log.info("[NoticeApplicationService] 撤回公告, noticeId={}", noticeId);
        domainService.withdrawNotice(noticeId, operatorId);
    }

    /**
     * 下架公告
     */
    @Transactional(rollbackFor = Exception.class)
    public void offlineNotice(String noticeId, Long operatorId) {
        log.info("[NoticeApplicationService] 下架公告, noticeId={}", noticeId);
        domainService.offlineNotice(noticeId, operatorId);
    }

    /**
     * 重新发布公告
     */
    @Transactional(rollbackFor = Exception.class)
    public Notice republishNotice(String noticeId, Long operatorId) {
        log.info("[NoticeApplicationService] 重新发布公告, noticeId={}", noticeId);
        return domainService.republishNotice(noticeId, operatorId);
    }

    /**
     * 更新公告
     */
    @Transactional(rollbackFor = Exception.class)
    public Notice updateNotice(String noticeId, String noticeTitle, String noticeContent,
                                String categoryCode, Integer priority, Long operatorId) {
        log.info("[NoticeApplicationService] 更新公告, noticeId={}", noticeId);
        return domainService.updateNotice(noticeId, noticeTitle, noticeContent,
            categoryCode, priority, operatorId);
    }

    /**
     * 删除公告
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteNotice(String noticeId, Long operatorId) {
        log.info("[NoticeApplicationService] 删除公告, noticeId={}", noticeId);
        domainService.deleteNotice(noticeId, operatorId);
    }

    /**
     * 批量删除公告
     */
    @Transactional(rollbackFor = Exception.class)
    public int batchDelete(List<String> noticeIds, Long operatorId) {
        log.info("[NoticeApplicationService] 批量删除公告, count={}", noticeIds.size());
        return domainService.batchDelete(noticeIds, operatorId);
    }

    /**
     * 置顶/取消置顶公告
     */
    @Transactional(rollbackFor = Exception.class)
    public void setNoticeTop(String noticeId, boolean isTop) {
        log.info("[NoticeApplicationService] 设置公告置顶状态, noticeId={}, isTop={}", noticeId, isTop);
        domainService.setNoticeTop(noticeId, isTop);
    }

    /**
     * 设置公告推荐
     */
    @Transactional(rollbackFor = Exception.class)
    public void setNoticeRecommend(String noticeId, boolean isRecommend) {
        log.info("[NoticeApplicationService] 设置公告推荐状态, noticeId={}, isRecommend={}", noticeId, isRecommend);
        domainService.setNoticeRecommend(noticeId, isRecommend);
    }

    // ==================== 查询方法（无需事务） ====================

    /**
     * 获取公告详情
     */
    public Notice getNoticeDetail(String noticeId) {
        return domainService.getNoticeDetail(noticeId);
    }

    /**
     * 获取公告列表（已发布）
     */
    public List<Notice> getPublishedNotices(int limit) {
        return domainService.getPublishedNotices(limit);
    }

    /**
     * 获取置顶公告
     */
    public List<Notice> getTopNotices(int limit) {
        return domainService.getTopNotices(limit);
    }

    /**
     * 获取推荐公告
     */
    public List<Notice> getRecommendNotices(int limit) {
        return domainService.getRecommendNotices(limit);
    }

    /**
     * 根据类型获取公告
     */
    public List<Notice> getNoticesByType(String noticeType, int page, int pageSize) {
        return domainService.getNoticesByType(noticeType, page, pageSize);
    }

    /**
     * 搜索公告
     */
    public List<Notice> searchNotices(String keyword, String noticeType, int page, int pageSize) {
        return domainService.searchNotices(keyword, noticeType, page, pageSize);
    }

    /**
     * 获取作者发布的公告
     */
    public List<Notice> getNoticesByAuthor(Long authorId) {
        return domainService.getNoticesByAuthor(authorId);
    }

    /**
     * 获取即将过期的公告
     */
    public List<Notice> getExpiringNotices(int hours) {
        return domainService.getExpiringNotices(hours);
    }
}
