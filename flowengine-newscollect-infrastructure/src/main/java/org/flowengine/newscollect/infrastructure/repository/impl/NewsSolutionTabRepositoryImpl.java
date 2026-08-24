package org.flowengine.newscollect.infrastructure.repository.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.newscollect.domain.model.newscollect.entity.NewsSolutionTab;
import org.flowengine.newscollect.domain.model.newscollect.repository.NewsSolutionTabRepository;
import org.flowengine.newscollect.infrastructure.mapper.NewsSolutionTabMapper;
import org.flowengine.newscollect.infrastructure.persistence.NewsSolutionTabPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Implementation of NewsSolutionTabRepository
 */
@Repository
@RequiredArgsConstructor
public class NewsSolutionTabRepositoryImpl implements NewsSolutionTabRepository {

    private final NewsSolutionTabMapper tabMapper;

    private NewsSolutionTab toDomain(NewsSolutionTabPO po) {
        NewsSolutionTab entity = new NewsSolutionTab();
        entity.setId(po.getId());
        entity.setTabName(po.getTabName());
        entity.setNewsList(po.getNewsList());
        entity.setNewsCollects(po.getNewsCollects());
        entity.setParentId(po.getParentId());
        entity.setNewsSolutionId(po.getNewsSolutionId());
        entity.setDeleteFlag(po.getDeleteFlag());
        entity.setSort(po.getSort());
        return entity;
    }

    private NewsSolutionTabPO toPO(NewsSolutionTab entity) {
        NewsSolutionTabPO po = new NewsSolutionTabPO();
        po.setId(entity.getId());
        po.setTabName(entity.getTabName());
        po.setNewsList(entity.getNewsList());
        po.setNewsCollects(entity.getNewsCollects());
        po.setParentId(entity.getParentId());
        po.setNewsSolutionId(entity.getNewsSolutionId());
        po.setDeleteFlag(entity.getDeleteFlag());
        po.setSort(entity.getSort());
        return po;
    }

    @Override
    public NewsSolutionTab save(NewsSolutionTab tab) {
        NewsSolutionTabPO po = toPO(tab);
        if (po.getId() == null) {
            tabMapper.insert(po);
        } else {
            tabMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public Optional<NewsSolutionTab> findById(Long id) {
        NewsSolutionTabPO po = tabMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<NewsSolutionTab> findBySolutionId(Long newsSolutionId) {
        return tabMapper.selectBySolutionId(newsSolutionId).stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public List<NewsSolutionTab> findRootTabs(Long newsSolutionId) {
        return tabMapper.selectRootTabs(newsSolutionId).stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public List<NewsSolutionTab> findByParentId(Long parentId) {
        return tabMapper.selectByParentId(parentId).stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public void logicalDeleteById(Long id) {
        tabMapper.logicalDeleteById(id);
    }

    @Override
    public void updateSort(Long id, Integer sort) {
        tabMapper.updateSort(id, sort);
    }
}
