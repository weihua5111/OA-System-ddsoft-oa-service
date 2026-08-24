package org.flowengine.wiki.infrastructure.wiki.repository.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.wiki.domain.model.wiki.entity.WikiVersion;
import org.flowengine.wiki.domain.model.wiki.repository.WikiVersionRepository;
import org.flowengine.wiki.infrastructure.wiki.mapper.WikiVersionMapper;
import org.flowengine.wiki.infrastructure.wiki.persistence.WikiVersionPO;
import org.flowengine.wiki.infrastructure.wiki.persistence.converter.WikiConverter;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 词条版本仓储实现
 */
@Repository
public class WikiVersionRepositoryImpl implements WikiVersionRepository {

    private final WikiVersionMapper versionMapper;
    private final WikiConverter converter;

    public WikiVersionRepositoryImpl(WikiVersionMapper versionMapper, WikiConverter converter) {
        this.versionMapper = versionMapper;
        this.converter = converter;
    }

    @Override
    public Optional<WikiVersion> findById(Long id) {
        WikiVersionPO po = versionMapper.selectById(id);
        return Optional.ofNullable(po).map(converter::toEntity);
    }

    @Override
    public WikiVersion save(WikiVersion entity) {
        WikiVersionPO po = converter.toVersionPO(entity);
        if (entity.getId() == null) {
            versionMapper.insert(po);
        } else {
            versionMapper.updateById(po);
        }
        return converter.toEntity(po);
    }

    @Override
    public void deleteById(Long id) {
        versionMapper.deleteById(id);
    }

    @Override
    public boolean existsById(Long id) {
        return versionMapper.selectById(id) != null;
    }

    @Override
    public List<WikiVersion> findAll() {
        return converter.toVersionEntityList(versionMapper.selectList(null));
    }

    @Override
    public long count() {
        return versionMapper.selectCount(null);
    }

    @Override
    public List<WikiVersion> findByArticleId(Long articleId) {
        return converter.toVersionEntityList(versionMapper.selectByArticleId(articleId));
    }

    @Override
    public WikiVersion findLatestByArticleId(Long articleId) {
        return converter.toEntity(versionMapper.selectLatestByArticleId(articleId));
    }

    @Override
    public WikiVersion findByArticleIdAndVersion(Long articleId, Integer version) {
        return converter.toEntity(versionMapper.selectByArticleIdAndVersion(articleId, version));
    }

    @Override
    public List<WikiVersion> findByUserId(Long userId, int page, int size) {
        Page<WikiVersionPO> pageParam = new Page<>(page, size);
        IPage<WikiVersionPO> result = versionMapper.selectPageByUserId(pageParam, userId);
        return converter.toVersionEntityList(result.getRecords());
    }

    @Override
    public long countByUserId(Long userId) {
        return versionMapper.countByUserId(userId);
    }
}
