package org.flowengine.panel.mapper;

import org.flowengine.panel.domain.entity.PanelItem;
import org.flowengine.panel.domain.vo.PanelItemVo;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;

/**
 * 面板项Mapper接口
 *
 * @author 陈伟华
 */
public interface PanelItemMapper extends BaseMapperPlus<PanelItem, PanelItemVo> {

    /**
     * 根据面板配置ID查询面板项列表
     *
     * @param configId 面板配置ID
     * @return 面板项列表
     */
    java.util.List<PanelItemVo> selectPanelItemListByConfigId(String configId);

    /**
     * 查询面板项详情
     *
     * @param id 主键ID
     * @return 面板项详情
     */
    PanelItemVo selectPanelItemById(String id);

    /**
     * 批量查询面板项
     *
     * @param configIds 面板配置ID列表
     * @return 面板项列表
     */
    java.util.List<PanelItem> selectPanelItemListByConfigIds(java.util.List<String> configIds);
}
