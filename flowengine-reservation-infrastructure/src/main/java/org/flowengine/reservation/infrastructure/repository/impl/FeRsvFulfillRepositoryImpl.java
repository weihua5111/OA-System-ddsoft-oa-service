package org.flowengine.reservation.infrastructure.repository.impl;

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
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvServiceRecordConverter;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvServiceResultConverter;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvServiceAttachmentConverter;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvOrderReviewConverter;
import org.flowengine.reservation.infrastructure.persistence.FeRsvServiceAttachmentPO;
import org.flowengine.reservation.infrastructure.persistence.FeRsvServiceRecordPO;
import org.flowengine.reservation.infrastructure.persistence.FeRsvServiceResultPO;
import org.flowengine.reservation.infrastructure.persistence.FeRsvOrderReviewPO;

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
        LambdaQueryWrapper<FeRsvServiceRecordPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvServiceRecordPO::getOrderId, orderId)
            .eq(FeRsvServiceRecordPO::getDelFlag, NOT_DELETED)
            .orderByDesc(FeRsvServiceRecordPO::getId)
            .last("LIMIT 1");
        return FeRsvServiceRecordConverter.toDomain(recordMapper.selectOne(wrapper));
    }

    @Override
    public int insertRecord(FeRsvServiceRecord record) {
        return recordMapper.insert(FeRsvServiceRecordConverter.toPO(record));
    }

    @Override
    public int updateRecord(FeRsvServiceRecord record) {
        LambdaUpdateWrapper<FeRsvServiceRecordPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvServiceRecordPO::getId, record.getId())
            .eq(FeRsvServiceRecordPO::getDelFlag, NOT_DELETED);
        return recordMapper.update(FeRsvServiceRecordConverter.toPO(record), wrapper);
    }

    @Override
    public FeRsvServiceResult selectResult(Long orderId) {
        LambdaQueryWrapper<FeRsvServiceResultPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvServiceResultPO::getOrderId, orderId)
            .eq(FeRsvServiceResultPO::getDelFlag, NOT_DELETED)
            .orderByDesc(FeRsvServiceResultPO::getId)
            .last("LIMIT 1");
        return FeRsvServiceResultConverter.toDomain(resultMapper.selectOne(wrapper));
    }

    @Override
    public int insertResult(FeRsvServiceResult result) {
        return resultMapper.insert(FeRsvServiceResultConverter.toPO(result));
    }

    @Override
    public int updateResult(FeRsvServiceResult result) {
        LambdaUpdateWrapper<FeRsvServiceResultPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvServiceResultPO::getId, result.getId())
            .eq(FeRsvServiceResultPO::getDelFlag, NOT_DELETED);
        return resultMapper.update(FeRsvServiceResultConverter.toPO(result), wrapper);
    }

    @Override
    public int insertAttachments(List<FeRsvServiceAttachment> attachments) {
        if (attachments == null || attachments.isEmpty()) {
            return 0;
        }
        int rows = 0;
        for (FeRsvServiceAttachment attachment : attachments) {
            rows += attachmentMapper.insert(FeRsvServiceAttachmentConverter.toPO(attachment));
        }
        return rows;
    }

    @Override
    public List<FeRsvServiceAttachment> listAttachments(Long orderId, String bizType) {
        LambdaQueryWrapper<FeRsvServiceAttachmentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvServiceAttachmentPO::getOrderId, orderId)
            .eq(FeRsvServiceAttachmentPO::getDelFlag, NOT_DELETED)
            .eq(StringUtils.isNotBlank(bizType), FeRsvServiceAttachmentPO::getBizType, bizType)
            .orderByAsc(FeRsvServiceAttachmentPO::getId);
        return attachmentMapper.selectList(wrapper).stream().map(FeRsvServiceAttachmentConverter::toDomain).toList();
    }

    @Override
    public int insertReview(FeRsvOrderReview review) {
        return reviewMapper.insert(FeRsvOrderReviewConverter.toPO(review));
    }

    @Override
    public int updateReview(FeRsvOrderReview review) {
        LambdaUpdateWrapper<FeRsvOrderReviewPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvOrderReviewPO::getId, review.getId())
            .eq(FeRsvOrderReviewPO::getDelFlag, NOT_DELETED);
        return reviewMapper.update(FeRsvOrderReviewConverter.toPO(review), wrapper);
    }

    @Override
    public FeRsvOrderReview selectReview(Long orderId, String targetType, Long targetId) {
        LambdaQueryWrapper<FeRsvOrderReviewPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderReviewPO::getOrderId, orderId)
            .eq(FeRsvOrderReviewPO::getTargetType, targetType)
            .eq(FeRsvOrderReviewPO::getDelFlag, NOT_DELETED);
        // target_id 允许为空（如只评服务不评人），空值时按 IS NULL 匹配而不是跳过条件
        if (targetId == null) {
            wrapper.isNull(FeRsvOrderReviewPO::getTargetId);
        } else {
            wrapper.eq(FeRsvOrderReviewPO::getTargetId, targetId);
        }
        wrapper.last("LIMIT 1");
        return FeRsvOrderReviewConverter.toDomain(reviewMapper.selectOne(wrapper));
    }

    @Override
    public List<FeRsvOrderReview> listReviewByTarget(String targetType, Long targetId) {
        LambdaQueryWrapper<FeRsvOrderReviewPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvOrderReviewPO::getTargetType, targetType)
            .eq(FeRsvOrderReviewPO::getTargetId, targetId)
            .eq(FeRsvOrderReviewPO::getDelFlag, NOT_DELETED)
            .eq(FeRsvOrderReviewPO::getStatus, "visible")
            .orderByDesc(FeRsvOrderReviewPO::getCreateTime);
        return reviewMapper.selectList(wrapper).stream().map(FeRsvOrderReviewConverter::toDomain).toList();
    }
}
