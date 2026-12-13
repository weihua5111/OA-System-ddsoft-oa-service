package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmCostRecordMapper;
import org.flowengine.infrastructure.pm.persistence.PmCostRecordPO;
import org.flowengine.infrastructure.pm.persistence.converter.PmCostRecordConverter;
import org.flowengine.pm.domain.model.entity.PmCostRecord;
import org.flowengine.pm.domain.repository.PmCostRecordRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_cost_record 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmCostRecordRepositoryImpl implements PmCostRecordRepository {

    private final PmCostRecordMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmCostRecord selectById(Long id) {
        LambdaQueryWrapper<PmCostRecordPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(::getId, id);
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return PmCostRecordConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmCostRecord> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmCostRecordPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(::getId, ids);
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return PmCostRecordConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmCostRecord> selectList(LambdaQueryWrapper<PmCostRecordPO> wrapper) {
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return PmCostRecordConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public IPage<PmCostRecord> selectPage(IPage<PmCostRecord> page, LambdaQueryWrapper<PmCostRecordPO> wrapper) {
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmCostRecordPO> wrapper) {
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmCostRecord entity) {
        PmCostRecordPO po = PmCostRecordConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(PmCostRecord patch) {
        LambdaUpdateWrapper<PmCostRecordPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(::getId, patch.getId());
        wrapper.eq(::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getProjectId() != null, ::getProjectId, patch.getProjectId())
               .set(patch.getCostDate() != null, ::getCostDate, patch.getCostDate())
               .set(patch.getSubject() != null, ::getSubject, patch.getSubject())
               .set(patch.getAmount() != null, ::getAmount, patch.getAmount())
               .set(patch.getVoucherOssId() != null, ::getVoucherOssId, patch.getVoucherOssId())
               .set(patch.getRemark() != null, ::getRemark, patch.getRemark())
               .set(patch.getSource() != null, ::getSource, patch.getSource())
               .set(patch.getSourceId() != null, ::getSourceId, patch.getSourceId())
               .set(::getUpdateBy, patch.getUpdateBy())
               .set(::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmCostRecordPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(::getId, ids)
               .eq(::getDelFlag, NOT_DELETED)
               .set(::getDelFlag, DELETED)
               .set(::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmCostRecord> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmCostRecordPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(::getProjectId, projectId);
        wrapper.eq(::getDelFlag, NOT_DELETED);
        return PmCostRecordConverter.toDomainList(mapper.selectList(wrapper));
    }
}
