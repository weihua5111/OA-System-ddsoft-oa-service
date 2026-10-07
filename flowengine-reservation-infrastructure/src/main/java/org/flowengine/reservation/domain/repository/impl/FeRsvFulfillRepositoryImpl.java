package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.entity.FeRsvOrderReview;
import org.flowengine.reservation.domain.entity.FeRsvServiceAttachment;
import org.flowengine.reservation.domain.entity.FeRsvServiceRecord;
import org.flowengine.reservation.domain.entity.FeRsvServiceResult;
import org.flowengine.reservation.domain.repository.FeRsvFulfillRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvOrderReviewMapper;
import org.flowengine.reservation.infrastructure.mapper.FeRsvServiceAttachmentMapper;
import org.flowengine.reservation.infrastructure.mapper.FeRsvServiceRecordMapper;
import org.flowengine.reservation.infrastructure.mapper.FeRsvServiceResultMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 履约留痕仓储实现。
 * 20261007-chenweihua：服务记录与服务结果都是「一单一记录」（库里有部分唯一索引兜底），
 * 所以取数方法固定返回单条而不是列表——返回列表会诱导调用方写 {@code list.get(0)}，
 * 一旦哪天真的出现两条，取哪一条就成了未定义行为。
 */
@Repository
@RequiredArgsConstructor
public class FeRsvFulfillRepositoryImpl implements FeRsvFulfillRepository {

    private final FeRsvServiceRecordMapper recordMapper;
    private final FeRsvServiceResultMapper resultMapper;
    private final FeRsvServiceAttachmentMapper attachmentMapper;
    private final FeRsvOrderReviewMapper reviewMapper;

    private static final String NOT_DELETED = "0";

    @Override
    public FeRsvServiceRecord selectRecord(Long orderId) {
        LambdaQueryWrapper<FeRsvServiceRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvServiceRecord::getOrderId, orderId)
            .eq(FeRsvServiceRecord::getDelFlag, NOT_DELETED)
            .orderByDesc(FeRsvServiceRecord::getId)
            .last("LIMIT 1");
        return recordMapper.selectOne(wrapper);
    }

    @Override
    public int insertRecord(FeRsvServiceRecord record) {
        return recordMapper.insert(record);
    }

    @Override
    public int updateRecord(FeRsvServiceRecord record) {
        LambdaUpdateWrapper<FeRsvServiceRecord> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvServiceRecord::getId, record.getId())
            .eq(FeRsvServiceRecord::getDelFlag, NOT_DELETED);
        return recordMapper.update(record, wrapper);
    }

    @Override
    public FeRsvServiceResult selectResult(Long orderId) {
        LambdaQueryWrapper<FeRsvServiceResult> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvServiceResult::getOrderId, orderId)
            .eq(FeRsvServiceResult::getDelFlag, NOT_DELETED)
            .orderByDesc(FeRsvServiceResult::getId)
            .last("LIMIT 1");
        return resultMapper.selectOne(wrapper);
    }

    @Override
    public int insertResult(FeRsvServiceResult result) {
        return resultMapper.insert(result);
    }

    @Override
    public int updateResult(FeRsvServiceResult result) {
        LambdaUpdateWrapper<FeRsvServiceResult> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvServiceResult::getId, result.getId())
            .eq(FeRsvServiceResult::getDelFlag, NOT_DELETED);
        return resultMapper.update(result, wrapper);
    }

    @Override
    public int insertAttachments(List<FeRsvServiceAttachment> attachments) {
        if (attachments == null || attachments.isEmpty()) {
            return 0;
        }
        int rows = 0;
        for (FeRsvServiceAttachment attachment : attachments) {
            rows += attachmentMapper.insert(attachment);
        }
        return rows;
    }

    @Override
    public List<FeRsvServiceAttachment> listAttachments(Long orderId, String bizType) {
        LambdaQueryWrapper<FeRsvServiceAttachment> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvServiceAttachment::getOrderId, orderId)
            .eq(FeRsvServiceAttachment::getDelFlag, NOT_DELETED)
            .eq(StringUtils.isNotBlank(bizType), FeRsvServiceAttachment::getBizType, bizType)
            .orderByAsc(FeRsvServiceAttachment::getId);
        return attachmentMapper.selectList(wrapper);
    }

    @Override
    public int insertReview(FeRsvOrderReview review) {
        return reviewMapper.insert(review);
    }

    @Override
    public int updateReview(FeRsvOrderReview review) {
        LambdaUpdateWrapper<FeRsvOrderReview> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvOrderReview::getId, review.getId())
            .eq(FeRsvOrderReview::getDelFlag, NOT_DELETED);
        return reviewMapper.update(review, wrapper);
    }

    @Override
    public FeRsvOrderReview selectReview(Long orderId, String targetType, Long targetId) {
        LambdaQueryWrapper<FeRsvOrderReview> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderReview::getOrderId, orderId)
            .eq(FeRsvOrderReview::getTargetType, targetType)
            .eq(FeRsvOrderReview::getDelFlag, NOT_DELETED);
        // target_id 允许为空（如只评服务不评人），空值时按 IS NULL 匹配而不是跳过条件
        if (targetId == null) {
            wrapper.isNull(FeRsvOrderReview::getTargetId);
        } else {
            wrapper.eq(FeRsvOrderReview::getTargetId, targetId);
        }
        wrapper.last("LIMIT 1");
        return reviewMapper.selectOne(wrapper);
    }

    @Override
    public List<FeRsvOrderReview> listReviewByTarget(String targetType, Long targetId) {
        LambdaQueryWrapper<FeRsvOrderReview> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderReview::getTargetType, targetType)
            .eq(FeRsvOrderReview::getTargetId, targetId)
            .eq(FeRsvOrderReview::getDelFlag, NOT_DELETED)
            .eq(FeRsvOrderReview::getStatus, "visible")
            .orderByDesc(FeRsvOrderReview::getCreateTime);
        return reviewMapper.selectList(wrapper);
    }
}
