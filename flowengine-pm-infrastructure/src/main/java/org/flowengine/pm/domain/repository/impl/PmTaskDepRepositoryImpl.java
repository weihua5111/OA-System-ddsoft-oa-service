package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmTaskDepMapper;
import org.flowengine.infrastructure.pm.persistence.PmTaskDepPO;
import org.flowengine.infrastructure.pm.persistence.converter.PmTaskDepConverter;
import org.flowengine.pm.domain.model.entity.PmTaskDep;
import org.flowengine.pm.domain.repository.PmTaskDepRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_task_dep 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE。M4 pm P1：Mapper 挂钩 PO，域实体经转换器出入）。 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmTaskDepRepositoryImpl implements PmTaskDepRepository {

    private final PmTaskDepMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmTaskDep selectById(Long id) {
        LambdaQueryWrapper<PmTaskDepPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmTaskDepPO::getId, id);
        wrapper.eq(PmTaskDepPO::getDelFlag, NOT_DELETED);
        return PmTaskDepConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmTaskDep> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmTaskDepPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmTaskDepPO::getId, ids);
        wrapper.eq(PmTaskDepPO::getDelFlag, NOT_DELETED);
        return PmTaskDepConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmTaskDep> selectByPredIdOrSuccId(Long taskId) {
        LambdaQueryWrapper<PmTaskDepPO> wrapper = new LambdaQueryWrapper<>();
        // 拼装顺序保持纯化前原样：eq(pred).or().eq(succ) 之后追加 del_flag 等值，
        // SQL 语义为 pred = ? OR (succ = ? AND del_flag = ?)——口径逐字保留，不在此批修语义。
        wrapper.eq(PmTaskDepPO::getPredId, taskId).or().eq(PmTaskDepPO::getSuccId, taskId);
        wrapper.eq(PmTaskDepPO::getDelFlag, NOT_DELETED);
        return PmTaskDepConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public long countByPredIdAndSuccId(Long predId, Long succId) {
        LambdaQueryWrapper<PmTaskDepPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmTaskDepPO::getPredId, predId).eq(PmTaskDepPO::getSuccId, succId);
        wrapper.eq(PmTaskDepPO::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmTaskDep entity) {
        PmTaskDepPO po = PmTaskDepConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(PmTaskDep patch) {
        LambdaUpdateWrapper<PmTaskDepPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmTaskDepPO::getId, patch.getId());
        wrapper.eq(PmTaskDepPO::getDelFlag, NOT_DELETED);
        wrapper
               .set(patch.getProjectId() != null, PmTaskDepPO::getProjectId, patch.getProjectId())
               .set(patch.getPredId() != null, PmTaskDepPO::getPredId, patch.getPredId())
               .set(patch.getSuccId() != null, PmTaskDepPO::getSuccId, patch.getSuccId())
               .set(patch.getDepType() != null, PmTaskDepPO::getDepType, patch.getDepType())
               .set(patch.getLagDays() != null, PmTaskDepPO::getLagDays, patch.getLagDays())
               .set(PmTaskDepPO::getUpdateBy, patch.getUpdateBy())
               .set(PmTaskDepPO::getUpdateTime, patch.getUpdateTime());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmTaskDepPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmTaskDepPO::getId, ids)
               .eq(PmTaskDepPO::getDelFlag, NOT_DELETED)
               .set(PmTaskDepPO::getDelFlag, DELETED)
               .set(PmTaskDepPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmTaskDep> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmTaskDepPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmTaskDepPO::getProjectId, projectId);
        wrapper.eq(PmTaskDepPO::getDelFlag, NOT_DELETED);
        return PmTaskDepConverter.toDomainList(mapper.selectList(wrapper));
    }
}
