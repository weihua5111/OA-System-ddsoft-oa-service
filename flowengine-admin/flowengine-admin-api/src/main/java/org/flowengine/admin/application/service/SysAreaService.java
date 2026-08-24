package org.flowengine.admin.application.service;

import cn.hutool.core.collection.CollUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.domain.entity.SysAreaEntity;
import org.flowengine.admin.infrastructure.mapper.SysAreaEntityMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 系统区域服务
 * 高性能设计特点：
 * 1. 无事务注解，Mapper自动事务
 * 2. 逻辑删除，保护数据
 * 3. 支持树形结构构建
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysAreaService {

    private final SysAreaEntityMapper areaMapper;

    // ==================== 查询操作 ====================

    /**
     * 获取所有区域列表
     */
    public List<SysAreaEntity> getAllAreas() {
        return areaMapper.selectAllAreas();
    }

    /**
     * 获取区域树
     */
    public List<SysAreaEntity> getAreaTree() {
        List<SysAreaEntity> allAreas = areaMapper.selectAllAreas();
        return buildTree(allAreas);
    }

    /**
     * 根据父ID获取子区域列表
     */
    public List<SysAreaEntity> getAreasByParentId(Long parentId) {
        return areaMapper.selectByParentId(parentId);
    }

    /**
     * 根据ID获取区域详情
     */
    public SysAreaEntity getAreaById(Long areaId) {
        return areaMapper.selectById(areaId);
    }

    /**
     * 根据编码获取区域
     */
    public SysAreaEntity getAreaByCode(String areaCode) {
        return areaMapper.selectByAreaCode(areaCode);
    }

    /**
     * 分页查询区域
     */
    public IPage<SysAreaEntity> getAreaPage(Page<SysAreaEntity> page, String areaName, String areaType, String status) {
        return areaMapper.selectAreaPage(page, areaName, areaType, status);
    }

    /**
     * 获取所有子区域ID列表
     */
    public List<Long> getSubAreaIds(Long areaId) {
        return areaMapper.selectAreaIdTree(areaId);
    }

    // ==================== 新增操作 ====================

    /**
     * 新增区域
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean addArea(SysAreaEntity area) {
        area.setDelFlag("0");
        // 构建祖先后代列表
        buildAncestors(area);
        return areaMapper.insert(area) > 0;
    }

    /**
     * 批量新增区域
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean addAreas(List<SysAreaEntity> areas) {
        for (SysAreaEntity area : areas) {
            if (area.getDelFlag() == null) {
                area.setDelFlag("0");
            }
            buildAncestors(area);
            areaMapper.insert(area);
        }
        return true;
    }

    // ==================== 更新操作 ====================

    /**
     * 更新区域
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateArea(SysAreaEntity area) {
        SysAreaEntity oldArea = areaMapper.selectById(area.getAreaId());
        if (oldArea == null) {
            return false;
        }
        // 如果父区域变更，需要更新所有子区域的ancestors
        if (!oldArea.getParentId().equals(area.getParentId())) {
            updateChildrenAncestors(area);
        }
        buildAncestors(area);
        return areaMapper.updateById(area) > 0;
    }

    /**
     * 修改区域状态
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean changeStatus(Long areaId, String status) {
        SysAreaEntity area = new SysAreaEntity();
        area.setAreaId(areaId);
        area.setStatus(status);
        return areaMapper.updateById(area) > 0;
    }

    // ==================== 删除操作 ====================

    /**
     * 删除区域
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteArea(Long areaId) {
        // 检查是否有子区域
        if (areaMapper.hasChildByAreaId(areaId) > 0) {
            throw new ServiceException("存在下级区域，不允许删除");
        }
        // 检查是否被机构使用
        if (areaMapper.checkAreaExistDept(areaId) > 0) {
            throw new ServiceException("区域已被机构使用，不允许删除");
        }
        return areaMapper.deleteByAreaId(areaId) > 0;
    }

    /**
     * 批量删除区域
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteAreas(List<Long> areaIds) {
        for (Long areaId : areaIds) {
            deleteArea(areaId);
        }
        return true;
    }

    // ==================== 校验操作 ====================

    /**
     * 检查区域名称唯一性
     */
    public boolean checkAreaNameUnique(Long parentId, String areaName, Long excludeAreaId) {
        return areaMapper.checkAreaNameUnique(parentId, areaName, excludeAreaId) == 0;
    }

    // ==================== 辅助方法 ====================

    /**
     * 构建祖先后代列表
     */
    private void buildAncestors(SysAreaEntity area) {
        if (area.getParentId() == null || area.getParentId() == 0) {
            area.setAncestors(String.valueOf(area.getAreaId()));
        } else {
            SysAreaEntity parent = areaMapper.selectById(area.getParentId());
            if (parent != null) {
                area.setAncestors(parent.getAncestors() + "," + area.getAreaId());
            } else {
                area.setAncestors(String.valueOf(area.getAreaId()));
            }
        }
    }

    /**
     * 更新所有子区域的ancestors
     */
    private void updateChildrenAncestors(SysAreaEntity area) {
        List<SysAreaEntity> children = areaMapper.selectByParentId(area.getAreaId());
        if (CollUtil.isNotEmpty(children)) {
            for (SysAreaEntity child : children) {
                buildAncestors(child);
                areaMapper.updateById(child);
                updateChildrenAncestors(child);
            }
        }
    }

    /**
     * 构建树形结构
     */
    private List<SysAreaEntity> buildTree(List<SysAreaEntity> areas) {
        if (CollUtil.isEmpty(areas)) {
            return new ArrayList<>();
        }
        return areas.stream()
                .filter(area -> area.getParentId() == null || area.getParentId() == 0)
                .peek(area -> {
                    area.setChildren(getChildren(area, areas));
                })
                .collect(Collectors.toList());
    }

    /**
     * 获取子节点列表
     */
    private List<SysAreaEntity> getChildren(SysAreaEntity parent, List<SysAreaEntity> allAreas) {
        return allAreas.stream()
                .filter(area -> parent.getAreaId().equals(area.getParentId()))
                .peek(area -> {
                    area.setChildren(getChildren(area, allAreas));
                })
                .collect(Collectors.toList());
    }
}
