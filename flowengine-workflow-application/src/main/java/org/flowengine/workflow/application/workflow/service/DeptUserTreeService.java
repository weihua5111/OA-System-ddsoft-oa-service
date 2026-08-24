package org.flowengine.workflow.application.workflow.service;

import cn.hutool.core.collection.CollUtil;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.flowengine.workflow.application.workflow.dto.DeptUserTreeNodeDTO;
import org.flowengine.workflow.infrastructure.sys.mapper.SysDeptMapper;
import org.flowengine.workflow.infrastructure.sys.mapper.SysUserMapper;
import org.flowengine.workflow.infrastructure.sys.persistence.SysDeptPO;
import org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 部门用户树服务 - 对应 flowsvc 的 MiscController.deptuser
 * 
 * 功能:
 * 1. 获取完整的部门用户树
 * 2. 懒加载获取子节点
 * 3. 获取用户所在部门及上级部门
 */
@Service
@RequiredArgsConstructor
public class DeptUserTreeService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(DeptUserTreeService.class);

    private final SysDeptMapper sysDeptMapper;
    private final SysUserMapper sysUserMapper;

    /**
     * 获取部门用户树 - 对应 /misc/deptuser
     * 返回结构：部门树下挂用户
     */
    public List<DeptUserTreeNodeDTO> getDeptUserTreeV2() {
        log.info("获取部门用户树");
        
        List<DeptUserTreeNodeDTO> result = new ArrayList<>();
        
        // 获取所有正常状态的部门
        List<SysDeptPO> allDepts = sysDeptMapper.selectNormalDepts();
        if (CollUtil.isEmpty(allDepts)) {
            log.warn("未找到任何部门");
            return result;
        }
        
        // 构建部门节点
        for (SysDeptPO dept : allDepts) {
            DeptUserTreeNodeDTO deptNode = convertDeptToNode(dept);
            
            // 如果是顶级部门（parentId为0或null），直接添加
            if (dept.getParentId() == null || dept.getParentId() == 0) {
                result.add(deptNode);
            }
        }
        
        // 递归填充子部门
        for (DeptUserTreeNodeDTO node : result) {
            fillChildDepts(node, allDepts);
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
            SysUserPO user = sysUserMapper.selectByUserId(userIdLong);
            if (user == null) {
                log.warn("用户不存在: userId={}", userId);
                return result;
            }
            
            // 获取用户所在部门
            if (user.getDeptId() != null) {
                List<SysDeptPO> allDepts = sysDeptMapper.selectAllDepts();
                Map<Long, SysDeptPO> deptMap = allDepts.stream()
                        .collect(Collectors.toMap(SysDeptPO::getDeptId, d -> d));
                
                // 从当前部门向上遍历到根部门
                Long currentDeptId = user.getDeptId();
                while (currentDeptId != null && currentDeptId != 0) {
                    SysDeptPO dept = deptMap.get(currentDeptId);
                    if (dept == null) {
                        break;
                    }
                    result.add(convertDeptToNode(dept));
                    currentDeptId = dept.getParentId();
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
            List<SysDeptPO> childDepts;
            if (parentIdLong == 0) {
                // 获取顶级部门
                List<SysDeptPO> allDepts = sysDeptMapper.selectNormalDepts();
                childDepts = allDepts.stream()
                        .filter(d -> d.getParentId() == null || d.getParentId() == 0)
                        .collect(Collectors.toList());
            } else {
                childDepts = sysDeptMapper.selectChildDeptIds(parentIdLong);
            }
            
            // 转换并添加用户信息
            for (SysDeptPO dept : childDepts) {
                DeptUserTreeNodeDTO node = convertDeptToNode(dept);
                
                // 检查是否有子部门
                List<SysDeptPO> grandChildren = sysDeptMapper.selectChildDeptIds(dept.getDeptId());
                node.setHasChildren(CollUtil.isNotEmpty(grandChildren));
                
                // 添加该部门的用户
                List<SysUserPO> users = sysUserMapper.selectByDeptId(dept.getDeptId());
                if (CollUtil.isNotEmpty(users)) {
                    List<DeptUserTreeNodeDTO> userNodes = users.stream()
                            .map(this::convertUserToNode)
                            .collect(Collectors.toList());
                    node.setChildren(userNodes);
                }
                
                result.add(node);
            }
        } catch (NumberFormatException e) {
            log.warn("部门ID格式错误: {}", parentId);
        }
        
        return result;
    }

    /**
     * 填充子部门（递归）
     */
    private void fillChildDepts(DeptUserTreeNodeDTO parentNode, List<SysDeptPO> allDepts) {
        List<DeptUserTreeNodeDTO> children = new ArrayList<>();
        
        for (SysDeptPO dept : allDepts) {
            if (dept.getParentId() != null && dept.getParentId().equals(
                    parentNode.getId() != null ? Long.parseLong(parentNode.getId()) : null)) {
                DeptUserTreeNodeDTO childNode = convertDeptToNode(dept);
                fillChildDepts(childNode, allDepts);
                children.add(childNode);
            }
        }
        
        if (CollUtil.isNotEmpty(children)) {
            parentNode.setChildren(children);
            parentNode.setHasChildren(true);
        }
    }

    /**
     * 将部门转换为树节点
     */
    private DeptUserTreeNodeDTO convertDeptToNode(SysDeptPO dept) {
        DeptUserTreeNodeDTO node = new DeptUserTreeNodeDTO();
        node.setId(String.valueOf(dept.getDeptId()));
        node.setName(dept.getDeptName());
        node.setType("dept");
        node.setParentId(dept.getParentId() != null ? String.valueOf(dept.getParentId()) : null);
        node.setHasChildren(false);
        
        // 添加该部门的用户
        List<SysUserPO> users = sysUserMapper.selectByDeptId(dept.getDeptId());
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
    private DeptUserTreeNodeDTO convertUserToNode(SysUserPO user) {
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
