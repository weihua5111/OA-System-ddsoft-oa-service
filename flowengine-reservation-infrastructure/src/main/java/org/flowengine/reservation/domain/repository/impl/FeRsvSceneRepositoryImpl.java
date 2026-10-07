package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.domain.entity.FeRsvScene;
import org.flowengine.reservation.domain.repository.FeRsvSceneRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvSceneMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 场景分类仓储实现。
 * 20261007-chenweihua：显式 del_flag 条件，理由同维保计划仓储。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvSceneRepositoryImpl implements FeRsvSceneRepository {

    private final FeRsvSceneMapper mapper;

    private static final String NOT_DELETED = "0";
    /** 启用 */
    private static final String STATUS_ENABLED = "0";

    @Override
    public FeRsvScene selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvScene> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvScene::getId, id)
                .eq(FeRsvScene::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<FeRsvScene> listEnabled() {
        LambdaQueryWrapper<FeRsvScene> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvScene::getDelFlag, NOT_DELETED)
                .eq(FeRsvScene::getStatus, STATUS_ENABLED)
                .orderByAsc(FeRsvScene::getSort)
                .orderByAsc(FeRsvScene::getId);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<FeRsvScene> listByParentId(Long parentId) {
        LambdaQueryWrapper<FeRsvScene> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvScene::getDelFlag, NOT_DELETED)
                .eq(FeRsvScene::getStatus, STATUS_ENABLED)
                .eq(FeRsvScene::getParentId, parentId)
                .orderByAsc(FeRsvScene::getSort)
                .orderByAsc(FeRsvScene::getId);
        return mapper.selectList(wrapper);
    }
}
