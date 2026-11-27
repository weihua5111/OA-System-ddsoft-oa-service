package org.flowengine.wiki.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.wiki.domain.common.PageResult;
import org.flowengine.wiki.domain.entity.WikiFavorite;
import org.flowengine.wiki.domain.repository.FavoriteRepository;
import org.flowengine.wiki.infrastructure.mapper.WikiFavoriteMapper;
import org.flowengine.wiki.infrastructure.persistence.WikiFavoritePO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 收藏仓储实现。
 * 20261127-chenweihua：(user_id, article_id) 局部唯一 + ON CONFLICT DO NOTHING = 幂等收藏；
 * 返回 true 才给计数 +1，重复收藏不会把 favorite_count 越加越大。
 */
@RequiredArgsConstructor
@Repository
public class FavoriteRepositoryImpl implements FavoriteRepository {

    private final WikiFavoriteMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public boolean insertIfAbsent(WikiFavorite favorite) {
        WikiFavoritePO po = toPO(favorite);
        // 自定义 @Insert 不经 MyBatis-Plus 的 ASSIGN_ID 注入，雪花 id 在仓储侧生成
        po.setId(IdWorker.getId());
        int rows = mapper.insertIgnore(po);
        if (rows == 1) {
            favorite.setId(po.getId());
        }
        return rows == 1;
    }

    @Override
    public int softDelete(Long userId, Long articleId) {
        LambdaUpdateWrapper<WikiFavoritePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(WikiFavoritePO::getUserId, userId)
                .eq(WikiFavoritePO::getArticleId, articleId)
                .eq(WikiFavoritePO::getDelFlag, NOT_DELETED)
                .set(WikiFavoritePO::getDelFlag, DELETED)
                .set(WikiFavoritePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public PageResult<WikiFavorite> pageByUser(Long userId, int pageNum, int pageSize) {
        LambdaQueryWrapper<WikiFavoritePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WikiFavoritePO::getUserId, userId)
                .eq(WikiFavoritePO::getDelFlag, NOT_DELETED)
                .orderByDesc(WikiFavoritePO::getCreateTime);
        Page<WikiFavoritePO> p = mapper.selectPage(new Page<>(pageNum, Math.min(pageSize, 100)), wrapper);
        return PageResult.of(p.getRecords().stream().map(this::toDomain).toList(),
                p.getTotal(), pageNum, pageSize);
    }

    @Override
    public Set<Long> selectFavoritedArticleIds(Long userId, List<Long> articleIds) {
        if (userId == null || articleIds == null || articleIds.isEmpty()) {
            return Set.of();
        }
        LambdaQueryWrapper<WikiFavoritePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(WikiFavoritePO::getArticleId)
                .eq(WikiFavoritePO::getUserId, userId)
                .in(WikiFavoritePO::getArticleId, articleIds)
                .eq(WikiFavoritePO::getDelFlag, NOT_DELETED);
        return mapper.selectObjs(wrapper).stream()
                .filter(Objects::nonNull)
                .map(obj -> ((Number) obj).longValue())
                .collect(Collectors.toSet());
    }

    @Override
    public int softDeleteByArticleId(Long articleId) {
        LambdaUpdateWrapper<WikiFavoritePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(WikiFavoritePO::getArticleId, articleId)
                .eq(WikiFavoritePO::getDelFlag, NOT_DELETED)
                .set(WikiFavoritePO::getDelFlag, DELETED)
                .set(WikiFavoritePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private WikiFavorite toDomain(WikiFavoritePO po) {
        if (po == null) {
            return null;
        }
        WikiFavorite f = new WikiFavorite();
        f.setId(po.getId());
        f.setUserId(po.getUserId());
        f.setArticleId(po.getArticleId());
        f.setTenantId(po.getTenantId());
        f.setDelFlag(po.getDelFlag());
        f.setCreateBy(po.getCreateBy());
        f.setCreateTime(po.getCreateTime());
        f.setUpdateBy(po.getUpdateBy());
        f.setUpdateTime(po.getUpdateTime());
        return f;
    }

    private WikiFavoritePO toPO(WikiFavorite f) {
        WikiFavoritePO po = new WikiFavoritePO();
        po.setId(f.getId());
        po.setUserId(f.getUserId());
        po.setArticleId(f.getArticleId());
        po.setTenantId(f.getTenantId());
        po.setDelFlag(f.getDelFlag());
        po.setCreateBy(f.getCreateBy());
        po.setCreateTime(f.getCreateTime());
        po.setUpdateBy(f.getUpdateBy());
        po.setUpdateTime(f.getUpdateTime());
        return po;
    }
}
