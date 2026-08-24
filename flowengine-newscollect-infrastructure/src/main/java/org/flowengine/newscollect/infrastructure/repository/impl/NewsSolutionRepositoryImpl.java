package org.flowengine.newscollect.infrastructure.repository.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.newscollect.domain.model.newscollect.entity.NewsSolution;
import org.flowengine.newscollect.domain.model.newscollect.repository.NewsSolutionRepository;
import org.flowengine.newscollect.infrastructure.mapper.NewsSolutionMapper;
import org.flowengine.newscollect.infrastructure.persistence.NewsSolutionPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Implementation of NewsSolutionRepository
 */
@Repository
@RequiredArgsConstructor
public class NewsSolutionRepositoryImpl implements NewsSolutionRepository {

    private final NewsSolutionMapper solutionMapper;

    private NewsSolution toDomain(NewsSolutionPO po) {
        NewsSolution entity = new NewsSolution();
        entity.setId(po.getId());
        entity.setTitle(po.getTitle());
        entity.setIsTop(po.getIsTop());
        entity.setIsStat(po.getIsStat());
        entity.setColumnDictId(po.getColumnDictId());
        entity.setTypeDictId(po.getTypeDictId());
        entity.setBackImg(po.getBackImg());
        entity.setCoverImg(po.getCoverImg());
        entity.setTopImg(po.getTopImg());
        entity.setIntroduction(po.getIntroduction());
        entity.setDeleteFlag(po.getDeleteFlag());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    private NewsSolutionPO toPO(NewsSolution entity) {
        NewsSolutionPO po = new NewsSolutionPO();
        po.setId(entity.getId());
        po.setTitle(entity.getTitle());
        po.setIsTop(entity.getIsTop());
        po.setIsStat(entity.getIsStat());
        po.setColumnDictId(entity.getColumnDictId());
        po.setTypeDictId(entity.getTypeDictId());
        po.setBackImg(entity.getBackImg());
        po.setCoverImg(entity.getCoverImg());
        po.setTopImg(entity.getTopImg());
        po.setIntroduction(entity.getIntroduction());
        po.setDeleteFlag(entity.getDeleteFlag());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }

    @Override
    public NewsSolution save(NewsSolution solution) {
        NewsSolutionPO po = toPO(solution);
        if (po.getId() == null) {
            solutionMapper.insert(po);
        } else {
            solutionMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public Optional<NewsSolution> findById(Long id) {
        NewsSolutionPO po = solutionMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<NewsSolution> findAll() {
        return solutionMapper.selectAll().stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public List<NewsSolution> findTopSolutions() {
        return solutionMapper.selectTopSolutions().stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public List<NewsSolution> findByColumnDictId(String columnDictId) {
        return solutionMapper.selectByColumnDictId(columnDictId).stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public void logicalDeleteById(Long id) {
        solutionMapper.logicalDeleteById(id);
    }

    @Override
    public long countAll() {
        return solutionMapper.countAll();
    }
}
