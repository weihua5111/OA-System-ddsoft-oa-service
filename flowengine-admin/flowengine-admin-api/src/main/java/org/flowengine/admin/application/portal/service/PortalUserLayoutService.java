package org.flowengine.admin.application.portal.service;

import org.flowengine.admin.application.portal.dto.PortalUserLayoutSaveDTO;
import org.flowengine.admin.domain.entity.PortalUserLayoutEntity;

import java.util.List;

/**
 * 门户用户布局服务接口
 */
public interface PortalUserLayoutService {

    /**
     * 获取用户所有布局
     */
    List<PortalUserLayoutEntity> getUserLayouts(Long userId);

    /**
     * 根据ID获取布局
     */
    PortalUserLayoutEntity getLayoutById(String id);

    /**
     * 保存布局
     */
    boolean saveLayout(PortalUserLayoutSaveDTO dto);

    /**
     * 快速保存布局配置
     */
    boolean saveLayoutConfig(String id, Long userId, String layoutType, String layoutConfig);

    /**
     * 删除布局
     */
    boolean deleteLayout(String id);

    /**
     * 设置默认布局
     */
    boolean setDefaultLayout(String id, Long userId, String layoutType);

    /**
     * 初始化用户默认布局
     */
    void initUserLayout(Long userId);
}
