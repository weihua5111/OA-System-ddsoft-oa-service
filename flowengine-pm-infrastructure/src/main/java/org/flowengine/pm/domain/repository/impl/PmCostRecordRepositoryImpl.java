package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmCostRecordMapper;
import org.flowengine.pm.domain.model.entity.PmCostRecord;
import org.flowengine.pm.domain.repository.PmCostRecordRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_cost_record 仓储实现（20261127-chenweihua：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmCostRecordRepositoryImpl implements PmCostRecordRepository {

    private final PmCostRecordMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmCostRecord selectById(Long id) {
        LambdaQueryWrapper<PmCostRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmCostRecord::getId, id);
        wrapper.eq(PmCostRecord::getDelFlag, NOT_DELETED);
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<PmCostRecord> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmCostRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmCostRecord::getId, ids);
        wrapper.eq(PmCostRecord::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<PmCostRecord> selectList(LambdaQueryWrapper<PmCostRecord> wrapper) {
        wrapper.eq(PmCostRecord::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<PmCostRecord> selectPage(IPage<PmCostRecord> page, LambdaQueryWrapper<PmCostRecord> wrapper) {
        wrapper.eq(PmCostRecord::getDelFlag, NOT_DELETED);
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public long selectCount(LambdaQueryWrapper<PmCostRecord> wrapper) {
        wrapper.eq(PmCostRecord::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmCostRecord entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateById(PmCostRecord patch) {
        LambdaUpdateWrapper<PmCostRecord> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmCostRecord::getId, patch.getId());
        wrapper.eq(PmCostRecord::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getProjectId() != null, PmCostRecord::getProjectId, patch.getProjectId())
               .set(patch.getCostDate() != null, PmCostRecord::getCostDate, patch.getCostDate())
               .set(patch.getSubject() != null, PmCostRecord::getSubject, patch.getSubject())
               .set(patch.getAmount() != null, PmCostRecord::getAmount, patch.getAmount())
               .set(patch.getVoucherOssId() != null, PmCostRecord::getVoucherOssId, patch.getVoucherOssId())
               .set(patch.getRemark() != null, PmCostRecord::getRemark, patch.getRemark())
               .set(patch.getSource() != null, PmCostRecord::getSource, patch.getSource())
               .set(patch.getSourceId() != null, PmCostRecord::getSourceId, patch.getSourceId())
               .set(PmCostRecord::getUpdateBy, patch.getUpdateBy())
               .set(PmCostRecord::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmCostRecord> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmCostRecord::getId, ids)
               .eq(PmCostRecord::getDelFlag, NOT_DELETED)
               .set(PmCostRecord::getDelFlag, DELETED)
               .set(PmCostRecord::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmCostRecord> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmCostRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmCostRecord::getProjectId, projectId);
        wrapper.eq(PmCostRecord::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper);
    }
}
