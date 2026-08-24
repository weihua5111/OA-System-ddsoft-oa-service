package org.flowengine.newscollect.infrastructure.repository.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.newscollect.domain.model.newscollect.entity.NewsSolutionTheme;
import org.flowengine.newscollect.domain.model.newscollect.repository.NewsSolutionThemeRepository;
import org.flowengine.newscollect.infrastructure.mapper.NewsSolutionThemeMapper;
import org.flowengine.newscollect.infrastructure.persistence.NewsSolutionThemePO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Implementation of NewsSolutionThemeRepository
 */
@Repository
@RequiredArgsConstructor
public class NewsSolutionThemeRepositoryImpl implements NewsSolutionThemeRepository {

    private final NewsSolutionThemeMapper themeMapper;

    private NewsSolutionTheme toDomain(NewsSolutionThemePO po) {
        NewsSolutionTheme entity = new NewsSolutionTheme();
        entity.setId(po.getId());
        entity.setTitle(po.getTitle());
        entity.setIntroduction(po.getIntroduction());
        entity.setBanner(po.getBanner());
        entity.setColumnDictId(po.getColumnDictId());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateTime(po.getUpdateTime());
        return entity;
    }

    private NewsSolutionThemePO toPO(NewsSolutionTheme entity) {
        NewsSolutionThemePO po = new NewsSolutionThemePO();
        po.setId(entity.getId());
        po.setTitle(entity.getTitle());
        po.setIntroduction(entity.getIntroduction());
        po.setBanner(entity.getBanner());
        po.setColumnDictId(entity.getColumnDictId());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateTime(entity.getUpdateTime());
        return po;
    }

    @Override
    public NewsSolutionTheme save(NewsSolutionTheme theme) {
        NewsSolutionThemePO po = toPO(theme);
        if (po.getId() == null) {
            themeMapper.insert(po);
        } else {
            themeMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public Optional<NewsSolutionTheme> findById(Long id) {
        NewsSolutionThemePO po = themeMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<NewsSolutionTheme> findAll() {
        return themeMapper.selectAll().stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public List<NewsSolutionTheme> findByColumnDictId(String columnDictId) {
        return themeMapper.selectByColumnDictId(columnDictId).stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public void logicalDeleteById(Long id) {
        themeMapper.logicalDeleteById(id);
    }

    @Override
    public long countAll() {
        return themeMapper.countAll();
    }
}
