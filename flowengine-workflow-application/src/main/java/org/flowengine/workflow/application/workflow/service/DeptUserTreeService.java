package org.flowengine.workflow.application.workflow.service;

import cn.hutool.core.collection.CollUtil;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.flowengine.workflow.application.workflow.dto.DeptUserTreeNodeDTO;
import org.flowengine.workflow.application.workflow.util.BatchQueryUtil;
import org.flowengine.workflow.domain.model.user.SysDept;
import org.flowengine.workflow.domain.model.user.SysUser;
import org.flowengine.workflow.domain.repository.SysDeptRepository;
import org.flowengine.workflow.domain.repository.SysUserRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 部门用户树服务 - 对应 flowsvc 的 MiscController.deptuser
 *
 * 功能:
 * 1. 获取完整的部门用户树
 * 2. 懒加载获取子节点
 * 3. 获取用户所在部门及上级部门
 *
 * 20261014-A0-2 第 6 批：SysDeptMapper/SysUserMapper 直连收敛为
 * {@link SysDeptRepository} / {@link SysUserRepository} 两个领域端口。
 */
@Service
@RequiredArgsConstructor
public class DeptUserTreeService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(DeptUserTreeService.class);

    /**
     * 批量查询的单批上限。
     * IN 列表过长会让优化器放弃索引转走全表，且可能触达驱动的参数个数上限，因此按批切分后合并。
     */
    private static final int QUERY_BATCH_SIZE = 500;

    private final SysDeptRepository sysDeptRepository;
    private final SysUserRepository sysUserRepository;

    /**
     * 获取部门用户树 - 对应 /misc/deptuser
     * 返回结构：部门树下挂用户
     */
    public List<DeptUserTreeNodeDTO> getDeptUserTreeV2() {
        log.info("获取部门用户树");

        List<DeptUserTreeNodeDTO> result = new ArrayList<>();

        // 获取所有正常状态的部门
        List<SysDept> allDepts = sysDeptRepository.findNormalDepts();
        if (CollUtil.isEmpty(allDepts)) {
            log.warn("未找到任何部门");
            return result;
        }

        Map<Long, List<SysDept>> childDeptsByParentId = indexByParentId(allDepts);
        // 含子部门的节点，其 children 最终会被子部门列表覆盖，用户只有落在叶子节点上才会对外可见，
        // 因此只加载叶子部门的用户：结果与逐部门加载完全等价，且省去必然被丢弃的数据传输
        Map<Long, List<SysUser>> usersByDeptId = indexByDeptId(leafDeptIds(allDepts, childDeptsByParentId));

        // 如果是顶级部门（parentId为0或null），直接添加
        for (SysDept dept : allDepts) {
            if (dept.getParentId() == null || dept.getParentId() == 0) {
                DeptUserTreeNodeDTO deptNode = convertDeptToNode(dept, usersByDeptId);
                fillChildDepts(deptNode, childDeptsByParentId, usersByDeptId);
                result.add(deptNode);
            }
        }

        log.info("获取部门用户树完成: 顶级部门数={}", result.size());
        return result;
    }

    /**
     * 获取用户所在部门及上级部门
     */
    public List<DeptUserTreeNodeDTO> getUserDepartments(String userId) {
        log.info("获取用户部门: userId={}", userId);
        List<DeptUserTreeNodeDTO> result = new ArrayList<>();

        if (StringUtils.isEmpty(userId)) {
            return result;
        }

        try {
            Long userIdLong = Long.parseLong(userId);
            SysUser user = sysUserRepository.findByUserId(userIdLong);
            if (user == null) {
                log.warn("用户不存在: userId={}", userId);
                return result;
            }

            // 获取用户所在部门
            if (user.getDeptId() != null) {
                List<SysDept> allDepts = sysDeptRepository.findAllDepts();
                Map<Long, SysDept> deptMap = allDepts.stream()
                        .collect(Collectors.toMap(SysDept::getDeptId, d -> d));

                // 从当前部门向上遍历到根部门
                Long currentDeptId = user.getDeptId();
                List<SysDept> ancestors = new ArrayList<>();
                while (currentDeptId != null && currentDeptId != 0) {
                    SysDept dept = deptMap.get(currentDeptId);
                    if (dept == null) {
                        break;
                    }
                    ancestors.add(dept);
                    currentDeptId = dept.getParentId();
                }

                // 先把完整链路收集完再一次性取用户，避免向上遍历时每层都发一次查询
                Map<Long, List<SysUser>> usersByDeptId = indexByDeptId(deptIdsOf(ancestors));
                for (SysDept dept : ancestors) {
                    result.add(convertDeptToNode(dept, usersByDeptId));
                }
            }
        } catch (NumberFormatException e) {
            log.warn("用户ID格式错误: {}", userId);
        }

        return result;
    }

    /**
     * 懒加载获取子节点
     * @param parentId 父部门ID，0表示获取顶级部门
     */
    public List<DeptUserTreeNodeDTO> getLazyTree(String parentId) {
        log.info("懒加载部门树: parentId={}", parentId);
        List<DeptUserTreeNodeDTO> result = new ArrayList<>();

        try {
            Long parentIdLong = 0L;
            if (StringUtils.isNotEmpty(parentId)) {
                parentIdLong = Long.parseLong(parentId);
            }

            // 获取子部门
            List<SysDept> childDepts;
            if (parentIdLong == 0) {
                // 获取顶级部门
                List<SysDept> allDepts = sysDeptRepository.findNormalDepts();
                childDepts = allDepts.stream()
                        .filter(d -> d.getParentId() == null || d.getParentId() == 0)
                        .collect(Collectors.toList());
            } else {
                childDepts = sysDeptRepository.findChildDeptsByParentId(parentIdLong);
            }

            if (CollUtil.isEmpty(childDepts)) {
                return result;
            }

            // 一次性取回这批部门的下一级与直属用户，替换原循环内对每个部门的两次查询
            List<Long> deptIds = deptIdsOf(childDepts);
            Map<Long, List<SysDept>> grandChildrenByDeptId = indexByParentId(
                    BatchQueryUtil.queryInBatches(deptIds, QUERY_BATCH_SIZE,
                            sysDeptRepository::findChildDeptsByParentIds));
            Map<Long, List<SysUser>> usersByDeptId = indexByDeptId(deptIds);

            for (SysDept dept : childDepts) {
                DeptUserTreeNodeDTO node = convertDeptToNode(dept, usersByDeptId);
                node.setHasChildren(grandChildrenByDeptId.containsKey(dept.getDeptId()));
                result.add(node);
            }
        } catch (NumberFormatException e) {
            log.warn("部门ID格式错误: {}", parentId);
        }

        return result;
    }

    /**
     * 填充子部门（递归）
     *
     * 意图：原先每个节点都要全量扫描一次部门列表（O(n²)），改为按父部门ID索引直接定位。
     * 仍保持递归与原有的遍历顺序，行为与改造前一致。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    private void fillChildDepts(DeptUserTreeNodeDTO parentNode,
                                Map<Long, List<SysDept>> childDeptsByParentId,
                                Map<Long, List<SysUser>> usersByDeptId) {
        Long parentDeptId = parentNode.getId() != null ? Long.parseLong(parentNode.getId()) : null;
        List<SysDept> children = childDeptsByParentId.get(parentDeptId);
        if (CollUtil.isEmpty(children)) {
            return;
        }

        List<DeptUserTreeNodeDTO> childNodes = new ArrayList<>(children.size());
        for (SysDept dept : children) {
            DeptUserTreeNodeDTO childNode = convertDeptToNode(dept, usersByDeptId);
            fillChildDepts(childNode, childDeptsByParentId, usersByDeptId);
            childNodes.add(childNode);
        }

        parentNode.setChildren(childNodes);
        parentNode.setHasChildren(true);
    }

    /**
     * 按父部门ID建立索引，替代递归过程中的逐层全量扫描
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    private Map<Long, List<SysDept>> indexByParentId(List<SysDept> depts) {
        Map<Long, List<SysDept>> index = new HashMap<>();
        for (SysDept dept : depts) {
            if (dept.getParentId() == null) {
                continue;
            }
            index.computeIfAbsent(dept.getParentId(), key -> new ArrayList<>()).add(dept);
        }
        return index;
    }

    /**
     * 按所属部门ID建立用户索引，一次查询替代逐部门的 N+1
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    private Map<Long, List<SysUser>> indexByDeptId(List<Long> deptIds) {
        Map<Long, List<SysUser>> index = new HashMap<>();
        for (SysUser user : BatchQueryUtil.queryInBatches(
                deptIds, QUERY_BATCH_SIZE, sysUserRepository::findByDeptIds)) {
            if (user.getDeptId() == null) {
                continue;
            }
            index.computeIfAbsent(user.getDeptId(), key -> new ArrayList<>()).add(user);
        }
        return index;
    }

    /**
     * 取不含子部门的部门ID，只有这些节点上的用户会对外可见
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    private List<Long> leafDeptIds(List<SysDept> depts, Map<Long, List<SysDept>> childDeptsByParentId) {
        return depts.stream()
                .map(SysDept::getDeptId)
                .filter(deptId -> deptId != null && !childDeptsByParentId.containsKey(deptId))
                .collect(Collectors.toList());
    }

    /**
     * 提取部门ID
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    private List<Long> deptIdsOf(List<SysDept> depts) {
        return depts.stream()
                .map(SysDept::getDeptId)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    /**
     * 将部门转换为树节点，用户取自预先加载的索引
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    private DeptUserTreeNodeDTO convertDeptToNode(SysDept dept, Map<Long, List<SysUser>> usersByDeptId) {
        DeptUserTreeNodeDTO node = new DeptUserTreeNodeDTO();
        node.setId(String.valueOf(dept.getDeptId()));
        node.setName(dept.getDeptName());
        node.setType("dept");
        node.setParentId(dept.getParentId() != null ? String.valueOf(dept.getParentId()) : null);
        node.setHasChildren(false);

        // 添加该部门的用户
        List<SysUser> users = usersByDeptId.get(dept.getDeptId());
        if (CollUtil.isNotEmpty(users)) {
            List<DeptUserTreeNodeDTO> userNodes = users.stream()
                    .map(this::convertUserToNode)
                    .collect(Collectors.toList());
            node.setChildren(userNodes);
        }

        return node;
    }

    /**
     * 将用户转换为树节点
     */
    private DeptUserTreeNodeDTO convertUserToNode(SysUser user) {
        DeptUserTreeNodeDTO node = new DeptUserTreeNodeDTO();
        node.setId(String.valueOf(user.getUserId()));
        node.setName(user.getNickName() != null ? user.getNickName() : user.getUserName());
        node.setUserName(user.getUserName());
        node.setType("user");
        node.setParentId(String.valueOf(user.getDeptId()));
        node.setHasChildren(false);
        return node;
    }
}