package org.flowengine.answer.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.answer.domain.entity.QaLike;
import org.flowengine.answer.domain.repository.LikeRepository;
import org.flowengine.answer.infrastructure.mapper.QaLikeMapper;
import org.flowengine.answer.infrastructure.persistence.QaLikePO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 点赞仓储实现。
 * 20261126-chenweihua：(user_id, target_type, target_id) 局部唯一——insert 冲突即视为已赞（幂等）；
 * selectLikedTargetIds 一次 IN 查回本页已赞集合，列表页组装 liked 标记禁 N+1（Task 6 消费）。
 */
@Slf4j
@RequiredArgsConstructor
@Repository("answerLikeRepositoryImpl")
public class LikeRepositoryImpl implements LikeRepository {

    private final QaLikeMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public boolean exists(Long userId, String targetType, Long targetId) {
        LambdaQueryWrapper<QaLikePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QaLikePO::getUserId, userId)
                .eq(QaLikePO::getTargetType, targetType)
                .eq(QaLikePO::getTargetId, targetId)
                .eq(QaLikePO::getDelFlag, NOT_DELETED);
        Long count = mapper.selectCount(wrapper);
        return count != null && count > 0;
    }

    @Override
    public boolean insertIfAbsent(QaLike like) {
        QaLikePO po = toPO(like);
        // 自定义 @Insert 不经 MyBatis-Plus 注入的 IdType.ASSIGN_ID，雪花 id 在仓储侧生成
        po.setId(IdWorker.getId());
        int rows = mapper.insertIgnore(po);
        if (rows == 1) {
            like.setId(po.getId());
        }
        return rows == 1;
    }

    @Override
    public int softDelete(Long userId, String targetType, Long targetId) {
        LambdaUpdateWrapper<QaLikePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaLikePO::getUserId, userId)
                .eq(QaLikePO::getTargetType, targetType)
                .eq(QaLikePO::getTargetId, targetId)
                .eq(QaLikePO::getDelFlag, NOT_DELETED)
                .set(QaLikePO::getDelFlag, DELETED)
                .set(QaLikePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int softDeleteByTarget(String targetType, Long targetId) {
        LambdaUpdateWrapper<QaLikePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaLikePO::getTargetType, targetType)
                .eq(QaLikePO::getTargetId, targetId)
                .eq(QaLikePO::getDelFlag, NOT_DELETED)
                .set(QaLikePO::getDelFlag, DELETED)
                .set(QaLikePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int softDeleteByTargets(String targetType, List<Long> targetIds) {
        if (targetIds == null || targetIds.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<QaLikePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaLikePO::getTargetType, targetType)
                .in(QaLikePO::getTargetId, targetIds)
                .eq(QaLikePO::getDelFlag, NOT_DELETED)
                .set(QaLikePO::getDelFlag, DELETED)
                .set(QaLikePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public Set<Long> selectLikedTargetIds(Long userId, String targetType, List<Long> targetIds) {
        if (targetIds == null || targetIds.isEmpty()) {
            return Set.of();
        }
        LambdaQueryWrapper<QaLikePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(QaLikePO::getTargetId)
                .eq(QaLikePO::getUserId, userId)
                .eq(QaLikePO::getTargetType, targetType)
                .in(QaLikePO::getTargetId, targetIds)
                .eq(QaLikePO::getDelFlag, NOT_DELETED);
        return mapper.selectObjs(wrapper).stream()
                .filter(Objects::nonNull)
                .map(obj -> ((Number) obj).longValue())
                .collect(Collectors.toSet());
    }

    private QaLikePO toPO(QaLike like) {
        QaLikePO po = new QaLikePO();
        po.setId(like.getId());
        po.setUserId(like.getUserId());
        po.setTargetType(like.getTargetType());
        po.setTargetId(like.getTargetId());
        po.setTenantId(like.getTenantId());
        po.setDelFlag(like.getDelFlag());
        po.setCreateBy(like.getCreateBy());
        po.setCreateTime(like.getCreateTime());
        po.setUpdateBy(like.getUpdateBy());
        po.setUpdateTime(like.getUpdateTime());
        return po;
    }
}
