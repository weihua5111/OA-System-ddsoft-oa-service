package org.flowengine.wiki.infrastructure.wiki.repository.impl;

import org.flowengine.wiki.domain.model.wiki.entity.WikiCategory;
import org.flowengine.wiki.domain.model.wiki.repository.WikiCategoryRepository;
import org.flowengine.wiki.infrastructure.wiki.mapper.WikiCategoryMapper;
import org.flowengine.wiki.infrastructure.wiki.persistence.WikiCategoryPO;
import org.flowengine.wiki.infrastructure.wiki.persistence.converter.WikiConverter;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 词条分类仓储实现
 */
@Repository
public class WikiCategoryRepositoryImpl implements WikiCategoryRepository {

    private final WikiCategoryMapper categoryMapper;
    private final WikiConverter converter;

    public WikiCategoryRepositoryImpl(WikiCategoryMapper categoryMapper, WikiConverter converter) {
        this.categoryMapper = categoryMapper;
        this.converter = converter;
    }

    @Override
    public Optional<WikiCategory> findById(Long id) {
        WikiCategoryPO po = categoryMapper.selectById(id);
        return Optional.ofNullable(po).map(converter::toEntity);
    }

    @Override
    public WikiCategory save(WikiCategory entity) {
        WikiCategoryPO po = converter.toPO(entity);
        if (entity.getId() == null) {
            categoryMapper.insert(po);
        } else {
            categoryMapper.updateById(po);
        }
        return converter.toEntity(po);
    }

    @Override
    public void deleteById(Long id) {
        categoryMapper.deleteById(id);
    }

    @Override
    public boolean existsById(Long id) {
        return categoryMapper.selectById(id) != null;
    }

    @Override
    public List<WikiCategory> findAll() {
        return converter.toCategoryEntityList(categoryMapper.selectList(null));
    }

    @Override
    public long count() {
        return categoryMapper.selectCount(null);
    }

    @Override
    public List<WikiCategory> findByParentId(Long parentId) {
        return converter.toCategoryEntityList(categoryMapper.selectByParentId(parentId));
    }

    @Override
    public WikiCategory findByCategoryCode(String categoryCode) {
        return converter.toEntity(categoryMapper.selectByCategoryCode(categoryCode));
    }

    @Override
    public List<WikiCategory> findAllEnabled() {
        return converter.toCategoryEntityList(categoryMapper.selectAllEnabled());
    }

    @Override
    public List<WikiCategory> findHotCategories(int limit) {
        return converter.toCategoryEntityList(categoryMapper.selectHotCategories(limit));
    }

    @Override
    public void incrementEntryCount(Long id) {
        categoryMapper.incrementEntryCount(id);
    }

    @Override
    public void decrementEntryCount(Long id) {
        categoryMapper.decrementEntryCount(id);
    }
}
