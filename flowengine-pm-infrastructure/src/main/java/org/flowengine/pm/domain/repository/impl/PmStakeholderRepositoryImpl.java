package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmStakeholderMapper;
import org.flowengine.infrastructure.pm.persistence.PmStakeholderPO;
import org.flowengine.infrastructure.pm.persistence.converter.PmStakeholderConverter;
import org.flowengine.pm.domain.model.entity.PmStakeholder;
import org.flowengine.pm.domain.repository.PmStakeholderRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_stakeholder 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE。M4 pm P1：Mapper 挂钩 PO，域实体经转换器出入）。 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmStakeholderRepositoryImpl implements PmStakeholderRepository {

    private final PmStakeholderMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmStakeholder selectById(Long id) {
        LambdaQueryWrapper<PmStakeholderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmStakeholderPO::getId, id);
        wrapper.eq(PmStakeholderPO::getDelFlag, NOT_DELETED);
        return PmStakeholderConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmStakeholder> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmStakeholderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmStakeholderPO::getId, ids);
        wrapper.eq(PmStakeholderPO::getDelFlag, NOT_DELETED);
        return PmStakeholderConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmStakeholder> selectByProjectIdOrderByInfluenceDesc(Long projectId) {
        LambdaQueryWrapper<PmStakeholderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmStakeholderPO::getProjectId, projectId)
                .orderByDesc(PmStakeholderPO::getInfluence).orderByDesc(PmStakeholderPO::getInterest);
        wrapper.eq(PmStakeholderPO::getDelFlag, NOT_DELETED);
        return PmStakeholderConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public int insert(PmStakeholder entity) {
        PmStakeholderPO po = PmStakeholderConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(PmStakeholder patch) {
        LambdaUpdateWrapper<PmStakeholderPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmStakeholderPO::getId, patch.getId());
        wrapper.eq(PmStakeholderPO::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getProjectId() != null, PmStakeholderPO::getProjectId, patch.getProjectId())
               .set(patch.getName() != null, PmStakeholderPO::getName, patch.getName())
               .set(patch.getDept() != null, PmStakeholderPO::getDept, patch.getDept())
               .set(patch.getRole() != null, PmStakeholderPO::getRole, patch.getRole())
               .set(patch.getInfluence() != null, PmStakeholderPO::getInfluence, patch.getInfluence())
               .set(patch.getInterest() != null, PmStakeholderPO::getInterest, patch.getInterest())
               .set(patch.getStrategy() != null, PmStakeholderPO::getStrategy, patch.getStrategy())
               .set(patch.getExpectation() != null, PmStakeholderPO::getExpectation, patch.getExpectation())
               .set(patch.getUserId() != null, PmStakeholderPO::getUserId, patch.getUserId())
               .set(PmStakeholderPO::getUpdateBy, patch.getUpdateBy())
               .set(PmStakeholderPO::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmStakeholderPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmStakeholderPO::getId, ids)
               .eq(PmStakeholderPO::getDelFlag, NOT_DELETED)
               .set(PmStakeholderPO::getDelFlag, DELETED)
               .set(PmStakeholderPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmStakeholder> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmStakeholderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmStakeholderPO::getProjectId, projectId);
        wrapper.eq(PmStakeholderPO::getDelFlag, NOT_DELETED);
        return PmStakeholderConverter.toDomainList(mapper.selectList(wrapper));
    }
}
