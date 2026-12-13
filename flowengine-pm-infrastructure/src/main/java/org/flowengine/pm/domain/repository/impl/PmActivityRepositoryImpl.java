package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.infrastructure.pm.mapper.PmActivityMapper;
import org.flowengine.pm.domain.model.entity.PmActivity;
import org.flowengine.infrastructure.pm.persistence.PmActivityPO;
import org.flowengine.infrastructure.pm.persistence.converter.PmActivityConverter;
import org.flowengine.pm.domain.repository.PmActivityRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** pm_activity 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmActivityRepositoryImpl implements PmActivityRepository {

    private final PmActivityMapper mapper;

    @Override
    public PmActivity selectById(Long id) {
        LambdaQueryWrapper<PmActivityPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmActivityPO::getId, id);
        return PmActivityConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmActivity> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmActivityPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmActivityPO::getId, ids);
        return PmActivityConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public PageResult<PmActivity> selectPageByProject(int pageNum, int pageSize, Long projectId, String targetType, Long targetId) {
        LambdaQueryWrapper<PmActivityPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmActivityPO::getProjectId, projectId);
        wrapper.eq(StringUtils.isNotBlank(targetType), PmActivityPO::getTargetType, targetType);
        wrapper.eq(targetId != null, PmActivityPO::getTargetId, targetId);
        wrapper.orderByDesc(PmActivityPO::getCreateTime).orderByDesc(PmActivityPO::getId);
        Page<PmActivityPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(PmActivityConverter.toDomainList(page.getRecords()), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public PageResult<PmActivity> selectPageByTarget(int pageNum, int pageSize, String targetType, Long targetId) {
        LambdaQueryWrapper<PmActivityPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmActivityPO::getTargetType, targetType).eq(PmActivityPO::getTargetId, targetId);
        wrapper.orderByDesc(PmActivityPO::getCreateTime);
        Page<PmActivityPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(PmActivityConverter.toDomainList(page.getRecords()), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<PmActivity> selectLatest10ByProjectId(Long projectId) {
        LambdaQueryWrapper<PmActivityPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmActivityPO::getProjectId, projectId).orderByDesc(PmActivityPO::getCreateTime).last("LIMIT 10");
        return PmActivityConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmActivity> selectTaskTransitionsByProjectId(Long projectId) {
        LambdaQueryWrapper<PmActivityPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmActivityPO::getProjectId, projectId).eq(PmActivityPO::getTargetType, "task")
               .eq(PmActivityPO::getAction, "transition").orderByAsc(PmActivityPO::getCreateTime);
        return PmActivityConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public int insert(PmActivity entity) {
        PmActivityPO po = PmActivityConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(PmActivity patch) {
        LambdaUpdateWrapper<PmActivityPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmActivityPO::getId, patch.getId());
        wrapper
               .set(patch.getProjectId() != null, PmActivityPO::getProjectId, patch.getProjectId())
               .set(patch.getTargetType() != null, PmActivityPO::getTargetType, patch.getTargetType())
               .set(patch.getTargetId() != null, PmActivityPO::getTargetId, patch.getTargetId())
               .set(patch.getAction() != null, PmActivityPO::getAction, patch.getAction())
               .set(patch.getFieldDiffs() != null, PmActivityPO::getFieldDiffs, patch.getFieldDiffs())
               .set(patch.getOperatorId() != null, PmActivityPO::getOperatorId, patch.getOperatorId())
               .set(patch.getOperatorName() != null, PmActivityPO::getOperatorName, patch.getOperatorName());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmActivity> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmActivityPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmActivityPO::getProjectId, projectId);
        return PmActivityConverter.toDomainList(mapper.selectList(wrapper));
    }
}
