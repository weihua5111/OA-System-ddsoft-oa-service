package org.flowengine.wiki.infrastructure.wiki.repository.impl;

import org.flowengine.wiki.domain.model.wiki.entity.WikiLike;
import org.flowengine.wiki.domain.model.wiki.repository.WikiLikeRepository;
import org.flowengine.wiki.infrastructure.wiki.mapper.WikiLikeMapper;
import org.flowengine.wiki.infrastructure.wiki.persistence.WikiLikePO;
import org.flowengine.wiki.infrastructure.wiki.persistence.converter.WikiConverter;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 词条点赞仓储实现
 */
@Repository
public class WikiLikeRepositoryImpl implements WikiLikeRepository {

    private final WikiLikeMapper likeMapper;
    private final WikiConverter converter;

    public WikiLikeRepositoryImpl(WikiLikeMapper likeMapper, WikiConverter converter) {
        this.likeMapper = likeMapper;
        this.converter = converter;
    }

    @Override
    public Optional<WikiLike> findById(Long id) {
        WikiLikePO po = likeMapper.selectById(id);
        return Optional.ofNullable(po).map(converter::toEntity);
    }

    @Override
    public WikiLike save(WikiLike entity) {
        WikiLikePO po = converter.toLikePO(entity);
        if (entity.getId() == null) {
            likeMapper.insert(po);
        } else {
            likeMapper.updateById(po);
        }
        return converter.toEntity(po);
    }

    @Override
    public void deleteById(Long id) {
        likeMapper.deleteById(id);
    }

    @Override
    public boolean existsById(Long id) {
        return likeMapper.selectById(id) != null;
    }

    @Override
    public List<WikiLike> findAll() {
        return likeMapper.selectList(null).stream().map(converter::toEntity).toList();
    }

    @Override
    public long count() {
        return likeMapper.selectCount(null);
    }

    @Override
    public WikiLike findByUserIdAndArticleId(Long userId, Long articleId) {
        return converter.toEntity(likeMapper.selectByUserIdAndArticleId(userId, articleId));
    }

    @Override
    public boolean existsByUserIdAndArticleId(Long userId, Long articleId) {
        return likeMapper.existsByUserIdAndArticleId(userId, articleId);
    }

    @Override
    public void deleteByUserIdAndArticleId(Long userId, Long articleId) {
        likeMapper.deleteByUserIdAndArticleId(userId, articleId);
    }

    @Override
    public long countByArticleId(Long articleId) {
        return likeMapper.countByArticleId(articleId);
    }
}
