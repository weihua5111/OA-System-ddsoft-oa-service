package org.flowengine.wiki.infrastructure.wiki.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.wiki.domain.model.wiki.entity.WikiArticle;
import org.flowengine.wiki.domain.model.wiki.repository.WikiArticleRepository;
import org.flowengine.wiki.infrastructure.wiki.mapper.WikiArticleMapper;
import org.flowengine.wiki.infrastructure.wiki.persistence.WikiArticlePO;
import org.flowengine.wiki.infrastructure.wiki.persistence.converter.WikiConverter;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 词条仓储实现
 */
@Repository
public class WikiArticleRepositoryImpl implements WikiArticleRepository {

    private final WikiArticleMapper articleMapper;
    private final WikiConverter converter;

    public WikiArticleRepositoryImpl(WikiArticleMapper articleMapper, WikiConverter converter) {
        this.articleMapper = articleMapper;
        this.converter = converter;
    }

    @Override
    public Optional<WikiArticle> findById(Long id) {
        WikiArticlePO po = articleMapper.selectById(id);
        return Optional.ofNullable(po).map(converter::toEntity);
    }

    @Override
    public WikiArticle save(WikiArticle entity) {
        WikiArticlePO po = converter.toPO(entity);
        if (entity.getId() == null) {
            articleMapper.insert(po);
        } else {
            articleMapper.updateById(po);
        }
        return converter.toEntity(po);
    }

    @Override
    public void deleteById(Long id) {
        articleMapper.deleteById(id);
    }

    @Override
    public boolean existsById(Long id) {
        return articleMapper.selectById(id) != null;
    }

    @Override
    public List<WikiArticle> findAll() {
        LambdaQueryWrapper<WikiArticlePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WikiArticlePO::getDelFlag, "0");
        return converter.toEntityList(articleMapper.selectList(wrapper));
    }

    @Override
    public long count() {
        LambdaQueryWrapper<WikiArticlePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WikiArticlePO::getDelFlag, "0");
        return articleMapper.selectCount(wrapper);
    }

    @Override
    public List<WikiArticle> findByCategoryId(Long categoryId, int page, int size) {
        Page<WikiArticlePO> pageParam = new Page<>(page, size);
        IPage<WikiArticlePO> result = articleMapper.selectPageByCondition(
            pageParam, null, categoryId, WikiArticle.STATUS_PUBLISHED);
        return converter.toEntityList(result.getRecords());
    }

    @Override
    public List<WikiArticle> searchByKeyword(String keyword, int page, int size) {
        Page<WikiArticlePO> pageParam = new Page<>(page, size);
        IPage<WikiArticlePO> result = articleMapper.searchByKeyword(pageParam, keyword);
        return converter.toEntityList(result.getRecords());
    }

    @Override
    public List<WikiArticle> findByUserId(Long userId, int page, int size) {
        Page<WikiArticlePO> pageParam = new Page<>(page, size);
        IPage<WikiArticlePO> result = articleMapper.selectPageByUserId(pageParam, userId);
        return converter.toEntityList(result.getRecords());
    }

    @Override
    public List<WikiArticle> findHotArticles(int limit) {
        return converter.toEntityList(articleMapper.selectHotArticles(limit));
    }

    @Override
    public List<WikiArticle> findLatestArticles(int limit) {
        return converter.toEntityList(articleMapper.selectLatestArticles(limit));
    }

    @Override
    public List<WikiArticle> findTopArticles() {
        return converter.toEntityList(articleMapper.selectTopArticles());
    }

    @Override
    public List<WikiArticle> findEssenceArticles(int limit) {
        return converter.toEntityList(articleMapper.selectEssenceArticles(limit));
    }

    @Override
    public void incrementReadCount(Long id) {
        articleMapper.incrementReadCount(id);
    }

    @Override
    public void incrementLikeCount(Long id) {
        articleMapper.incrementLikeCount(id);
    }

    @Override
    public void incrementFavoriteCount(Long id) {
        articleMapper.incrementFavoriteCount(id);
    }

    @Override
    public void decrementFavoriteCount(Long id) {
        articleMapper.decrementFavoriteCount(id);
    }

    @Override
    public List<WikiArticle> findByStatus(String status, int page, int size) {
        Page<WikiArticlePO> pageParam = new Page<>(page, size);
        IPage<WikiArticlePO> result = articleMapper.selectPageByCondition(
            pageParam, null, null, status);
        return converter.toEntityList(result.getRecords());
    }

    @Override
    public long countByCategoryId(Long categoryId) {
        return articleMapper.countByCategoryId(categoryId);
    }

    @Override
    public long countByUserId(Long userId) {
        return articleMapper.countByUserId(userId);
    }
}
