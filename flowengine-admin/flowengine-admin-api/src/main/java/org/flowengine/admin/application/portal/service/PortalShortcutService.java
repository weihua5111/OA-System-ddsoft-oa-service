package org.flowengine.admin.application.portal.service;

import org.flowengine.admin.application.portal.dto.PortalShortcutSaveDTO;
import org.flowengine.admin.domain.entity.PortalShortcutEntity;

import java.util.List;

/**
 * 门户快捷方式服务接口
 */
public interface PortalShortcutService {

    /**
     * 获取用户快捷方式
     */
    List<PortalShortcutEntity> getUserShortcuts(Long userId);

    /**
     * 根据ID获取快捷方式
     */
    PortalShortcutEntity getShortcutById(String id);

    /**
     * 保存快捷方式
     */
    boolean saveShortcut(PortalShortcutSaveDTO dto);

    /**
     * 删除快捷方式
     */
    boolean deleteShortcut(String id);

    /**
     * 批量删除快捷方式
     */
    boolean deleteShortcuts(List<String> ids);

    /**
     * 批量保存快捷方式
     */
    boolean batchSaveShortcuts(Long userId, List<PortalShortcutSaveDTO> shortcuts);

    /**
     * 获取系统预定义快捷方式
     */
    List<PortalShortcutEntity> getSystemShortcuts();
}
