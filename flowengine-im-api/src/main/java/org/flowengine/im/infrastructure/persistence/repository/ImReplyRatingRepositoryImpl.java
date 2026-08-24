package org.flowengine.im.infrastructure.persistence.repository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.model.aggregate.ImReplyRating;
import org.flowengine.im.domain.model.value.RatingType;
import org.flowengine.im.domain.model.value.TargetType;
import org.flowengine.im.domain.repository.ImReplyRatingRepository;
import org.flowengine.infrastructure.im.mapper.ImReplyRatingMapper;
import org.flowengine.infrastructure.im.po.ImReplyRatingPO;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * ImReplyRating Repository Implementation
 *
 * @author ChenWeihua
 * @date 2026-05-10
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ImReplyRatingRepositoryImpl implements ImReplyRatingRepository {

    private final ImReplyRatingMapper mapper;

    @Override
    public boolean existsByUserIdAndTargetIdAndTargetType(Long userId, String targetId, String targetType) {
        return mapper.checkUserRated(userId, targetType, targetId) > 0;
    }

    @Override
    public Optional<ImReplyRating> findByUserIdAndTargetIdAndTargetType(Long userId, String targetId, String targetType) {
        ImReplyRatingPO po = mapper.selectByUserAndTarget(userId, targetType, targetId);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public long countLikes(String targetId, String targetType) {
        return mapper.countLikes(targetType, targetId);
    }

    @Override
    public long countDislikes(String targetId, String targetType) {
        return mapper.countDislikes(targetType, targetId);
    }

    @Override
    public long countRatings(String targetId, String targetType) {
        return mapper.countRatings(targetType, targetId);
    }

    @Override
    public ImReplyRating save(ImReplyRating rating) {
        ImReplyRatingPO po = toPO(rating);
        mapper.insert(po);
        log.info("Rating saved, ratingId={}", rating.getRatingId());
        return rating;
    }

    @Override
    public ImReplyRating update(ImReplyRating rating) {
        ImReplyRatingPO po = toPO(rating);
        mapper.updateById(po);
        log.info("Rating updated, ratingId={}", rating.getRatingId());
        return rating;
    }

    @Override
    public void deleteById(String id) {
        mapper.deleteById(id);
        log.info("Rating deleted, ratingId={}", id);
    }

    private ImReplyRating toDomain(ImReplyRatingPO po) {
        ImReplyRating domain = new ImReplyRating();
        domain.setRatingId(po.getRatingId());
        domain.setUserId(po.getUserId());
        domain.setTargetType(TargetType.fromCode(po.getTargetType()));
        domain.setTargetId(po.getTargetId());
        domain.setRatingType(RatingType.fromCode(po.getRatingType()));
        domain.setRatingContent(po.getRatingContent());
        domain.setCreateBy(po.getCreateBy());
        domain.setCreateTime(po.getCreateTime());
        domain.setUpdateBy(po.getUpdateBy());
        domain.setUpdateTime(po.getUpdateTime());
        domain.setDelFlag(po.getDelFlag());
        return domain;
    }

    private ImReplyRatingPO toPO(ImReplyRating domain) {
        ImReplyRatingPO po = new ImReplyRatingPO();
        po.setRatingId(domain.getRatingId());
        po.setUserId(domain.getUserId());
        po.setTargetType(domain.getTargetType() != null ? domain.getTargetType().code() : null);
        po.setTargetId(domain.getTargetId());
        po.setRatingType(domain.getRatingType() != null ? domain.getRatingType().code() : null);
        po.setRatingContent(domain.getRatingContent());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateBy(domain.getUpdateBy());
        po.setUpdateTime(domain.getUpdateTime());
        po.setDelFlag(domain.getDelFlag());
        return po;
    }
}
