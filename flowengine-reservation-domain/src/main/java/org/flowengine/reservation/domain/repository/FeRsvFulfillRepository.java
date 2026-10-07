package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.entity.FeRsvOrderReview;
import org.flowengine.reservation.domain.entity.FeRsvServiceAttachment;
import org.flowengine.reservation.domain.entity.FeRsvServiceRecord;
import org.flowengine.reservation.domain.entity.FeRsvServiceResult;

import java.util.List;

/**
 * 履约留痕仓储（服务记录 / 服务结果 / 服务附件 / 评价）。
 * 20261007-chenweihua：这四张表是用户点名要的「服务到底做成什么样」的证据链，
 * 必须由同一个仓储在「提交履约」这一个事务里写完——
 * 分成四个仓储后任一次遗漏都会造成「单子已完成但没有任何服务痕迹」，
 * 而这种缺失在页面上完全看不出来，只在事后审计时暴露。
 */
public interface FeRsvFulfillRepository {

    // ===== 服务记录 =====

    /**
     * 取订单的服务记录（一单一条）。
     *
     * @param orderId 订单主键
     * @return 服务记录，无则返回 null
     */
    FeRsvServiceRecord selectRecord(Long orderId);

    /**
     * 写入服务记录。
     *
     * @param record 服务记录
     * @return 影响行数
     */
    int insertRecord(FeRsvServiceRecord record);

    /**
     * 更新服务记录。
     *
     * @param record 服务记录，必须带 id
     * @return 影响行数
     */
    int updateRecord(FeRsvServiceRecord record);

    // ===== 服务结果 =====

    /**
     * 取订单的服务结果。
     *
     * @param orderId 订单主键
     * @return 服务结果，无则返回 null
     */
    FeRsvServiceResult selectResult(Long orderId);

    /**
     * 写入服务结果。
     *
     * @param result 服务结果
     * @return 影响行数
     */
    int insertResult(FeRsvServiceResult result);

    /**
     * 更新服务结果。
     *
     * @param result 服务结果，必须带 id
     * @return 影响行数
     */
    int updateResult(FeRsvServiceResult result);

    // ===== 附件 =====

    /**
     * 批量写入附件。
     *
     * @param attachments 附件列表
     * @return 影响行数
     */
    int insertAttachments(List<FeRsvServiceAttachment> attachments);

    /**
     * 列出订单某类业务的附件。
     *
     * @param orderId 订单主键
     * @param bizType 业务类型，为空则不限
     * @return 附件列表
     */
    List<FeRsvServiceAttachment> listAttachments(Long orderId, String bizType);

    // ===== 评价 =====

    /**
     * 写入评价。
     *
     * @param review 评价
     * @return 影响行数
     */
    int insertReview(FeRsvOrderReview review);

    /**
     * 更新评价（回复 / 隐藏）。
     *
     * @param review 评价，必须带 id
     * @return 影响行数
     */
    int updateReview(FeRsvOrderReview review);

    /**
     * 取订单对某对象的评价。
     *
     * @param orderId    订单主键
     * @param targetType 评价对象类型
     * @param targetId   评价对象主键
     * @return 评价，无则返回 null
     */
    FeRsvOrderReview selectReview(Long orderId, String targetType, Long targetId);

    /**
     * 列出对象收到的评价（评分汇总用）。
     *
     * @param targetType 评价对象类型
     * @param targetId   评价对象主键
     * @return 评价列表
     */
    List<FeRsvOrderReview> listReviewByTarget(String targetType, Long targetId);
}
