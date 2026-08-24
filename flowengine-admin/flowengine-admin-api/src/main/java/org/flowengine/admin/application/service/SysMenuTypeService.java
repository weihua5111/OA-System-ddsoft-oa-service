package org.flowengine.admin.application.service;

import org.flowengine.admin.domain.entity.SysMenuType;

import java.util.List;

/**
 * 菜单类型服务接口
 *
 * @author 陈伟华
 */
public interface SysMenuTypeService {

    /**
     * 获取所有菜单类型
     */
    List<SysMenuType> list();

    /**
     * 获取所有菜单类型（包括禁用的）
     */
    List<SysMenuType> getAllMenuTypes();

    /**
     * 获取已启用的菜单类型
     */
    List<SysMenuType> getNormalMenuTypes();

    /**
     * 根据ID获取菜单类型
     */
    SysMenuType getById(Long id);

    /**
     * 根据ID获取菜单类型
     */
    SysMenuType getMenuTypeById(Long id);

    /**
     * 获取默认菜单类型
     */
    SysMenuType getDefaultMenuType();

    /**
     * 根据标识获取菜单类型
     */
    SysMenuType getByCode(String code);

    /**
     * 检查名称唯一性
     */
    boolean checkNameUnique(String name, Long excludeId);

    /**
     * 添加菜单类型
     */
    boolean addMenuType(SysMenuType menuType);

    /**
     * 更新菜单类型
     */
    boolean updateMenuType(SysMenuType menuType);

    /**
     * 删除菜单类型
     */
    boolean deleteMenuType(Long id);

    /**
     * 批量删除菜单类型
     */
    boolean deleteMenuTypes(List<Long> ids);

    /**
     * 设置默认菜单类型
     */
    boolean setDefault(Long id);

    /**
     * 复制菜单类型
     */
    Long copyMenuType(Long sourceId, String newName);
}
