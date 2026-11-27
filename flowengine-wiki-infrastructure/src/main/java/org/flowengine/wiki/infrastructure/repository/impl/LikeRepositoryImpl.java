package org.flowengine.wiki.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import org.flowengine.wiki.domain.entity.WikiLike;
import org.flowengine.wiki.domain.repository.LikeRepository;
import org.flowengine.wiki.infrastructure.mapper.WikiLikeMapper;
import org.flowengine.wiki.infrastructure.persistence.WikiLikePO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 点赞仓储实现。
 * 20261127-chenweihua：语义与收藏一致——幂等新增，返回 true 才给 like_count +1。
 */
@RequiredArgsConstructor
@Repository
public class LikeRepositoryImpl implements LikeRepository {

    private final WikiLikeMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public boolean insertIfAbsent(WikiLike like) {
        WikiLikePO po = toPO(like);
        po.setId(IdWorker.getId());
        int rows = mapper.insertIgnore(po);
        if (rows == 1) {
            like.setId(po.getId());
        }
        return rows == 1;
    }

    @Override
    public int softDelete(Long userId, Long articleId) {
        LambdaUpdateWrapper<WikiLikePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(WikiLikePO::getUserId, userId)
                .eq(WikiLikePO::getArticleId, articleId)
                .eq(WikiLikePO::getDelFlag, NOT_DELETED)
                .set(WikiLikePO::getDelFlag, DELETED)
                .set(WikiLikePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public Set<Long> selectLikedArticleIds(Long userId, List<Long> articleIds) {
        if (userId == null || articleIds == null || articleIds.isEmpty()) {
            return Set.of();
        }
        LambdaQueryWrapper<WikiLikePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(WikiLikePO::getArticleId)
                .eq(WikiLikePO::getUserId, userId)
                .in(WikiLikePO::getArticleId, articleIds)
                .eq(WikiLikePO::getDelFlag, NOT_DELETED);
        return mapper.selectObjs(wrapper).stream()
                .filter(Objects::nonNull)
                .map(obj -> ((Number) obj).longValue())
                .collect(Collectors.toSet());
    }

    @Override
    public int softDeleteByArticleId(Long articleId) {
        LambdaUpdateWrapper<WikiLikePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(WikiLikePO::getArticleId, articleId)
                .eq(WikiLikePO::getDelFlag, NOT_DELETED)
                .set(WikiLikePO::getDelFlag, DELETED)
                .set(WikiLikePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private WikiLikePO toPO(WikiLike like) {
        WikiLikePO po = new WikiLikePO();
        po.setId(like.getId());
        po.setUserId(like.getUserId());
        po.setArticleId(like.getArticleId());
        po.setTenantId(like.getTenantId());
        po.setDelFlag(like.getDelFlag());
        po.setCreateBy(like.getCreateBy());
        po.setCreateTime(like.getCreateTime());
        po.setUpdateBy(like.getUpdateBy());
        po.setUpdateTime(like.getUpdateTime());
        return po;
    }
}
