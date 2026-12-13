package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.pm.mapper.PmRiskMapper;
import org.flowengine.infrastructure.pm.persistence.PmRiskPO;
import org.flowengine.infrastructure.pm.persistence.converter.PmRiskConverter;
import org.flowengine.pm.domain.model.entity.PmRisk;
import org.flowengine.pm.domain.repository.PmRiskRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/** pm_risk 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE；M4 pm P3：查询拼装自应用层逐字下沉） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmRiskRepositoryImpl implements PmRiskRepository {

    private final PmRiskMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmRisk selectById(Long id) {
        LambdaQueryWrapper<PmRiskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmRiskPO::getId, id);
        wrapper.eq(PmRiskPO::getDelFlag, NOT_DELETED);
        return PmRiskConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmRisk> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmRiskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmRiskPO::getId, ids);
        wrapper.eq(PmRiskPO::getDelFlag, NOT_DELETED);
        return PmRiskConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public PageResult<PmRisk> selectPageByProject(int pageNum, int pageSize, Long projectId, String status, String level) {
        LambdaQueryWrapper<PmRiskPO> wrapper = new LambdaQueryWrapper<>();
        // 风险无 title 列，description 即列表主展示字段，保留；排除触发条件长文本（列集逐字一致）
        wrapper.select(PmRiskPO::getId, PmRiskPO::getProjectId, PmRiskPO::getRiskCode, PmRiskPO::getDescription,
                PmRiskPO::getCategory, PmRiskPO::getProbability, PmRiskPO::getImpact, PmRiskPO::getScore,
                PmRiskPO::getLevel, PmRiskPO::getStrategy, PmRiskPO::getOwnerId, PmRiskPO::getOwnerName,
                PmRiskPO::getResponseTaskId, PmRiskPO::getStatus, PmRiskPO::getIssueId, PmRiskPO::getVersion,
                PmRiskPO::getCreateTime);
        wrapper.eq(PmRiskPO::getProjectId, projectId);
        wrapper.eq(StringUtils.isNotBlank(status), PmRiskPO::getStatus, status);
        wrapper.eq(StringUtils.isNotBlank(level), PmRiskPO::getLevel, level);
        wrapper.orderByDesc(PmRiskPO::getCreateTime);
        wrapper.eq(PmRiskPO::getDelFlag, NOT_DELETED);
        Page<PmRiskPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(PmRiskConverter.toDomainList(page.getRecords()), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<PmRisk> selectListByProject(Long projectId, String status, String level) {
        LambdaQueryWrapper<PmRiskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmRiskPO::getProjectId, projectId);
        wrapper.eq(StringUtils.isNotBlank(status), PmRiskPO::getStatus, status);
        wrapper.eq(StringUtils.isNotBlank(level), PmRiskPO::getLevel, level);
        wrapper.orderByDesc(PmRiskPO::getCreateTime);
        wrapper.eq(PmRiskPO::getDelFlag, NOT_DELETED);
        return PmRiskConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmRisk> selectTopRed(int limit) {
        LambdaQueryWrapper<PmRiskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(PmRiskPO::getId, PmRiskPO::getProjectId, PmRiskPO::getRiskCode, PmRiskPO::getDescription,
                PmRiskPO::getLevel, PmRiskPO::getScore, PmRiskPO::getStatus, PmRiskPO::getOwnerName,
                PmRiskPO::getCreateTime);
        wrapper.eq(PmRiskPO::getLevel, "red").eq(PmRiskPO::getStatus, "open")
               .orderByDesc(PmRiskPO::getScore).orderByDesc(PmRiskPO::getCreateTime)
               .last("LIMIT " + limit);
        wrapper.eq(PmRiskPO::getDelFlag, NOT_DELETED);
        return PmRiskConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmRisk> selectCreatedBetweenByProject(Long projectId, LocalDateTime from, LocalDateTime to) {
        LambdaQueryWrapper<PmRiskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmRiskPO::getProjectId, projectId).ge(PmRiskPO::getCreateTime, from).lt(PmRiskPO::getCreateTime, to);
        wrapper.eq(PmRiskPO::getDelFlag, NOT_DELETED);
        return PmRiskConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public long countOpenByProject(Long projectId) {
        LambdaQueryWrapper<PmRiskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmRiskPO::getProjectId, projectId).eq(PmRiskPO::getStatus, "open");
        wrapper.eq(PmRiskPO::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public List<PmRisk> searchTopByProjectIds(Collection<Long> projectIds, String keyword, int limit) {
        if (projectIds == null || projectIds.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmRiskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(PmRiskPO::getId, PmRiskPO::getProjectId, PmRiskPO::getRiskCode, PmRiskPO::getDescription,
                PmRiskPO::getLevel, PmRiskPO::getStatus, PmRiskPO::getUpdateTime);
        wrapper.in(PmRiskPO::getProjectId, projectIds);
        wrapper.like(PmRiskPO::getDescription, keyword);
        wrapper.orderByDesc(PmRiskPO::getUpdateTime);
        wrapper.eq(PmRiskPO::getDelFlag, NOT_DELETED);
        // 与原口径一致：Page(1, limit, false) 不查 count
        Page<PmRiskPO> page = mapper.selectPage(new Page<>(1, limit, false), wrapper);
        return PmRiskConverter.toDomainList(page.getRecords());
    }

    @Override
    public long countByProjectIdsLikeDescription(Collection<Long> projectIds, String keyword) {
        if (projectIds == null || projectIds.isEmpty()) {
            return 0L;
        }
        LambdaQueryWrapper<PmRiskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmRiskPO::getProjectId, projectIds).like(PmRiskPO::getDescription, keyword);
        wrapper.eq(PmRiskPO::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmRisk entity) {
        PmRiskPO po = PmRiskConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateWithVersion(PmRisk patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmRiskPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmRiskPO::getId, patch.getId());
        wrapper.eq(PmRiskPO::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(PmRiskPO::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProjectId() != null, PmRiskPO::getProjectId, patch.getProjectId())
               .set(patch.getRiskCode() != null, PmRiskPO::getRiskCode, patch.getRiskCode())
               .set(patch.getDescription() != null, PmRiskPO::getDescription, patch.getDescription())
               .set(patch.getCategory() != null, PmRiskPO::getCategory, patch.getCategory())
               .set(patch.getProbability() != null, PmRiskPO::getProbability, patch.getProbability())
               .set(patch.getImpact() != null, PmRiskPO::getImpact, patch.getImpact())
               .set(patch.getScore() != null, PmRiskPO::getScore, patch.getScore())
               .set(patch.getLevel() != null, PmRiskPO::getLevel, patch.getLevel())
               .set(patch.getStrategy() != null, PmRiskPO::getStrategy, patch.getStrategy())
               .set(patch.getOwnerId() != null, PmRiskPO::getOwnerId, patch.getOwnerId())
               .set(patch.getOwnerName() != null, PmRiskPO::getOwnerName, patch.getOwnerName())
               .set(patch.getTriggerCondition() != null, PmRiskPO::getTriggerCondition, patch.getTriggerCondition())
               .set(patch.getResponseTaskId() != null, PmRiskPO::getResponseTaskId, patch.getResponseTaskId())
               .set(patch.getStatus() != null, PmRiskPO::getStatus, patch.getStatus())
               .set(patch.getIssueId() != null, PmRiskPO::getIssueId, patch.getIssueId())
               .set(PmRiskPO::getUpdateBy, patch.getUpdateBy())
               .set(PmRiskPO::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmRiskPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmRiskPO::getId, ids)
               .eq(PmRiskPO::getDelFlag, NOT_DELETED)
               .set(PmRiskPO::getDelFlag, DELETED)
               .set(PmRiskPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmRisk> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmRiskPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmRiskPO::getProjectId, projectId);
        wrapper.eq(PmRiskPO::getDelFlag, NOT_DELETED);
        return PmRiskConverter.toDomainList(mapper.selectList(wrapper));
    }
}
