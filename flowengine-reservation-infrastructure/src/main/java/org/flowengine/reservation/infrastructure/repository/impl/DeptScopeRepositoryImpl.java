package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.domain.repository.DeptScopeRepository;
import org.flowengine.reservation.infrastructure.mapper.RsvDeptScopeMapper;
import org.flowengine.reservation.infrastructure.po.SysDeptScopePO;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;

/**
 * 部门数据权限只读端口实现。
 * 20261009-audit：从 {@code OrderDataScopeSupport} 拆出，让应用层只依赖领域端口
 * {@link DeptScopeRepository}，不再穿透到 infrastructure（规范 §5.4）。
 */
@RequiredArgsConstructor
@Repository
public class DeptScopeRepositoryImpl implements DeptScopeRepository {

    private final RsvDeptScopeMapper deptMapper;

    @Override
    public List<Long> resolveDeptIds(Long deptId) {
        if (deptId == null) {
            return List.of();
        }
        LambdaQueryWrapper<SysDeptScopePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(SysDeptScopePO::getDeptId)
            .eq(SysDeptScopePO::getDelFlag, "0")
            // ancestors 形如 0,100,101，用前缀匹配即可覆盖全部子孙；
            // 同时用 eq(parent_id) 兜住 ancestors 为空的历史脏数据
            .and(w -> w.likeRight(SysDeptScopePO::getAncestors, "0," + deptId)
                .or().like(SysDeptScopePO::getAncestors, "," + deptId + ",")
                .or().eq(SysDeptScopePO::getParentId, deptId));
        List<SysDeptScopePO> rows = deptMapper.selectList(wrapper);
        List<Long> result = new ArrayList<>(rows.size() + 1);
        result.add(deptId);
        for (SysDeptScopePO row : rows) {
            if (row.getDeptId() != null && !deptId.equals(row.getDeptId())) {
                result.add(row.getDeptId());
            }
        }
        return result;
    }

    @Override
    public String deptName(Long deptId) {
        if (deptId == null) {
            return null;
        }
        LambdaQueryWrapper<SysDeptScopePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(SysDeptScopePO::getDeptName)
            .eq(SysDeptScopePO::getDeptId, deptId)
            .eq(SysDeptScopePO::getDelFlag, "0")
            .last("LIMIT 1");
        SysDeptScopePO row = deptMapper.selectOne(wrapper);
        return row == null ? null : row.getDeptName();
    }
}
