package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.pm.mapper.PmCostRecordMapper;
import org.flowengine.infrastructure.pm.persistence.PmCostRecordPO;
import org.flowengine.infrastructure.pm.persistence.converter.PmCostRecordConverter;
import org.flowengine.pm.domain.model.entity.PmCostRecord;
import org.flowengine.pm.domain.repository.PmCostRecordRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/** pm_cost_record 仓储实现（：照 avue 模板，del_flag 显式过滤；M4 pm P3：查询拼装自应用层逐字下沉） */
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
        wrapper.eq(PmCostRecordPO::getId, id);
        wrapper.eq(PmCostRecordPO::getDelFlag, NOT_DELETED);
        return PmCostRecordConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmCostRecord> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmCostRecordPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmCostRecordPO::getId, ids);
        wrapper.eq(PmCostRecordPO::getDelFlag, NOT_DELETED);
        return PmCostRecordConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public PageResult<PmCostRecord> selectPageByProject(int pageNum, int pageSize, Long projectId) {
        LambdaQueryWrapper<PmCostRecordPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmCostRecordPO::getProjectId, projectId);
        wrapper.orderByDesc(PmCostRecordPO::getCostDate).orderByDesc(PmCostRecordPO::getCreateTime);
        wrapper.eq(PmCostRecordPO::getDelFlag, NOT_DELETED);
        Page<PmCostRecordPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(PmCostRecordConverter.toDomainList(page.getRecords()), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<PmCostRecord> selectSubjectAmountsByProjectId(Long projectId) {
        // AC 只取金额与科目两列，含红冲负数
        LambdaQueryWrapper<PmCostRecordPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(PmCostRecordPO::getSubject, PmCostRecordPO::getAmount);
        wrapper.eq(PmCostRecordPO::getProjectId, projectId);
        wrapper.eq(PmCostRecordPO::getDelFlag, NOT_DELETED);
        return PmCostRecordConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmCostRecord> selectProjectAmountsByProjectIds(Collection<Long> projectIds) {
        if (projectIds == null || projectIds.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmCostRecordPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(PmCostRecordPO::getProjectId, PmCostRecordPO::getAmount);
        wrapper.in(PmCostRecordPO::getProjectId, projectIds);
        wrapper.eq(PmCostRecordPO::getDelFlag, NOT_DELETED);
        return PmCostRecordConverter.toDomainList(mapper.selectList(wrapper));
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
        wrapper.eq(PmCostRecordPO::getId, patch.getId());
        wrapper.eq(PmCostRecordPO::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getProjectId() != null, PmCostRecordPO::getProjectId, patch.getProjectId())
               .set(patch.getCostDate() != null, PmCostRecordPO::getCostDate, patch.getCostDate())
               .set(patch.getSubject() != null, PmCostRecordPO::getSubject, patch.getSubject())
               .set(patch.getAmount() != null, PmCostRecordPO::getAmount, patch.getAmount())
               .set(patch.getVoucherOssId() != null, PmCostRecordPO::getVoucherOssId, patch.getVoucherOssId())
               .set(patch.getRemark() != null, PmCostRecordPO::getRemark, patch.getRemark())
               .set(patch.getSource() != null, PmCostRecordPO::getSource, patch.getSource())
               .set(patch.getSourceId() != null, PmCostRecordPO::getSourceId, patch.getSourceId())
               .set(PmCostRecordPO::getUpdateBy, patch.getUpdateBy())
               .set(PmCostRecordPO::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmCostRecordPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmCostRecordPO::getId, ids)
               .eq(PmCostRecordPO::getDelFlag, NOT_DELETED)
               .set(PmCostRecordPO::getDelFlag, DELETED)
               .set(PmCostRecordPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmCostRecord> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmCostRecordPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmCostRecordPO::getProjectId, projectId);
        wrapper.eq(PmCostRecordPO::getDelFlag, NOT_DELETED);
        return PmCostRecordConverter.toDomainList(mapper.selectList(wrapper));
    }
}
