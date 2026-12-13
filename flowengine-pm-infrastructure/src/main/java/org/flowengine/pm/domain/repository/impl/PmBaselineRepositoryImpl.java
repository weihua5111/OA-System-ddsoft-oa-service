package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmBaselineMapper;
import org.flowengine.pm.domain.model.entity.PmBaseline;
import org.flowengine.infrastructure.pm.persistence.PmBaselinePO;
import org.flowengine.infrastructure.pm.persistence.converter.PmBaselineConverter;
import org.flowengine.pm.domain.repository.PmBaselineRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_baseline 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmBaselineRepositoryImpl implements PmBaselineRepository {

    private final PmBaselineMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmBaseline selectById(Long id) {
        LambdaQueryWrapper<PmBaselinePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmBaselinePO::getId, id);
        wrapper.eq(PmBaselinePO::getDelFlag, NOT_DELETED);
        return PmBaselineConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmBaseline> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmBaselinePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmBaselinePO::getId, ids);
        wrapper.eq(PmBaselinePO::getDelFlag, NOT_DELETED);
        return PmBaselineConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmBaseline> selectByProjectIdOrderVersionNoDesc(Long projectId) {
        LambdaQueryWrapper<PmBaselinePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmBaselinePO::getProjectId, projectId);
        wrapper.orderByDesc(PmBaselinePO::getVersionNo);
        wrapper.eq(PmBaselinePO::getDelFlag, NOT_DELETED);
        return PmBaselineConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public PmBaseline selectLatestByProjectId(Long projectId) {
        LambdaQueryWrapper<PmBaselinePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmBaselinePO::getProjectId, projectId).orderByDesc(PmBaselinePO::getVersionNo).last("LIMIT 1");
        wrapper.eq(PmBaselinePO::getDelFlag, NOT_DELETED);
        List<PmBaselinePO> rows = mapper.selectList(wrapper);
        return rows.isEmpty() ? null : PmBaselineConverter.toDomain(rows.get(0));
    }

    @Override
    public int insert(PmBaseline entity) {
        PmBaselinePO po = PmBaselineConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(PmBaseline patch) {
        LambdaUpdateWrapper<PmBaselinePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmBaselinePO::getId, patch.getId());
        wrapper.eq(PmBaselinePO::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getProjectId() != null, PmBaselinePO::getProjectId, patch.getProjectId())
               .set(patch.getVersionNo() != null, PmBaselinePO::getVersionNo, patch.getVersionNo())
               .set(patch.getName() != null, PmBaselinePO::getName, patch.getName())
               .set(patch.getChangeId() != null, PmBaselinePO::getChangeId, patch.getChangeId())
               .set(patch.getFrozenId() != null, PmBaselinePO::getFrozenId, patch.getFrozenId())
               .set(patch.getFrozenName() != null, PmBaselinePO::getFrozenName, patch.getFrozenName())
               .set(patch.getFrozenAt() != null, PmBaselinePO::getFrozenAt, patch.getFrozenAt())
               .set(patch.getRemark() != null, PmBaselinePO::getRemark, patch.getRemark())
               .set(PmBaselinePO::getUpdateBy, patch.getUpdateBy())
               .set(PmBaselinePO::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmBaselinePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmBaselinePO::getId, ids)
               .eq(PmBaselinePO::getDelFlag, NOT_DELETED)
               .set(PmBaselinePO::getDelFlag, DELETED)
               .set(PmBaselinePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmBaseline> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmBaselinePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmBaselinePO::getProjectId, projectId);
        wrapper.eq(PmBaselinePO::getDelFlag, NOT_DELETED);
        return PmBaselineConverter.toDomainList(mapper.selectList(wrapper));
    }
}
