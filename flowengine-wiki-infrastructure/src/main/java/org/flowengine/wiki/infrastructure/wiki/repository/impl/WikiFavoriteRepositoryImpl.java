package org.flowengine.wiki.infrastructure.wiki.repository.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.wiki.domain.model.wiki.entity.WikiFavorite;
import org.flowengine.wiki.domain.model.wiki.repository.WikiFavoriteRepository;
import org.flowengine.wiki.infrastructure.wiki.mapper.WikiFavoriteMapper;
import org.flowengine.wiki.infrastructure.wiki.persistence.WikiFavoritePO;
import org.flowengine.wiki.infrastructure.wiki.persistence.converter.WikiConverter;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 词条收藏仓储实现
 */
@Repository
public class WikiFavoriteRepositoryImpl implements WikiFavoriteRepository {

    private final WikiFavoriteMapper favoriteMapper;
    private final WikiConverter converter;

    public WikiFavoriteRepositoryImpl(WikiFavoriteMapper favoriteMapper, WikiConverter converter) {
        this.favoriteMapper = favoriteMapper;
        this.converter = converter;
    }

    @Override
    public Optional<WikiFavorite> findById(Long id) {
        WikiFavoritePO po = favoriteMapper.selectById(id);
        return Optional.ofNullable(po).map(converter::toEntity);
    }

    @Override
    public WikiFavorite save(WikiFavorite entity) {
        WikiFavoritePO po = converter.toFavoritePO(entity);
        if (entity.getId() == null) {
            favoriteMapper.insert(po);
        } else {
            favoriteMapper.updateById(po);
        }
        return converter.toEntity(po);
    }

    @Override
    public void deleteById(Long id) {
        favoriteMapper.deleteById(id);
    }

    @Override
    public boolean existsById(Long id) {
        return favoriteMapper.selectById(id) != null;
    }

    @Override
    public List<WikiFavorite> findAll() {
        return favoriteMapper.selectList(null).stream().map(converter::toEntity).toList();
    }

    @Override
    public long count() {
        return favoriteMapper.selectCount(null);
    }

    @Override
    public List<WikiFavorite> findByUserId(Long userId, int page, int size) {
        Page<WikiFavoritePO> pageParam = new Page<>(page, size);
        IPage<WikiFavoritePO> result = favoriteMapper.selectPageByUserId(pageParam, userId);
        return result.getRecords().stream().map(converter::toEntity).toList();
    }

    @Override
    public WikiFavorite findByUserIdAndArticleId(Long userId, Long articleId) {
        return converter.toEntity(favoriteMapper.selectByUserIdAndArticleId(userId, articleId));
    }

    @Override
    public boolean existsByUserIdAndArticleId(Long userId, Long articleId) {
        return favoriteMapper.existsByUserIdAndArticleId(userId, articleId);
    }

    @Override
    public void deleteByUserIdAndArticleId(Long userId, Long articleId) {
        favoriteMapper.deleteByUserIdAndArticleId(userId, articleId);
    }

    @Override
    public long countByUserId(Long userId) {
        return favoriteMapper.countByUserId(userId);
    }

    @Override
    public long countByArticleId(Long articleId) {
        return favoriteMapper.countByArticleId(articleId);
    }
}
