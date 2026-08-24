package org.flowengine.admin.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.domain.entity.SysDesktopConfig;
import org.flowengine.admin.domain.entity.SysDesktopMenu;
import org.flowengine.admin.domain.entity.SysDesktopToolbar;
import org.flowengine.admin.infrastructure.mapper.SysDesktopMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 桌面配置服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysDesktopService {

    private final SysDesktopMapper desktopMapper;

    // ==================== 桌面配置 ====================

    /**
     * 获取所有桌面配置
     */
    public List<SysDesktopConfig> getAllConfigs() {
        return desktopMapper.selectAllConfigs();
    }

    /**
     * 获取所有正常状态的桌面配置
     */
    public List<SysDesktopConfig> getNormalConfigs() {
        return desktopMapper.selectNormalConfigs();
    }

    /**
     * 根据ID获取桌面配置
     */
    public SysDesktopConfig getConfigById(Long configId) {
        return desktopMapper.selectConfigById(configId);
    }

    /**
     * 新增桌面配置
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean addConfig(SysDesktopConfig config) {
        config.setDelFlag("0");
        config.setCreateTime(LocalDateTime.now());
        return desktopMapper.insert(config) > 0;
    }

    /**
     * 更新桌面配置
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateConfig(SysDesktopConfig config) {
        config.setUpdateTime(LocalDateTime.now());
        return desktopMapper.updateById(config) > 0;
    }

    /**
     * 删除桌面配置
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteConfig(Long configId) {
        // 删除菜单
        desktopMapper.deleteMenusByConfigId(configId);
        // 删除工具栏
        desktopMapper.deleteToolbarsByConfigId(configId);
        // 删除配置
        return desktopMapper.deleteConfigById(configId) > 0;
    }

    // ==================== 桌面菜单 ====================

    /**
     * 根据配置ID获取桌面菜单
     */
    public List<SysDesktopMenu> getMenusByConfigId(Long configId) {
        return desktopMapper.selectMenusByConfigId(configId);
    }

    /**
     * 根据ID获取桌面菜单
     */
    public SysDesktopMenu getMenuById(Long menuId) {
        return desktopMapper.selectMenuById(menuId);
    }

    /**
     * 新增桌面菜单
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean addMenu(SysDesktopMenu menu) {
        menu.setDelFlag("0");
        menu.setCreateTime(LocalDateTime.now());
        return desktopMapper.insert(menu) > 0;
    }

    /**
     * 更新桌面菜单
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateMenu(SysDesktopMenu menu) {
        menu.setUpdateTime(LocalDateTime.now());
        return desktopMapper.updateById(menu) > 0;
    }

    /**
     * 删除桌面菜单
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteMenu(Long menuId) {
        return desktopMapper.deleteMenuById(menuId) > 0;
    }

    // ==================== 桌面工具栏 ====================

    /**
     * 根据配置ID获取工具栏
     */
    public List<SysDesktopToolbar> getToolbarsByConfigId(Long configId) {
        return desktopMapper.selectToolbarsByConfigId(configId);
    }

    /**
     * 根据ID获取工具栏
     */
    public SysDesktopToolbar getToolbarById(Long toolbarId) {
        return desktopMapper.selectToolbarById(toolbarId);
    }

    /**
     * 新增工具栏
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean addToolbar(SysDesktopToolbar toolbar) {
        toolbar.setDelFlag("0");
        toolbar.setCreateTime(LocalDateTime.now());
        return desktopMapper.insert(toolbar) > 0;
    }

    /**
     * 更新工具栏
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateToolbar(SysDesktopToolbar toolbar) {
        toolbar.setUpdateTime(LocalDateTime.now());
        return desktopMapper.updateById(toolbar) > 0;
    }

    /**
     * 删除工具栏
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteToolbar(Long toolbarId) {
        return desktopMapper.deleteToolbarById(toolbarId) > 0;
    }
}
