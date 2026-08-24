package org.flowengine.panel.service;

import org.flowengine.panel.domain.entity.PanelItem;
import org.flowengine.panel.domain.vo.PanelItemVo;

import java.util.List;

/**
 * 面板项Service接口
 *
 * @author 陈伟华
 */
public interface IPanelItemService {

    /**
     * 根据面板配置ID查询面板项列表
     *
     * @param configId 面板配置ID
     * @return 面板项列表
     */
    List<PanelItemVo> selectPanelItemListByConfigId(String configId);

    /**
     * 查询面板项详情
     *
     * @param id 主键ID
     * @return 面板项
     */
    PanelItemVo selectPanelItemById(String id);

    /**
     * 新增面板项
     *
     * @param panelItem 面板项
     * @return 结果
     */
    int insertPanelItem(PanelItem panelItem);

    /**
     * 修改面板项
     *
     * @param panelItem 面板项
     * @return 结果
     */
    int updatePanelItem(PanelItem panelItem);

    /**
     * 删除面板项
     *
     * @param id 主键ID
     * @return 结果
     */
    int deletePanelItemById(String id);

    /**
     * 批量删除面板项
     *
     * @param ids 主键ID列表
     * @return 结果
     */
    int deletePanelItemByIds(List<String> ids);

    /**
     * 批量更新排序
     *
     * @param items 面板项列表
     * @return 结果
     */
    int updateSortOrder(List<PanelItem> items);

    /**
     * 更新面板项位置
     *
     * @param id 主键ID
     * @param positionX X坐标
     * @param positionY Y坐标
     * @return 结果
     */
    int updatePosition(String id, Integer positionX, Integer positionY);

    /**
     * 切换显示状态
     *
     * @param id 主键ID
     * @return 结果
     */
    int toggleVisible(String id);

    /**
     * 批量新增面板项
     *
     * @param items 面板项列表
     * @return 结果
     */
    int batchInsertPanelItem(List<PanelItem> items);
}
