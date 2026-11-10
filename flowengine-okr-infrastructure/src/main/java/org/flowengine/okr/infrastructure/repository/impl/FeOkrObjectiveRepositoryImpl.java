package org.flowengine.okr.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.okr.domain.enums.ObjectiveVisibilityEnum;
import org.flowengine.okr.domain.repository.FeOkrObjectiveRepository;
import org.flowengine.okr.infrastructure.mapper.FeOkrObjectiveMapper;
import org.flowengine.okr.infrastructure.persistence.FeOkrObjectivePO;
import org.flowengine.okr.infrastructure.persistence.converter.FeOkrObjectiveConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 目标仓储实现。
 * 20261010-chenweihua：selectByCycleId 一次取回整个周期的对齐树 ——
 * 对齐树按父子关系渲染，逐层查询会产生随层级数增长的 N+1，而树本身规模有限（单周期几十到几百）。
 */
@RequiredArgsConstructor
@Repository
public class FeOkrObjectiveRepositoryImpl implements FeOkrObjectiveRepository {

    private final FeOkrObjectiveMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public FeOkrObjective selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeOkrObjectivePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrObjectivePO::getId, id)
                .eq(FeOkrObjectivePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeOkrObjectiveConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeOkrObjective> selectByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrObjectivePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(FeOkrObjectivePO::getId, ids)
                .eq(FeOkrObjectivePO::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper).stream().map(FeOkrObjectiveConverter::toDomain).toList();
    }

    @Override
    public List<FeOkrObjective> selectByCycleId(Long cycleId) {
        if (cycleId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrObjectivePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrObjectivePO::getCycleId, cycleId)
                .eq(FeOkrObjectivePO::getDelFlag, NOT_DELETED)
                .orderByAsc(FeOkrObjectivePO::getLevel)
                .orderByAsc(FeOkrObjectivePO::getSortOrder)
                .orderByAsc(FeOkrObjectivePO::getId);
        return mapper.selectList(wrapper).stream().map(FeOkrObjectiveConverter::toDomain).toList();
    }

    @Override
    public List<FeOkrObjective> selectByCycleAndOwner(Long cycleId, Long ownerId) {
        if (cycleId == null || ownerId == null) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrObjectivePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrObjectivePO::getCycleId, cycleId)
                .eq(FeOkrObjectivePO::getOwnerId, ownerId)
                .eq(FeOkrObjectivePO::getDelFlag, NOT_DELETED)
                .orderByAsc(FeOkrObjectivePO::getSortOrder);
        return mapper.selectList(wrapper).stream().map(FeOkrObjectiveConverter::toDomain).toList();
    }

    @Override
    public List<FeOkrObjective> selectByCycleAndDept(Long cycleId, Collection<Long> deptIds) {
        if (cycleId == null || deptIds == null || deptIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeOkrObjectivePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrObjectivePO::getCycleId, cycleId)
                .in(FeOkrObjectivePO::getDeptId, deptIds)
                .eq(FeOkrObjectivePO::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper).stream().map(FeOkrObjectiveConverter::toDomain).toList();
    }

    @Override
    public List<FeOkrObjective> selectByParentId(Long parentId) {
        LambdaQueryWrapper<FeOkrObjectivePO> wrapper = new LambdaQueryWrapper<>();
        // parentId 为 null 时按 0 处理：顶层目标的父约定为 0，而非 null
        wrapper.eq(FeOkrObjectivePO::getParentId, parentId == null ? 0L : parentId)
                .eq(FeOkrObjectivePO::getDelFlag, NOT_DELETED)
                .orderByAsc(FeOkrObjectivePO::getSortOrder);
        return mapper.selectList(wrapper).stream().map(FeOkrObjectiveConverter::toDomain).toList();
    }

    @Override
    public PageResult<FeOkrObjective> selectPage(int pageNum, int pageSize, Long cycleId, Long ownerId,
                                                   Long deptId, String status, String keyword,
                                                   Long scopeUserId, Collection<Long> collaboratorObjectiveIds) {
        boolean hasCollaborator = collaboratorObjectiveIds != null && !collaboratorObjectiveIds.isEmpty();
        LambdaQueryWrapper<FeOkrObjectivePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrObjectivePO::getDelFlag, NOT_DELETED)
                .eq(cycleId != null, FeOkrObjectivePO::getCycleId, cycleId)
                .eq(ownerId != null, FeOkrObjectivePO::getOwnerId, ownerId)
                .eq(StringUtils.isNotBlank(status), FeOkrObjectivePO::getStatus, status)
                .like(StringUtils.isNotBlank(keyword), FeOkrObjectivePO::getTitle, keyword);
        // 20261107-chenweihua：SELF 档位按「本人负责 或 协作」收窄。
        // 必须用 and(w -> ...) 把 OR 收在组内，否则 OR 会扩散到 cycleId 等其它条件上，
        // 结果变成「跨周期 / 跨状态」全量命中——这是 MyBatis-Plus 条件构造最常见的坑。
        // ⚠️ 部门过滤保持纯 eq 不参与 OR：用户显式筛选了部门，就不该把别的部门的协作目标混进来。
        if (scopeUserId != null) {
            wrapper.and(w -> {
                w.eq(FeOkrObjectivePO::getOwnerId, scopeUserId);
                if (hasCollaborator) {
                    w.or().in(FeOkrObjectivePO::getId, collaboratorObjectiveIds);
                }
            });
            // 20261110-chenweihua（需求 8）：SELF 这条链路仍然 SQL 直查，为了让它与
            // detail / listByCycle / page(DEPT) 的内存谓词口径一致，只把「会收窄」的那一档下推：
            // private 的目标只有作者本人能出现在「我的目标」里
            // （协作人名单命中的 private 目标会被上面那个 OR 组捞出来，这里正好把它剔掉）。
            // specified 不用下推：能被它放行的行本来就在 owner 或协作人两个集合里。
            // 叠加档（dept / dept_sub / company）刻意不下推——个人视图的语义是「我负责的」，
            // 把共享给我的目标混进来会让待办数、统计数与列表行数互相对不上。
            wrapper.and(w -> w.ne(FeOkrObjectivePO::getVisibility, ObjectiveVisibilityEnum.PRIVATE.getCode())
                    .or().eq(FeOkrObjectivePO::getOwnerId, scopeUserId)
                    .or().eq(FeOkrObjectivePO::getCreateBy, scopeUserId));
        }
        if (deptId != null) {
            wrapper.eq(FeOkrObjectivePO::getDeptId, deptId);
        }
        wrapper.orderByAsc(FeOkrObjectivePO::getLevel)
                .orderByAsc(FeOkrObjectivePO::getSortOrder)
                .orderByDesc(FeOkrObjectivePO::getId);
        Page<FeOkrObjectivePO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeOkrObjectiveConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FeOkrObjective objective) {
        FeOkrObjectivePO po = FeOkrObjectiveConverter.toPO(objective);
        mapper.insert(po);
        objective.setId(po.getId());
        return objective.getId();
    }

    @Override
    public int update(FeOkrObjective objective) {
        return mapper.updateById(FeOkrObjectiveConverter.toPO(objective));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeOkrObjectivePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeOkrObjectivePO::getId, id)
                .eq(FeOkrObjectivePO::getDelFlag, NOT_DELETED)
                .set(FeOkrObjectivePO::getDelFlag, DELETED)
                .set(FeOkrObjectivePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public long countByCycleAndOwner(Long cycleId, Long ownerId) {
        if (cycleId == null || ownerId == null) {
            return 0L;
        }
        LambdaQueryWrapper<FeOkrObjectivePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeOkrObjectivePO::getCycleId, cycleId)
                .eq(FeOkrObjectivePO::getOwnerId, ownerId)
                .eq(FeOkrObjectivePO::getDelFlag, NOT_DELETED);
        Long count = mapper.selectCount(wrapper);
        return count == null ? 0L : count;
    }

    @Override
    public List<Long> selectDistinctDeptIds() {
        LambdaQueryWrapper<FeOkrObjectivePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(FeOkrObjectivePO::getDeptId)
                .isNotNull(FeOkrObjectivePO::getDeptId)
                .eq(FeOkrObjectivePO::getDelFlag, NOT_DELETED)
                .groupBy(FeOkrObjectivePO::getDeptId);
        return mapper.selectObjs(wrapper).stream()
                .filter(java.util.Objects::nonNull)
                .map(obj -> ((Number) obj).longValue())
                .distinct()
                .toList();
    }
}
