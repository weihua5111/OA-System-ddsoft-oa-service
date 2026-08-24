package org.flowengine.ebook.application.service;

import org.flowengine.common.core.domain.R;
import org.flowengine.ebook.application.dto.*;

import java.util.List;

/**
 * 电子书应用服务接口
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
public interface EBookApplicationService {

    /**
     * 创建电子书
     */
    R<EBookDetailVO> create(EBookRequestDTO request);

    /**
     * 更新电子书
     */
    R<EBookDetailVO> update(EBookRequestDTO request);

    /**
     * 删除电子书
     */
    R<Void> delete(String id);

    /**
     * 获取电子书详情
     */
    R<EBookDetailVO> getDetail(String id);

    /**
     * 分页查询电子书
     */
    R<List<EBookDetailVO>> queryPage(EBookQueryDTO query);

    /**
     * 上架电子书
     */
    R<Void> publish(String id);

    /**
     * 下架电子书
     */
    R<Void> unpublish(String id);

    /**
     * 搜索电子书
     */
    R<List<EBookDetailVO>> search(String keyword);

    /**
     * 记录阅读
     */
    R<Void> recordRead(String bookId);

    /**
     * 获取阅读历史
     */
    R<List<EBookDetailVO>> getReadHistory(String userId);

    /**
     * 提交书评
     */
    R<ReviewVO> submitReview(ReviewRequestDTO request);

    /**
     * 获取书评列表
     */
    R<List<ReviewVO>> getReviews(String bookId);

    /**
     * 点赞书评
     */
    R<Void> likeReview(String reviewId);

    /**
     * 取消点赞书评
     */
    R<Void> unlikeReview(String reviewId);
}