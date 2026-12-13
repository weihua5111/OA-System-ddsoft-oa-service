package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.pm.mapper.PmChangeMapper;
import org.flowengine.infrastructure.pm.persistence.PmChangePO;
import org.flowengine.infrastructure.pm.persistence.converter.PmChangeConverter;
import org.flowengine.pm.domain.model.entity.PmChange;
import org.flowengine.pm.domain.repository.PmChangeRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/** pm_change 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE；M4 pm P3：查询拼装自应用层逐字下沉） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmChangeRepositoryImpl implements PmChangeRepository {

    private final PmChangeMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmChange selectById(Long id) {
        LambdaQueryWrapper<PmChangePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmChangePO::getId, id);
        wrapper.eq(PmChangePO::getDelFlag, NOT_DELETED);
        return PmChangeConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmChange> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmChangePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmChangePO::getId, ids);
        wrapper.eq(PmChangePO::getDelFlag, NOT_DELETED);
        return PmChangeConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public PageResult<PmChange> selectPageByProject(int pageNum, int pageSize, Long projectId, String status) {
        LambdaQueryWrapper<PmChangePO> wrapper = new LambdaQueryWrapper<>();
        // 列表排除 description/reason 大字段，详情再取全文（列集与原应用层拼装逐字一致）
        wrapper.select(PmChangePO::getId, PmChangePO::getProjectId, PmChangePO::getChangeCode, PmChangePO::getTitle,
                PmChangePO::getSource, PmChangePO::getImpactScope, PmChangePO::getImpactDays, PmChangePO::getImpactCost,
                PmChangePO::getImpactResource, PmChangePO::getImpactRisk, PmChangePO::getStatus,
                PmChangePO::getDecidedId, PmChangePO::getDecidedName, PmChangePO::getDecidedAt,
                PmChangePO::getImplementTaskId, PmChangePO::getBaselineId, PmChangePO::getVersion,
                PmChangePO::getCreateTime);
        wrapper.eq(PmChangePO::getProjectId, projectId);
        wrapper.eq(StringUtils.isNotBlank(status), PmChangePO::getStatus, status);
        wrapper.orderByDesc(PmChangePO::getCreateTime);
        wrapper.eq(PmChangePO::getDelFlag, NOT_DELETED);
        Page<PmChangePO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(PmChangeConverter.toDomainList(page.getRecords()), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<PmChange> selectPendingTop(int limit, Collection<Long> projectIds) {
        if (projectIds != null && projectIds.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmChangePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmChangePO::getStatus, "pending").orderByDesc(PmChangePO::getCreateTime)
               .last("LIMIT " + limit);
        if (projectIds != null) {
            wrapper.in(PmChangePO::getProjectId, projectIds);
        }
        wrapper.eq(PmChangePO::getDelFlag, NOT_DELETED);
        return PmChangeConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public int insert(PmChange entity) {
        PmChangePO po = PmChangeConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateWithVersion(PmChange patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmChangePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmChangePO::getId, patch.getId());
        wrapper.eq(PmChangePO::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(PmChangePO::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProjectId() != null, PmChangePO::getProjectId, patch.getProjectId())
               .set(patch.getChangeCode() != null, PmChangePO::getChangeCode, patch.getChangeCode())
               .set(patch.getTitle() != null, PmChangePO::getTitle, patch.getTitle())
               .set(patch.getSource() != null, PmChangePO::getSource, patch.getSource())
               .set(patch.getDescription() != null, PmChangePO::getDescription, patch.getDescription())
               .set(patch.getReason() != null, PmChangePO::getReason, patch.getReason())
               .set(patch.getImpactScope() != null, PmChangePO::getImpactScope, patch.getImpactScope())
               .set(patch.getImpactDays() != null, PmChangePO::getImpactDays, patch.getImpactDays())
               .set(patch.getImpactCost() != null, PmChangePO::getImpactCost, patch.getImpactCost())
               .set(patch.getImpactResource() != null, PmChangePO::getImpactResource, patch.getImpactResource())
               .set(patch.getImpactRisk() != null, PmChangePO::getImpactRisk, patch.getImpactRisk())
               .set(patch.getStatus() != null, PmChangePO::getStatus, patch.getStatus())
               .set(patch.getDecidedId() != null, PmChangePO::getDecidedId, patch.getDecidedId())
               .set(patch.getDecidedName() != null, PmChangePO::getDecidedName, patch.getDecidedName())
               .set(patch.getDecidedAt() != null, PmChangePO::getDecidedAt, patch.getDecidedAt())
               .set(patch.getDecisionNote() != null, PmChangePO::getDecisionNote, patch.getDecisionNote())
               .set(patch.getImplementTaskId() != null, PmChangePO::getImplementTaskId, patch.getImplementTaskId())
               .set(patch.getBaselineId() != null, PmChangePO::getBaselineId, patch.getBaselineId())
               .set(PmChangePO::getUpdateBy, patch.getUpdateBy())
               .set(PmChangePO::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmChangePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmChangePO::getId, ids)
               .eq(PmChangePO::getDelFlag, NOT_DELETED)
               .set(PmChangePO::getDelFlag, DELETED)
               .set(PmChangePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmChange> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmChangePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmChangePO::getProjectId, projectId);
        wrapper.eq(PmChangePO::getDelFlag, NOT_DELETED);
        return PmChangeConverter.toDomainList(mapper.selectList(wrapper));
    }
}
