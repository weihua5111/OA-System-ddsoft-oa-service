package org.flowengine.newscollect.infrastructure.repository.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.newscollect.domain.model.newscollect.entity.NewsCollect;
import org.flowengine.newscollect.domain.model.newscollect.repository.NewsCollectRepository;
import org.flowengine.newscollect.infrastructure.mapper.NewsCollectMapper;
import org.flowengine.newscollect.infrastructure.persistence.NewsCollectPO;
import org.flowengine.newscollect.infrastructure.persistence.converter.NewsCollectConverter;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Implementation of NewsCollectRepository
 */
@Repository
@RequiredArgsConstructor
public class NewsCollectRepositoryImpl implements NewsCollectRepository {

    private final NewsCollectMapper newsCollectMapper;
    private final NewsCollectConverter converter;

    @Override
    public NewsCollect save(NewsCollect newsCollect) {
        NewsCollectPO po = converter.toPO(newsCollect);
        if (po.getId() == null) {
            newsCollectMapper.insert(po);
        } else {
            newsCollectMapper.updateById(po);
        }
        return converter.toDomain(po);
    }

    @Override
    public Optional<NewsCollect> findById(Long id) {
        NewsCollectPO po = newsCollectMapper.selectById(id);
        return Optional.ofNullable(po).map(converter::toDomain);
    }

    @Override
    public List<NewsCollect> findAllRoot() {
        return newsCollectMapper.selectAllRoot().stream()
                .map(converter::toDomain)
                .toList();
    }

    @Override
    public List<NewsCollect> findByDeleteFlag(Integer deleteFlag) {
        return newsCollectMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<NewsCollectPO>()
                        .eq(NewsCollectPO::getDeleteFlag, deleteFlag)
        ).stream().map(converter::toDomain).toList();
    }

    @Override
    public void logicalDeleteById(Long id) {
        newsCollectMapper.logicalDeleteById(id);
    }

    @Override
    public void updateSort(Long id, Integer sort) {
        newsCollectMapper.updateSort(id, sort);
    }

    @Override
    public long countAll() {
        return newsCollectMapper.countAll();
    }
}
