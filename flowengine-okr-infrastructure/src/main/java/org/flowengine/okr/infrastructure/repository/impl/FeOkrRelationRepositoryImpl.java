package org.flowengine.okr.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.okr.domain.entity.FeOkrRelation;
import org.flowengine.okr.domain.repository.FeOkrRelationRepository;
import org.flowengine.okr.infrastructure.mapper.FeOkrRelationMapper;
import org.flowengine.okr.infrastructure.persistence.FeOkrRelationPO;
import org.flowengine.okr.infrastructure.persistence.converter.FeOkrRelationConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * OKR 通用关联仓储实现。
 * 20261110-chenweihua：读一律带 del_flag='0'，删除走软删，与模块内其它仓储实现同构。
 */
@RequiredArgsConstructor
@Repository
public class FeOkrRelationRepositoryImpl implements FeOkrRelationRepository {

    private final FeOkrRelationMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public FeOkrRelation selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeOkrRelationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrRelationPO::getId, id)
                .eq(FeOkrRelationPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeOkrRelationConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeOkrRelation> selectBySource(String sourceType, Long sourceId) {
        if (sourceId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrRelationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrRelationPO::getSourceType, sourceType)
                .eq(FeOkrRelationPO::getSourceId, sourceId)
                .eq(FeOkrRelationPO::getDelFlag, NOT_DELETED)
                // 新关联排前面，与前端「刚加的条目应在第一眼可见」的直觉一致；
                // create_time 同秒并列时按雪花 id 倒序兜底，保证分页/重复渲染的顺序稳定
                .orderByDesc(FeOkrRelationPO::getCreateTime)
                .orderByDesc(FeOkrRelationPO::getId);
        return mapper.selectList(wrapper).stream().map(FeOkrRelationConverter::toDomain).toList();
    }

    @Override
    public boolean existsByPair(String sourceType, Long sourceId, String targetType, Long targetId) {
        if (sourceId == null || targetId == null) {
            return false;
        }
        LambdaQueryWrapper<FeOkrRelationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrRelationPO::getSourceType, sourceType)
                .eq(FeOkrRelationPO::getSourceId, sourceId)
                .eq(FeOkrRelationPO::getTargetType, targetType)
                .eq(FeOkrRelationPO::getTargetId, targetId)
                .eq(FeOkrRelationPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper) != null;
    }

    @Override
    public Long insert(FeOkrRelation relation) {
        FeOkrRelationPO po = FeOkrRelationConverter.toPO(relation);
        mapper.insert(po);
        // 回填雪花主键：调用方（应用服务）要把 id 返给前端做后续删除，不回填就只能再查一次
        relation.setId(po.getId());
        return po.getId();
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeOkrRelationPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeOkrRelationPO::getId, id)
                .eq(FeOkrRelationPO::getDelFlag, NOT_DELETED)
                .set(FeOkrRelationPO::getDelFlag, DELETED)
                .set(FeOkrRelationPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
