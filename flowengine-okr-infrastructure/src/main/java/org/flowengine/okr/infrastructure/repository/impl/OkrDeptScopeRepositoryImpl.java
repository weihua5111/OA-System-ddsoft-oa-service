package org.flowengine.okr.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.okr.domain.repository.OkrDeptScopeRepository;
import org.flowengine.okr.infrastructure.mapper.OkrDeptScopeMapper;
import org.flowengine.okr.infrastructure.persistence.OkrDeptScopePO;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 部门数据权限只读端口实现。
 *
 * <p>20261010-chenweihua：与 reservation 的 DeptScopeRepositoryImpl 同一套算法，
 * 但<b>这里不是复制粘贴也该保留</b>——两个域的表、缓存策略、收敛时点都可能不同，
 * 抽公共实现会把两个无关业务域的命运绑在一起。
 *
 * <p><b>ancestors 三条件匹配的理由</b>：ancestors 是形如 {@code 0,100,101} 的前缀路径，
 * 单靠 {@code likeRight("0," + deptId)} 会漏掉两种情况：
 * ① 目标部门在中间层级（如 deptId=100 出现在 {@code 0,100,101} 里但不在开头）；
 * ② 历史脏数据的 ancestors 为空。
 * 因此补 like(",…,") 与 eq(parentId) 兜住。多出来的条件只会多查几行，
 * 而漏掉一个子部门就是数据权限出错——两个方向的代价不对称。
 */
@RequiredArgsConstructor
@Repository
public class OkrDeptScopeRepositoryImpl implements OkrDeptScopeRepository {

    /** 递归查询时排除自身，避免调用方拿到重复 id */
    private static final String DEL_FLAG_NORMAL = "0";

    private final OkrDeptScopeMapper deptMapper;

    @Override
    public List<Long> resolveDeptIds(Long deptId) {
        if (deptId == null) {
            return List.of();
        }
        LambdaQueryWrapper<OkrDeptScopePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(OkrDeptScopePO::getDeptId)
                .eq(OkrDeptScopePO::getDelFlag, DEL_FLAG_NORMAL)
                .and(w -> w.likeRight(OkrDeptScopePO::getAncestors, "0," + deptId)
                        .or().like(OkrDeptScopePO::getAncestors, "," + deptId + ",")
                        .or().eq(OkrDeptScopePO::getParentId, deptId));
        List<OkrDeptScopePO> rows = deptMapper.selectList(wrapper);
        List<Long> result = new ArrayList<>(rows.size() + 1);
        // 自身必须先加：接口契约承诺「非空 deptId 时结果至少含自身」
        result.add(deptId);
        for (OkrDeptScopePO row : rows) {
            if (row.getDeptId() != null && !deptId.equals(row.getDeptId())) {
                result.add(row.getDeptId());
            }
        }
        return result;
    }

    /**
     * {@inheritDoc}
     *
     * <p>20261106-chenweihua：入参规模天然有界——调用方给的是「OKR 数据里出现过的部门」去重结果，
     * 数量级与部门表同阶而非与业务行数同阶，故不额外分页。
     */
    @Override
    public Map<Long, String> mapNames(Collection<Long> deptIds) {
        if (deptIds == null || deptIds.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = deptIds.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        LambdaQueryWrapper<OkrDeptScopePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(OkrDeptScopePO::getDeptId, OkrDeptScopePO::getDeptName)
                .eq(OkrDeptScopePO::getDelFlag, DEL_FLAG_NORMAL)
                .in(OkrDeptScopePO::getDeptId, ids);
        Map<Long, String> names = new LinkedHashMap<>();
        for (OkrDeptScopePO row : deptMapper.selectList(wrapper)) {
            if (row.getDeptId() != null && StringUtils.hasText(row.getDeptName())) {
                names.put(row.getDeptId(), row.getDeptName());
            }
        }
        return names;
    }
}
