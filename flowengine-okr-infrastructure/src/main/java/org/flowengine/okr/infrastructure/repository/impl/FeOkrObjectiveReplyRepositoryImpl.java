package org.flowengine.okr.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.okr.domain.entity.FeOkrObjectiveReply;
import org.flowengine.okr.domain.repository.FeOkrObjectiveReplyRepository;
import org.flowengine.okr.infrastructure.mapper.FeOkrObjectiveReplyMapper;
import org.flowengine.okr.infrastructure.persistence.FeOkrObjectiveReplyPO;
import org.flowengine.okr.infrastructure.persistence.converter.FeOkrObjectiveReplyConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20261107-chenweihua
 * 目标回复仓储实现。回复按时间倒序展示，逻辑删除保留审计痕迹。
 */
@RequiredArgsConstructor
@Repository
public class FeOkrObjectiveReplyRepositoryImpl implements FeOkrObjectiveReplyRepository {

    private final FeOkrObjectiveReplyMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public FeOkrObjectiveReply selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeOkrObjectiveReplyPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrObjectiveReplyPO::getId, id)
                .eq(FeOkrObjectiveReplyPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeOkrObjectiveReplyConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeOkrObjectiveReply> selectByObjectiveId(Long objectiveId) {
        if (objectiveId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrObjectiveReplyPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrObjectiveReplyPO::getObjectiveId, objectiveId)
                .eq(FeOkrObjectiveReplyPO::getDelFlag, NOT_DELETED)
                .orderByDesc(FeOkrObjectiveReplyPO::getCreateTime)
                .orderByDesc(FeOkrObjectiveReplyPO::getId);
        return mapper.selectList(wrapper).stream().map(FeOkrObjectiveReplyConverter::toDomain).toList();
    }

    @Override
    public Long insert(FeOkrObjectiveReply reply) {
        FeOkrObjectiveReplyPO po = FeOkrObjectiveReplyConverter.toPO(reply);
        mapper.insert(po);
        reply.setId(po.getId());
        return reply.getId();
    }

    @Override
    public int deleteById(Long id) {
        if (id == null) {
            return 0;
        }
        LambdaUpdateWrapper<FeOkrObjectiveReplyPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeOkrObjectiveReplyPO::getId, id)
                .eq(FeOkrObjectiveReplyPO::getDelFlag, NOT_DELETED)
                .set(FeOkrObjectiveReplyPO::getDelFlag, DELETED)
                .set(FeOkrObjectiveReplyPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByObjectiveId(Long objectiveId) {
        if (objectiveId == null) {
            return 0;
        }
        LambdaUpdateWrapper<FeOkrObjectiveReplyPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeOkrObjectiveReplyPO::getObjectiveId, objectiveId)
                .eq(FeOkrObjectiveReplyPO::getDelFlag, NOT_DELETED)
                .set(FeOkrObjectiveReplyPO::getDelFlag, DELETED)
                .set(FeOkrObjectiveReplyPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
