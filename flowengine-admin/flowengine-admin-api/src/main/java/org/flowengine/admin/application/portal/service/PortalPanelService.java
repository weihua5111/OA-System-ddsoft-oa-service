package org.flowengine.admin.application.portal.service;

import org.flowengine.admin.application.portal.dto.PortalPanelSaveDTO;
import org.flowengine.admin.application.portal.vo.HomePanelDataVO;
import org.flowengine.admin.domain.entity.PortalPanelEntity;

import java.util.List;

/**
 * 门户面板服务接口
 */
public interface PortalPanelService {

    /**
     * 获取所有启用的面板
     */
    List<PortalPanelEntity> getEnabledPanels();

    /**
     * 获取所有面板
     */
    List<PortalPanelEntity> getAllPanels();

    /**
     * 根据分类获取面板
     */
    List<PortalPanelEntity> getPanelsByCategory(String category);

    /**
     * 根据编码获取面板
     */
    PortalPanelEntity getPanelByCode(String panelCode);

    /**
     * 根据ID获取面板
     */
    PortalPanelEntity getPanelById(String id);

    /**
     * 保存面板
     */
    boolean savePanel(PortalPanelSaveDTO dto);

    /**
     * 删除面板
     */
    boolean deletePanel(String id);

    /**
     * 更新面板状态
     */
    boolean updatePanelStatus(String id, String status);

    /**
     * 初始化默认面板
     */
    void initDefaultPanels();

    /**
     * 获取首页面板数据
     */
    HomePanelDataVO getHomePanelData(Long userId, String layoutType);
}
