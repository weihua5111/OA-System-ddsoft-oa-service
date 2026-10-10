package org.flowengine.okr.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.okr.domain.entity.FeOkrTaskLink;
import org.flowengine.okr.domain.repository.FeOkrTaskLinkRepository;
import org.flowengine.okr.infrastructure.mapper.FeOkrTaskLinkMapper;
import org.flowengine.okr.infrastructure.persistence.FeOkrTaskLinkPO;
import org.flowengine.okr.infrastructure.persistence.converter.FeOkrTaskLinkConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 任务关联仓储实现。
 * 20261010-chenweihua：双向索引（KR→任务、任务→KR）都已建，两个方向的查询都走索引。
 * 解绑用逻辑删（del_flag），配合库上唯一索引含 del_flag 条件，解绑后可重新挂载。
 */
@RequiredArgsConstructor
@Repository
public class FeOkrTaskLinkRepositoryImpl implements FeOkrTaskLinkRepository {

    private final FeOkrTaskLinkMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public FeOkrTaskLink selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeOkrTaskLinkPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrTaskLinkPO::getId, id)
                .eq(FeOkrTaskLinkPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeOkrTaskLinkConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeOkrTaskLink> selectByKeyResultId(Long keyResultId) {
        if (keyResultId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrTaskLinkPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrTaskLinkPO::getKeyResultId, keyResultId)
                .eq(FeOkrTaskLinkPO::getDelFlag, NOT_DELETED)
                .orderByAsc(FeOkrTaskLinkPO::getSortOrder)
                .orderByAsc(FeOkrTaskLinkPO::getId);
        return mapper.selectList(wrapper).stream().map(FeOkrTaskLinkConverter::toDomain).toList();
    }

    @Override
    public List<FeOkrTaskLink> selectByKeyResultIds(Collection<Long> keyResultIds) {
        if (keyResultIds == null || keyResultIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrTaskLinkPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeOkrTaskLinkPO::getKeyResultId, keyResultIds)
                .eq(FeOkrTaskLinkPO::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper).stream().map(FeOkrTaskLinkConverter::toDomain).toList();
    }

    @Override
    public List<FeOkrTaskLink> selectByTaskId(Long taskId) {
        if (taskId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrTaskLinkPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrTaskLinkPO::getTaskId, taskId)
                .eq(FeOkrTaskLinkPO::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper).stream().map(FeOkrTaskLinkConverter::toDomain).toList();
    }

    @Override
    public List<FeOkrTaskLink> selectByCycleId(Long cycleId) {
        if (cycleId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrTaskLinkPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrTaskLinkPO::getCycleId, cycleId)
                .eq(FeOkrTaskLinkPO::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper).stream().map(FeOkrTaskLinkConverter::toDomain).toList();
    }

    @Override
    public FeOkrTaskLink selectByKrAndTask(Long keyResultId, Long taskId) {
        if (keyResultId == null || taskId == null) {
            return null;
        }
        LambdaQueryWrapper<FeOkrTaskLinkPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrTaskLinkPO::getKeyResultId, keyResultId)
                .eq(FeOkrTaskLinkPO::getTaskId, taskId)
                .eq(FeOkrTaskLinkPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeOkrTaskLinkConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FeOkrTaskLink link) {
        FeOkrTaskLinkPO po = FeOkrTaskLinkConverter.toPO(link);
        mapper.insert(po);
        link.setId(po.getId());
        return link.getId();
    }

    @Override
    public int update(FeOkrTaskLink link) {
        return mapper.updateById(FeOkrTaskLinkConverter.toPO(link));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeOkrTaskLinkPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeOkrTaskLinkPO::getId, id)
                .eq(FeOkrTaskLinkPO::getDelFlag, NOT_DELETED)
                .set(FeOkrTaskLinkPO::getDelFlag, DELETED)
                .set(FeOkrTaskLinkPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByKrAndTask(Long keyResultId, Long taskId) {
        if (keyResultId == null || taskId == null) {
            return 0;
        }
        LambdaUpdateWrapper<FeOkrTaskLinkPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeOkrTaskLinkPO::getKeyResultId, keyResultId)
                .eq(FeOkrTaskLinkPO::getTaskId, taskId)
                .eq(FeOkrTaskLinkPO::getDelFlag, NOT_DELETED)
                .set(FeOkrTaskLinkPO::getDelFlag, DELETED)
                .set(FeOkrTaskLinkPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
