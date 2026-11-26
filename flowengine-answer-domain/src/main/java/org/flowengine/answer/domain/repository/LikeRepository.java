package org.flowengine.answer.domain.repository;

import org.flowengine.answer.domain.entity.QaLike;

import java.util.List;
import java.util.Set;

/**
 * 点赞仓储接口。
 * 20261126-chenweihua：实现在 infrastructure.repository.impl（Task 4）。
 * (user_id, target_type, target_id) 局部唯一——insert 冲突即视为已赞（幂等）。
 */
public interface LikeRepository {

    boolean exists(Long userId, String targetType, Long targetId);

    int insert(QaLike like);

    int softDelete(Long userId, String targetType, Long targetId);

    int softDeleteByTarget(String targetType, Long targetId);

    /**
     * 批量查当前用户已赞的目标 id 集合：列表页组装 liked 标记用，禁 N+1（Task 6 消费）。
     * targetIds 为空时返回空集合。
     */
    Set<Long> selectLikedTargetIds(Long userId, String targetType, List<Long> targetIds);
}
