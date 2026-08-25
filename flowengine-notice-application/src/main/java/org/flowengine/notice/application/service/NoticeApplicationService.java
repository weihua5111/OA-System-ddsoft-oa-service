package org.flowengine.notice.application.service;

import org.flowengine.common.result.R;

import java.util.List;
import java.util.Map;

/**
 * 通知公告应用服务接口
 * <p>
 * 定义通知公告业务流程的应用服务契约
 *
 * @author 陈伟华
 * @since JDK 25
 * @date 2026-04-13
 */
public interface NoticeApplicationService {

    // ==================== 公告发布管理 ====================

    /**
     * 发布公告
     *
     * @param noticeTitle 公告标题
     * @param noticeContent 公告内容
     * @param noticeType 公告类型
     * @param categoryCode 分类编码
     * @param authorId 作者ID
     * @param authorName 作者姓名
     * @return 公告ID
     */
    R<String> publishNotice(String noticeTitle, String noticeContent, String noticeType,
                            String categoryCode, Long authorId, String authorName);

    /**
     * 批量发布公告
     *
     * @param noticeIds 公告ID列表
     * @param operatorId 操作人ID
     * @return 成功数量
     */
    R<Integer> batchPublish(List<String> noticeIds, Long operatorId);

    /**
     * 撤回公告
     *
     * @param noticeId 公告ID
     * @param operatorId 操作人ID
     * @return 是否成功
     */
    R<Boolean> withdrawNotice(String noticeId, Long operatorId);

    /**
     * 下架公告
     *
     * @param noticeId 公告ID
     * @param operatorId 操作人ID
     * @return 是否成功
     */
    R<Boolean> offlineNotice(String noticeId, Long operatorId);

    /**
     * 重新发布公告
     *
     * @param noticeId 公告ID
     * @param operatorId 操作人ID
     * @return 公告ID
     */
    R<String> republishNotice(String noticeId, Long operatorId);

    // ==================== 公告内容管理 ====================

    /**
     * 更新公告内容
     *
     * @param noticeId 公告ID
     * @param noticeTitle 公告标题
     * @param noticeContent 公告内容
     * @param categoryCode 分类编码
     * @param priority 优先级
     * @param operatorId 操作人ID
     * @return 公告ID
     */
    R<String> updateNotice(String noticeId, String noticeTitle, String noticeContent,
                            String categoryCode, Integer priority, Long operatorId);

    /**
     * 删除公告
     *
     * @param noticeId 公告ID
     * @param operatorId 操作人ID
     * @return 是否成功
     */
    R<Boolean> deleteNotice(String noticeId, Long operatorId);

    /**
     * 批量删除公告
     *
     * @param noticeIds 公告ID列表
     * @param operatorId 操作人ID
     * @return 删除数量
     */
    R<Integer> batchDelete(List<String> noticeIds, Long operatorId);

    // ==================== 公告查询 ====================

    /**
     * 获取公告详情
     *
     * @param noticeId 公告ID
     * @return 公告详情
     */
    R<Map<String, Object>> getNoticeById(String noticeId);

    /**
     * 获取已发布的公告列表
     *
     * @param limit 数量限制
     * @return 公告列表
     */
    R<List<Map<String, Object>>> getPublishedNotices(int limit);

    /**
     * 获取置顶公告列表
     *
     * @param limit 数量限制
     * @return 公告列表
     */
    R<List<Map<String, Object>>> getTopNotices(int limit);

    /**
     * 获取推荐公告列表
     *
     * @param limit 数量限制
     * @return 公告列表
     */
    R<List<Map<String, Object>>> getRecommendNotices(int limit);

    /**
     * 根据类型获取公告列表
     *
     * @param noticeType 公告类型
     * @param page 页码
     * @param pageSize 每页数量
     * @return 公告列表
     */
    R<List<Map<String, Object>>> getNoticesByType(String noticeType, int page, int pageSize);

    /**
     * 搜索公告
     *
     * @param keyword 关键字
     * @param noticeType 公告类型
     * @param page 页码
     * @param pageSize 每页数量
     * @return 公告列表
     */
    R<List<Map<String, Object>>> searchNotices(String keyword, String noticeType, int page, int pageSize);

    /**
     * 获取即将过期的公告
     *
     * @param hours 过期时间范围（小时）
     * @return 公告列表
     */
    R<List<Map<String, Object>>> getExpiringNotices(int hours);

    /**
     * 获取作者发布的公告列表
     *
     * @param authorId 作者ID
     * @return 公告列表
     */
    R<List<Map<String, Object>>> getNoticesByAuthor(Long authorId);

    // ==================== 公告置顶/推荐管理 ====================

    /**
     * 设置公告置顶状态
     *
     * @param noticeId 公告ID
     * @param isTop 是否置顶
     * @return 是否成功
     */
    R<Boolean> setNoticeTop(String noticeId, boolean isTop);

    /**
     * 设置公告推荐状态
     *
     * @param noticeId 公告ID
     * @param isRecommend 是否推荐
     * @return 是否成功
     */
    R<Boolean> setNoticeRecommend(String noticeId, boolean isRecommend);
}