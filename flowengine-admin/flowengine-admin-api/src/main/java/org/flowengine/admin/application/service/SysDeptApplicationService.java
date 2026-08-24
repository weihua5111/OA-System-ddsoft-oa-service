package org.flowengine.admin.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.dto.SysDeptSaveDTO;
import org.flowengine.admin.domain.entity.SysDeptEntity;
import org.flowengine.admin.infrastructure.mapper.SysDeptMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 系统部门应用服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysDeptApplicationService {

    private final SysDeptMapper deptMapper;

    /**
     * 查询所有部门（用于构建部门树）
     */
    public List<SysDeptEntity> findAll() {
        return deptMapper.selectAllDepts();
    }

    /**
     * 查询部门树
     */
    public List<SysDeptEntity> findTree() {
        List<SysDeptEntity> allDepts = deptMapper.selectAllDepts();
        return buildDeptTree(allDepts, 0L);
    }

    /**
     * 查询部门树（排除指定部门及其子部门）
     */
    public List<SysDeptEntity> findTreeExclude(Long excludeDeptId) {
        List<SysDeptEntity> allDepts = deptMapper.selectAllDepts();
        // 获取要排除的部门及其子部门
        List<Long> excludeIds = deptMapper.selectDeptIdTree(excludeDeptId);
        
        // 过滤掉要排除的部门
        allDepts.removeIf(dept -> excludeIds.contains(dept.getDeptId()));
        
        return buildDeptTree(allDepts, 0L);
    }

    /**
     * 分页查询部门列表
     */
    public IPage<SysDeptEntity> findPage(String deptName, String status, Integer pageNum, Integer pageSize) {
        Page<SysDeptEntity> page = new Page<>(pageNum, pageSize);
        return deptMapper.selectDeptPage(page, deptName, status);
    }

    /**
     * 根据ID查询部门
     */
    public SysDeptEntity getById(Long deptId) {
        return deptMapper.selectById(deptId);
    }

    /**
     * 根据父ID查询子部门
     */
    public List<SysDeptEntity> findByParentId(Long parentId) {
        return deptMapper.selectByParentId(parentId);
    }

    /**
     * 创建部门
     */
    @Transactional(rollbackFor = Exception.class)
    public SysDeptEntity create(SysDeptSaveDTO dto) {
        // 检查部门名称唯一性
        if (deptMapper.checkDeptNameUnique(dto.getParentId() != null ? dto.getParentId() : 0L, 
                dto.getDeptName(), 0L) > 0) {
            throw new IllegalArgumentException("部门名称已存在");
        }
        
        // 构建祖级列表
        String ancestors = "0";
        if (dto.getParentId() != null && dto.getParentId() > 0) {
            SysDeptEntity parent = deptMapper.selectById(dto.getParentId());
            if (parent != null) {
                ancestors = parent.getAncestors() + "," + parent.getDeptId();
            }
        }
        
        SysDeptEntity dept = new SysDeptEntity();
        dept.setDeptId(System.currentTimeMillis());
        dept.setDeptName(dto.getDeptName());
        dept.setParentId(dto.getParentId() != null ? dto.getParentId() : 0L);
        dept.setAncestors(ancestors);
        dept.setOrderNum(dto.getOrderNum() != null ? dto.getOrderNum() : 0);
        dept.setLeader(dto.getLeader());
        dept.setPhone(dto.getPhone());
        dept.setEmail(dto.getEmail());
        dept.setStatus(dto.getStatus() != null ? dto.getStatus() : "0");
        dept.setAreaId(dto.getAreaId());
        dept.setDeptCode(dto.getDeptCode());
        dept.setDeptType(dto.getDeptType());
        dept.setDeptGrade(dto.getDeptGrade());
        dept.setAddress(dto.getAddress());
        dept.setZipCode(dto.getZipCode());
        dept.setFax(dto.getFax());
        dept.setUseable(dto.getUseable() != null ? dto.getUseable() : "Y");
        dept.setPrimaryPersonId(dto.getPrimaryPersonId());
        dept.setDeputyPersonId(dto.getDeputyPersonId());
        dept.setReceiver(dto.getReceiver());
        dept.setIsPartyDept(dto.getIsPartyDept());
        dept.setCopyTitle(dto.getCopyTitle());
        dept.setDelFlag("0");
        dept.setCreateBy("admin");
        dept.setCreateTime(LocalDateTime.now());
        
        deptMapper.insert(dept);
        
        log.info("创建部门成功: deptId={}, deptName={}", dept.getDeptId(), dept.getDeptName());
        return dept;
    }

    /**
     * 更新部门
     */
    @Transactional(rollbackFor = Exception.class)
    public SysDeptEntity update(Long deptId, SysDeptSaveDTO dto) {
        SysDeptEntity dept = deptMapper.selectById(deptId);
        if (dept == null) {
            throw new IllegalArgumentException("部门不存在");
        }
        
        // 检查部门名称唯一性
        if (deptMapper.checkDeptNameUnique(dto.getParentId() != null ? dto.getParentId() : 0L, 
                dto.getDeptName(), deptId) > 0) {
            throw new IllegalArgumentException("部门名称已存在");
        }
        
        // 不能将自己设为自己的父部门
        if (dto.getParentId() != null && dto.getParentId().equals(deptId)) {
            throw new IllegalArgumentException("不能将自己设为父部门");
        }
        
        // 如果父部门变更，需要更新子部门的祖级列表
        if (dto.getParentId() != null && !dto.getParentId().equals(dept.getParentId())) {
            // 获取新的祖级列表
            String newAncestors = "0";
            if (dto.getParentId() > 0) {
                SysDeptEntity parent = deptMapper.selectById(dto.getParentId());
                if (parent != null) {
                    newAncestors = parent.getAncestors() + "," + parent.getDeptId();
                }
            }
            
            // 更新本部门的祖级列表
            dept.setAncestors(newAncestors);
            
            // 更新子部门的祖级列表
            updateChildrenAncestors(deptId, newAncestors + "," + deptId);
        }
        
        dept.setDeptName(dto.getDeptName());
        if (dto.getParentId() != null) {
            dept.setParentId(dto.getParentId());
        }
        if (dto.getOrderNum() != null) {
            dept.setOrderNum(dto.getOrderNum());
        }
        dept.setLeader(dto.getLeader());
        dept.setPhone(dto.getPhone());
        dept.setEmail(dto.getEmail());
        if (dto.getStatus() != null) {
            dept.setStatus(dto.getStatus());
        }
        dept.setAreaId(dto.getAreaId());
        dept.setDeptCode(dto.getDeptCode());
        dept.setDeptType(dto.getDeptType());
        dept.setDeptGrade(dto.getDeptGrade());
        dept.setAddress(dto.getAddress());
        dept.setZipCode(dto.getZipCode());
        dept.setFax(dto.getFax());
        if (dto.getUseable() != null) {
            dept.setUseable(dto.getUseable());
        }
        dept.setPrimaryPersonId(dto.getPrimaryPersonId());
        dept.setDeputyPersonId(dto.getDeputyPersonId());
        dept.setReceiver(dto.getReceiver());
        dept.setIsPartyDept(dto.getIsPartyDept());
        dept.setCopyTitle(dto.getCopyTitle());
        dept.setUpdateBy("admin");
        dept.setUpdateTime(LocalDateTime.now());
        
        deptMapper.updateById(dept);
        
        log.info("更新部门成功: deptId={}, deptName={}", deptId, dept.getDeptName());
        return dept;
    }

    /**
     * 删除部门
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long deptId) {
        SysDeptEntity dept = deptMapper.selectById(deptId);
        if (dept == null) {
            throw new IllegalArgumentException("部门不存在");
        }
        
        // 检查是否有子部门
        if (deptMapper.hasChildByDeptId(deptId) > 0) {
            throw new IllegalArgumentException("存在子部门，不能删除");
        }
        
        // 检查部门是否被用户使用
        if (deptMapper.checkDeptExistUser(deptId) > 0) {
            throw new IllegalArgumentException("部门已被用户使用，不能删除");
        }
        
        // 检查部门是否被角色使用
        if (deptMapper.checkDeptExistRole(deptId) > 0) {
            throw new IllegalArgumentException("部门已被角色使用，不能删除");
        }
        
        // 逻辑删除部门
        deptMapper.deleteByDeptId(deptId);
        
        log.info("删除部门成功: deptId={}", deptId);
    }

    /**
     * 批量删除部门
     */
    @Transactional(rollbackFor = Exception.class)
    public int deleteBatch(String ids) {
        int count = deptMapper.deleteByDeptIds(
                java.util.Arrays.stream(ids.split(","))
                        .map(Long::parseLong)
                        .toList()
        );
        
        log.info("批量删除部门成功: ids={}, count={}", ids, count);
        return count;
    }

    /**
     * 构建部门树
     */
    private List<SysDeptEntity> buildDeptTree(List<SysDeptEntity> allDepts, Long parentId) {
        List<SysDeptEntity> tree = new ArrayList<>();
        for (SysDeptEntity dept : allDepts) {
            if (dept.getParentId().equals(parentId)) {
                List<SysDeptEntity> children = buildDeptTree(allDepts, dept.getDeptId());
                dept.setChildren(children);
                dept.setHasChildren(!children.isEmpty());
                tree.add(dept);
            }
        }
        return tree;
    }

    /**
     * 更新子部门的祖级列表
     */
    private void updateChildrenAncestors(Long parentId, String newAncestors) {
        List<SysDeptEntity> children = deptMapper.selectByParentId(parentId);
        for (SysDeptEntity child : children) {
            child.setAncestors(newAncestors + "," + child.getAncestors().substring(
                    child.getAncestors().indexOf("," + parentId) + 1));
            deptMapper.updateById(child);
            updateChildrenAncestors(child.getDeptId(), newAncestors);
        }
    }
}
