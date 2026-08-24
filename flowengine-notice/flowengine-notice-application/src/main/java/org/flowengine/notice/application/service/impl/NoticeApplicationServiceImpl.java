package org.flowengine.notice.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.notice.application.service.NoticeApplicationService;
import org.flowengine.notice.domain.model.notice.aggregate.Notice;
import org.flowengine.notice.domain.service.notice.NoticeDomainService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 通知公告应用服务实现
 * <p>
 * 协调 Domain 层服务，处理业务流程
 *
 * @author 陈伟华
 * @since JDK 25
 * @date 2026-04-13
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NoticeApplicationServiceImpl implements NoticeApplicationService {

    private final NoticeDomainService noticeDomainService;

    // ==================== 公告发布管理 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<String> publishNotice(String noticeTitle, String noticeContent, String noticeType,
                                    String categoryCode, Long authorId, String authorName) {
        log.info("[Notice] 发布公告: title={}, type={}, authorId={}", noticeTitle, noticeType, authorId);
        try {
            Notice notice = noticeDomainService.createNotice(
                noticeTitle, noticeContent, noticeType, categoryCode, authorId, authorName, null, null, null
            );
            Notice published = noticeDomainService.publishNotice(notice.getNoticeId(), authorId);
            return R.ok("发布成功", published.getNoticeId());
        } catch (Exception e) {
            log.error("[Notice] 发布公告失败: title={}, error={}", noticeTitle, e.getMessage());
            return R.fail("发布公告失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<Integer> batchPublish(List<String> noticeIds, Long operatorId) {
        log.info("[Notice] 批量发布公告: count={}, operatorId={}", noticeIds.size(), operatorId);
        try {
            int count = noticeDomainService.batchPublish(noticeIds, operatorId);
            return R.ok(count);
        } catch (Exception e) {
            log.error("[Notice] 批量发布公告失败: error={}", e.getMessage());
            return R.fail("批量发布公告失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<Boolean> withdrawNotice(String noticeId, Long operatorId) {
        log.info("[Notice] 撤回公告: noticeId={}, operatorId={}", noticeId, operatorId);
        try {
            noticeDomainService.withdrawNotice(noticeId, operatorId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("[Notice] 撤回公告失败: noticeId={}, error={}", noticeId, e.getMessage());
            return R.fail("撤回公告失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<Boolean> offlineNotice(String noticeId, Long operatorId) {
        log.info("[Notice] 下架公告: noticeId={}, operatorId={}", noticeId, operatorId);
        try {
            noticeDomainService.offlineNotice(noticeId, operatorId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("[Notice] 下架公告失败: noticeId={}, error={}", noticeId, e.getMessage());
            return R.fail("下架公告失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<String> republishNotice(String noticeId, Long operatorId) {
        log.info("[Notice] 重新发布公告: noticeId={}, operatorId={}", noticeId, operatorId);
        try {
            Notice republished = noticeDomainService.republishNotice(noticeId, operatorId);
            return R.ok("重新发布成功", republished.getNoticeId());
        } catch (Exception e) {
            log.error("[Notice] 重新发布公告失败: noticeId={}, error={}", noticeId, e.getMessage());
            return R.fail("重新发布公告失败: " + e.getMessage());
        }
    }

    // ==================== 公告内容管理 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<String> updateNotice(String noticeId, String noticeTitle, String noticeContent,
                                    String categoryCode, Integer priority, Long operatorId) {
        log.info("[Notice] 更新公告: noticeId={}, title={}", noticeId, noticeTitle);
        try {
            Notice updated = noticeDomainService.updateNotice(noticeId, noticeTitle, noticeContent,
                categoryCode, priority, operatorId);
            return R.ok("更新成功", updated.getNoticeId());
        } catch (Exception e) {
            log.error("[Notice] 更新公告失败: noticeId={}, error={}", noticeId, e.getMessage());
            return R.fail("更新公告失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<Boolean> deleteNotice(String noticeId, Long operatorId) {
        log.info("[Notice] 删除公告: noticeId={}, operatorId={}", noticeId, operatorId);
        try {
            noticeDomainService.deleteNotice(noticeId, operatorId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("[Notice] 删除公告失败: noticeId={}, error={}", noticeId, e.getMessage());
            return R.fail("删除公告失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<Integer> batchDelete(List<String> noticeIds, Long operatorId) {
        log.info("[Notice] 批量删除公告: count={}, operatorId={}", noticeIds.size(), operatorId);
        try {
            int count = noticeDomainService.batchDelete(noticeIds, operatorId);
            return R.ok(count);
        } catch (Exception e) {
            log.error("[Notice] 批量删除公告失败: error={}", e.getMessage());
            return R.fail("批量删除公告失败: " + e.getMessage());
        }
    }

    // ==================== 公告查询 ====================

    @Override
    public R<Map<String, Object>> getNoticeById(String noticeId) {
        log.info("[Notice] 获取公告详情: noticeId={}", noticeId);
        try {
            Notice notice = noticeDomainService.getNoticeDetail(noticeId);
            return R.ok(noticeToMap(notice));
        } catch (Exception e) {
            log.error("[Notice] 获取公告详情失败: noticeId={}, error={}", noticeId, e.getMessage());
            return R.fail("获取公告详情失败: " + e.getMessage());
        }
    }

    @Override
    public R<List<Map<String, Object>>> getPublishedNotices(int limit) {
        log.info("[Notice] 获取已发布公告列表: limit={}", limit);
        try {
            List<Notice> notices = noticeDomainService.getPublishedNotices(limit);
            return R.ok(notices.stream().map(this::noticeToMap).collect(Collectors.toList()));
        } catch (Exception e) {
            log.error("[Notice] 获取已发布公告列表失败: error={}", e.getMessage());
            return R.fail("获取已发布公告列表失败: " + e.getMessage());
        }
    }

    @Override
    public R<List<Map<String, Object>>> getTopNotices(int limit) {
        log.info("[Notice] 获取置顶公告列表: limit={}", limit);
        try {
            List<Notice> notices = noticeDomainService.getTopNotices(limit);
            return R.ok(notices.stream().map(this::noticeToMap).collect(Collectors.toList()));
        } catch (Exception e) {
            log.error("[Notice] 获取置顶公告列表失败: error={}", e.getMessage());
            return R.fail("获取置顶公告列表失败: " + e.getMessage());
        }
    }

    @Override
    public R<List<Map<String, Object>>> getRecommendNotices(int limit) {
        log.info("[Notice] 获取推荐公告列表: limit={}", limit);
        try {
            List<Notice> notices = noticeDomainService.getRecommendNotices(limit);
            return R.ok(notices.stream().map(this::noticeToMap).collect(Collectors.toList()));
        } catch (Exception e) {
            log.error("[Notice] 获取推荐公告列表失败: error={}", e.getMessage());
            return R.fail("获取推荐公告列表失败: " + e.getMessage());
        }
    }

    @Override
    public R<List<Map<String, Object>>> getNoticesByType(String noticeType, int page, int pageSize) {
        log.info("[Notice] 获取类型公告列表: type={}, page={}, pageSize={}", noticeType, page, pageSize);
        try {
            List<Notice> notices = noticeDomainService.getNoticesByType(noticeType, page, pageSize);
            return R.ok(notices.stream().map(this::noticeToMap).collect(Collectors.toList()));
        } catch (Exception e) {
            log.error("[Notice] 获取类型公告列表失败: error={}", e.getMessage());
            return R.fail("获取类型公告列表失败: " + e.getMessage());
        }
    }

    @Override
    public R<List<Map<String, Object>>> searchNotices(String keyword, String noticeType, int page, int pageSize) {
        log.info("[Notice] 搜索公告: keyword={}, type={}", keyword, noticeType);
        try {
            List<Notice> notices = noticeDomainService.searchNotices(keyword, noticeType, page, pageSize);
            return R.ok(notices.stream().map(this::noticeToMap).collect(Collectors.toList()));
        } catch (Exception e) {
            log.error("[Notice] 搜索公告失败: error={}", e.getMessage());
            return R.fail("搜索公告失败: " + e.getMessage());
        }
    }

    @Override
    public R<List<Map<String, Object>>> getExpiringNotices(int hours) {
        log.info("[Notice] 获取即将过期公告: hours={}", hours);
        try {
            List<Notice> notices = noticeDomainService.getExpiringNotices(hours);
            return R.ok(notices.stream().map(this::noticeToMap).collect(Collectors.toList()));
        } catch (Exception e) {
            log.error("[Notice] 获取即将过期公告失败: error={}", e.getMessage());
            return R.fail("获取即将过期公告失败: " + e.getMessage());
        }
    }

    @Override
    public R<List<Map<String, Object>>> getNoticesByAuthor(Long authorId) {
        log.info("[Notice] 获取作者公告列表: authorId={}", authorId);
        try {
            List<Notice> notices = noticeDomainService.getNoticesByAuthor(authorId);
            return R.ok(notices.stream().map(this::noticeToMap).collect(Collectors.toList()));
        } catch (Exception e) {
            log.error("[Notice] 获取作者公告列表失败: error={}", e.getMessage());
            return R.fail("获取作者公告列表失败: " + e.getMessage());
        }
    }

    // ==================== 公告置顶/推荐管理 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<Boolean> setNoticeTop(String noticeId, boolean isTop) {
        log.info("[Notice] 设置公告置顶: noticeId={}, isTop={}", noticeId, isTop);
        try {
            noticeDomainService.setNoticeTop(noticeId, isTop);
            return R.ok(true);
        } catch (Exception e) {
            log.error("[Notice] 设置公告置顶失败: noticeId={}, error={}", noticeId, e.getMessage());
            return R.fail("设置公告置顶失败: " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<Boolean> setNoticeRecommend(String noticeId, boolean isRecommend) {
        log.info("[Notice] 设置公告推荐: noticeId={}, isRecommend={}", noticeId, isRecommend);
        try {
            noticeDomainService.setNoticeRecommend(noticeId, isRecommend);
            return R.ok(true);
        } catch (Exception e) {
            log.error("[Notice] 设置公告推荐失败: noticeId={}, error={}", noticeId, e.getMessage());
            return R.fail("设置公告推荐失败: " + e.getMessage());
        }
    }

    // ==================== 工具方法 ====================

    /**
     * 将 Notice 转换为 Map
     */
    private Map<String, Object> noticeToMap(Notice notice) {
        if (notice == null) {
            return new HashMap<>();
        }
        Map<String, Object> map = new HashMap<>();
        map.put("noticeId", notice.getNoticeId());
        map.put("noticeTitle", notice.getNoticeTitle());
        map.put("noticeContent", notice.getNoticeContent());
        map.put("noticeType", notice.getNoticeType());
        map.put("categoryCode", notice.getCategoryCode());
        map.put("priority", notice.getPriority());
        map.put("authorId", notice.getAuthorId());
        map.put("authorName", notice.getAuthorName());
        map.put("status", notice.getStatus());
        map.put("publishTime", notice.getPublishTime());
        map.put("invalidTime", notice.getInvalidTime());
        map.put("viewCount", notice.getViewCount());
        map.put("isTop", notice.getIsTop());
        map.put("isRecommend", notice.getIsRecommend());
        map.put("createTime", notice.getCreateTime());
        return map;
    }
}