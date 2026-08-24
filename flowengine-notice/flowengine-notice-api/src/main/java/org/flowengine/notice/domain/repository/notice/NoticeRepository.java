package org.flowengine.notice.domain.repository.notice;

import org.flowengine.notice.domain.model.notice.aggregate.Notice;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 通知公告仓储接口
 * 定义通知公告的持久化操作
 *
 * @author 陈伟华 Team
 */
public interface NoticeRepository {

    /**
     * 根据ID查询公告
     */
    Optional<Notice> findById(String noticeId);

    /**
     * 根据公告标题查询
     */
    Optional<Notice> findByTitle(String noticeTitle);

    /**
     * 根据类型查询公告列表
     */
    List<Notice> findByNoticeType(String noticeType);

    /**
     * 根据分类查询公告列表
     */
    List<Notice> findByCategoryCode(String categoryCode);

    /**
     * 根据作者查询公告列表
     */
    List<Notice> findByAuthorId(Long authorId);

    /**
     * 查询已发布公告列表
     */
    List<Notice> findPublished(LocalDateTime beforeTime, int limit);

    /**
     * 查询即将过期的公告列表
     */
    List<Notice> findExpiring(LocalDateTime now, LocalDateTime expireTime, int limit);

    /**
     * 查询置顶公告列表
     */
    List<Notice> findTopNotices(int limit);

    /**
     * 查询推荐公告列表
     */
    List<Notice> findRecommendNotices(int limit);

    /**
     * 搜索公告
     */
    List<Notice> search(String keyword, String noticeType, int page, int pageSize);

    /**
     * 保存公告
     */
    Notice save(Notice notice);

    /**
     * 更新公告
     */
    Notice update(Notice notice);

    /**
     * 删除公告（软删除）
     */
    void deleteById(String noticeId);

    /**
     * 批量删除
     */
    void deleteByIds(List<String> noticeIds);

    /**
     * 增加浏览次数
     */
    void incrementViewCount(String noticeId);

    /**
     * 统计某类型的公告数量
     */
    long countByNoticeType(String noticeType);

    /**
     * 统计某作者发布的公告数量
     */
    long countByAuthorId(Long authorId);

    /**
     * 检查标题是否存在
     */
    boolean existsByTitle(String noticeTitle);

    /**
     * 分页查询
     */
    List<Notice> findByPage(String noticeType, String status, int pageNum, int pageSize);

    /**
     * 统计总数
     */
    long countByConditions(String noticeType, String status);
}
