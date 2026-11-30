package org.flowengine.workflow.config.facade;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.system.domain.vo.SysDeptVo;
import org.flowengine.system.domain.vo.SysUserVo;
import org.flowengine.system.service.ISysDeptService;
import org.flowengine.system.service.ISysUserService;
import org.flowengine.workflow.domain.service.UserResolveDomainService;
import org.flowengine.workflow.infrastructure.sys.mapper.SysDeptExtendMapper;
import org.flowengine.workflow.infrastructure.sys.persistence.SysDeptExtendPO;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.stream.Collectors;

/**
 * 系统部门门面适配器 —— 20260806 bug-fix (#B1) 修复版。
 *
 * <p>20260805 初版有 3 个 bug：
 * <ul>
 *   <li>bug#1：{@link #getDeputyPersons} / {@link #getReceivers} 用反射读 SysDeptVo 字段，
 *     但 VO 没映射 deputy_leader/clerk，反射 NoSuchField → 永远返回空。</li>
 *   <li>bug#2：{@link #getUsersByDeptId} 每次调用都全表扫描 sys_dept + 重建 tree，
 *     单步骤配置保存会触发数十次，O(N²) 拖累。</li>
 *   <li>bug#3：{@link #getUsersByDeptId} 中 N+1 查询每个子部门单独 SELECT。</li>
 * </ul>
 *
 * <p>本版修复：
 * <ul>
 *   <li>走 {@link SysDeptExtendMapper} 用原生 SQL 显式读 deputy_leader/clerk，绕开 VO 字段缺失</li>
 *   <li>{@link #getChildDeptIdsInternal} 加 60s 本地缓存（部门结构稳定），减少全表扫描</li>
 *   <li>子部门用户合并改为单次 IN 查询，省 N+1</li>
 * </ul>
 *
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SysDeptFacadeAdapter implements UserResolveDomainService.SysDeptFacade {

    private final ISysDeptService sysDeptService;
    private final ISysUserService sysUserService;
    /** 新增扩展 Mapper，专读 deputy_leader/clerk */
    private final SysDeptExtendMapper sysDeptExtendMapper;

    /** 部门树缓存：rootId -> 子部门 ID 列表。60s 过期，让 ruoyi 缓存或 LDAP 同步后会自动续。 */
    private static final ConcurrentMap<Long, List<Long>> CHILD_DEPT_CACHE = new ConcurrentHashMap<>();
    private static final long CHILD_CACHE_TTL_MS = 60_000L;
    private static final ConcurrentMap<Long, Long> CHILD_CACHE_TIMESTAMP = new ConcurrentHashMap<>();

    @Override
    public List<String> getUsersByDeptId(String deptId) {
        // (#20)：利用 dept_id 索引查 sys_user（带 dept_id 索引），同时包含子部门用户。
        // getChildDeptIdsInternal 加 60s 缓存，避免每次都全表扫描 sys_dept。
        Long numericDeptId = parseDeptId(deptId);
        if (numericDeptId == null) {
            return Collections.emptyList();
        }
        try {
            // 自身 + 所有子部门（来自缓存或新构建）
            List<Long> allDeptIds = getChildDeptIdsInternal(numericDeptId);
            if (allDeptIds.isEmpty()) {
                return Collections.emptyList();
            }
            // 一次 dept_id IN 查完所有子部门的用户，避免部门数 N 次查询
            List<SysUserVo> users = sysUserService.selectUserListByDeptIds(allDeptIds);
            if (users == null || users.isEmpty()) {
                return Collections.emptyList();
            }
            return users.stream()
                    .map(u -> String.valueOf(u.getUserId()))
                    .distinct()
                    .limit(5000)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("[SysDeptFacade] getUsersByDeptId 失败: deptId={}, err={}", deptId, e.getMessage(), e);
            return Collections.emptyList();
        }
    }

    @Override
    public List<String> getChildDeptIds(String deptId) {
        Long numericDeptId = parseDeptId(deptId);
        if (numericDeptId == null) {
            return Collections.emptyList();
        }
        return getChildDeptIdsInternal(numericDeptId).stream()
                .map(String::valueOf)
                .collect(Collectors.toList());
    }

    @Override
    public String getPrimaryPerson(String deptId) {
        Long numericDeptId = parseDeptId(deptId);
        if (numericDeptId == null) {
            return null;
        }
        SysDeptExtendPO ext = sysDeptExtendMapper.selectDeptExtensionById(numericDeptId);
        if (ext == null) {
            // fallback 到 service 路径（兼容服务层在某些情况下扩展 mapper 不可用）
            SysDeptVo dept = sysDeptService.selectDeptById(numericDeptId);
            if (dept != null && dept.getLeader() != null) {
                return String.valueOf(dept.getLeader());
            }
            return null;
        }
        return ext.getLeader() == null ? null : String.valueOf(ext.getLeader());
    }

    @Override
    public List<String> getDeputyPersons(String deptId) {
        // 原实现反射读 SysDeptVo.deputyLeader → NoSuchField → 永远空。
        // 修复：用 SysDeptExtendMapper 直接查询 deputy_leader 列。
        Long numericDeptId = parseDeptId(deptId);
        if (numericDeptId == null) {
            return Collections.emptyList();
        }
        try {
            SysDeptExtendPO ext = sysDeptExtendMapper.selectDeptExtensionById(numericDeptId);
            if (ext == null || ext.getDeputyLeader() == null) {
                return Collections.emptyList();
            }
            // 库内实际列是 varchar（如 "[3]"），PO 按 Long 映射会抛异常；
            // 统一兼容 "[3]" / "3,4" / "3" 三种存量格式，返回全部可用用户 ID。
            return parseIdList(ext.getDeputyLeader());
        } catch (Exception e) {
            log.warn("[SysDeptFacade] getDeputyPersons 失败: deptId={}, err={}", deptId, e.getMessage(), e);
            return Collections.emptyList();
        }
    }

    @Override
    public List<String> getReceivers(String deptId) {
        // 同 getDeputyPersons，反射 NoSuchField → 走 sysDeptExtendMapper。
        Long numericDeptId = parseDeptId(deptId);
        if (numericDeptId == null) {
            return Collections.emptyList();
        }
        try {
            SysDeptExtendPO ext = sysDeptExtendMapper.selectDeptExtensionById(numericDeptId);
            if (ext == null || ext.getClerk() == null) {
                return Collections.emptyList();
            }
            return parseIdList(ext.getClerk());
        } catch (Exception e) {
            log.warn("[SysDeptFacade] getReceivers 失败: deptId={}, err={}", deptId, e.getMessage(), e);
            return Collections.emptyList();
        }
    }

    @Override
    public String getParentDeptId(String deptId) {
        Long numericDeptId = parseDeptId(deptId);
        if (numericDeptId == null) {
            return null;
        }
        SysDeptVo dept = sysDeptService.selectDeptById(numericDeptId);
        if (dept != null && dept.getParentId() != null && dept.getParentId() != 0) {
            return String.valueOf(dept.getParentId());
        }
        return null;
    }

    @Override
    public boolean deptExists(String deptId) {
        Long numericDeptId = parseDeptId(deptId);
        if (numericDeptId == null) {
            return false;
        }
        SysDeptVo dept = sysDeptService.selectDeptById(numericDeptId);
        return dept != null;
    }

    /**
     * 获取部门的所有子部门 ID（含自身），60s 本地缓存。
     * <p>20260806 性能优化：原版每次都全表扫描 sys_dept + buildTree，在 save 场景
     * （每个 step 都调一次 getChildDeptIds）会重复触发数十次全表。
     */
    private List<Long> getChildDeptIdsInternal(Long deptId) {
        Long cachedTs = CHILD_CACHE_TIMESTAMP.get(deptId);
        long now = System.currentTimeMillis();
        if (cachedTs != null && (now - cachedTs) < CHILD_CACHE_TTL_MS) {
            List<Long> cached = CHILD_DEPT_CACHE.get(deptId);
            if (cached != null) {
                return cached;
            }
        }
        List<Long> result = new ArrayList<>();
        result.add(deptId);
        try {
            cn.hutool.core.lang.tree.Tree<Long> deptTree = buildDeptTree(deptId);
            if (deptTree != null) {
                collectChildIds(deptTree, result);
            }
        } catch (Exception e) {
            log.warn("[SysDeptFacade] buildDeptTree 失败, 仅返回自身: deptId={}, err={}",
                    deptId, e.getMessage());
        }
        // 写缓存（避免并发覆盖时丢失）
        CHILD_DEPT_CACHE.put(deptId, result);
        CHILD_CACHE_TIMESTAMP.put(deptId, now);
        return result;
    }

    private cn.hutool.core.lang.tree.Tree<Long> buildDeptTree(Long rootDeptId) {
        List<SysDeptVo> allDepts = sysDeptService.selectDeptList(new org.flowengine.system.domain.bo.SysDeptBo());
        if (allDepts == null || allDepts.isEmpty()) {
            return null;
        }
        List<cn.hutool.core.lang.tree.Tree<Long>> treeList = sysDeptService.buildDeptTreeSelect(allDepts);
        return findTreeNode(treeList, rootDeptId);
    }

    private cn.hutool.core.lang.tree.Tree<Long> findTreeNode(List<cn.hutool.core.lang.tree.Tree<Long>> nodes, Long targetId) {
        for (cn.hutool.core.lang.tree.Tree<Long> node : nodes) {
            if (node.getId().equals(targetId)) {
                return node;
            }
            // 加 null 守卫（极端情况下 children 可能 null 触发 NPE）
            List<cn.hutool.core.lang.tree.Tree<Long>> children = node.getChildren();
            if (children != null && !children.isEmpty()) {
                cn.hutool.core.lang.tree.Tree<Long> found = findTreeNode(children, targetId);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private void collectChildIds(cn.hutool.core.lang.tree.Tree<Long> node, List<Long> result) {
        // 加 null 守卫
        List<cn.hutool.core.lang.tree.Tree<Long>> children = node.getChildren();
        if (children == null) {
            return;
        }
        for (cn.hutool.core.lang.tree.Tree<Long> child : children) {
            result.add(child.getId());
            collectChildIds(child, result);
        }
    }

    /** 兼容部门副负责人/文员列的存量格式：[3] / 3,4 / 3，过滤掉非数字片段 */
    private List<String> parseIdList(String raw) {
        if (raw == null || raw.isBlank()) {
            return Collections.emptyList();
        }
        String normalized = raw.trim().replace("[", "").replace("]", "").replace("\"", "").replace("'", "");
        List<String> ids = new ArrayList<>();
        for (String part : normalized.split(",")) {
            String id = part.trim();
            if (!id.isEmpty() && id.chars().allMatch(Character::isDigit)) {
                ids.add(id);
            }
        }
        return ids;
    }

    private Long parseDeptId(String deptId) {
        if (deptId == null || deptId.isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(deptId);
        } catch (NumberFormatException e) {
            log.warn("部门ID格式错误: {}", deptId);
            return null;
        }
    }
}

