package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvScene;
import org.flowengine.reservation.domain.repository.FeRsvSceneRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvSceneMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.FeRsvScenePO;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvSceneConverter;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

/**
 * 场景分类仓储实现。
 * 20261007-chenweihua：显式 del_flag 条件，理由同维保计划仓储。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvSceneRepositoryImpl implements FeRsvSceneRepository {

    private final FeRsvSceneMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";
    /** 启用 */
    private static final String STATUS_ENABLED = "0";

    @Override
    public FeRsvScene selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvScenePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvScenePO::getId, id)
                .eq(FeRsvScenePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvSceneConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeRsvScene> listEnabled() {
        LambdaQueryWrapper<FeRsvScenePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvScenePO::getDelFlag, NOT_DELETED)
                .eq(FeRsvScenePO::getStatus, STATUS_ENABLED)
                .orderByAsc(FeRsvScenePO::getSort)
                .orderByAsc(FeRsvScenePO::getId);
        return mapper.selectList(wrapper).stream().map(FeRsvSceneConverter::toDomain).toList();
    }

    @Override
    public List<FeRsvScene> listByParentId(Long parentId) {
        LambdaQueryWrapper<FeRsvScenePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvScenePO::getDelFlag, NOT_DELETED)
                .eq(FeRsvScenePO::getStatus, STATUS_ENABLED)
                .eq(FeRsvScenePO::getParentId, parentId)
                .orderByAsc(FeRsvScenePO::getSort)
                .orderByAsc(FeRsvScenePO::getId);
        return mapper.selectList(wrapper).stream().map(FeRsvSceneConverter::toDomain).toList();
    }

    @Override
    public Long insert(FeRsvScene scene) {
        FeRsvScenePO _po = FeRsvSceneConverter.toPO(scene);
        mapper.insert(_po);
        scene.setId(_po.getId());
        return scene.getId();
    }

    @Override
    public int update(FeRsvScene scene) {
        return mapper.updateById(FeRsvSceneConverter.toPO(scene));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvScenePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvScenePO::getId, id)
                .eq(FeRsvScenePO::getDelFlag, NOT_DELETED)
                .set(FeRsvScenePO::getDelFlag, DELETED)
                .set(FeRsvScenePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(FeRsvSceneConverter.toPO(null), wrapper);
    }

    @Override
    public PageResult<FeRsvScene> selectPage(int pageNum, int pageSize, String keyword) {
        LambdaQueryWrapper<FeRsvScenePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvScenePO::getDelFlag, NOT_DELETED)
                .and(StringUtils.isNotBlank(keyword), w -> w.like(FeRsvScenePO::getName, keyword)
                        .or().like(FeRsvScenePO::getCode, keyword))
                .orderByAsc(FeRsvScenePO::getSort)
                .orderByAsc(FeRsvScenePO::getId);
        Page<FeRsvScenePO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeRsvSceneConverter::toDomain).toList(), poPage.getTotal(), pageNum, pageSize);
    }
}
