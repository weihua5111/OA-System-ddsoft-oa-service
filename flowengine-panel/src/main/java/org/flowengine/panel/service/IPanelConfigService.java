package org.flowengine.panel.service;

import org.flowengine.common.result.PageResult;
import org.flowengine.panel.domain.bo.PanelConfigBo;
import org.flowengine.panel.domain.entity.PanelConfig;
import org.flowengine.panel.domain.vo.PanelConfigVo;
import org.flowengine.panel.domain.vo.PanelItemVo;

import java.util.List;
import java.util.Map;

/**
 * 面板配置Service接口
 *
 * @author 陈伟华
 */
public interface IPanelConfigService {

    /**
     * 分页查询面板配置
     *
     * @param bo 查询条件
     * @return 分页结果
     */
    PageResult<PanelConfigVo> selectPagePanelConfigList(PanelConfigBo bo);

    /**
     * 查询面板配置详情
     *
     * @param id 主键ID
     * @return 面板配置
     */
    PanelConfigVo selectPanelConfigById(String id);

    /**
     * 新增面板配置
     *
     * @param panelConfig 面板配置
     * @return 结果
     */
    int insertPanelConfig(PanelConfig panelConfig);

    /**
     * 修改面板配置
     *
     * @param panelConfig 面板配置
     * @return 结果
     */
    int updatePanelConfig(PanelConfig panelConfig);

    /**
     * 删除面板配置
     *
     * @param id 主键ID
     * @return 结果
     */
    int deletePanelConfigById(String id);

    /**
     * 批量删除面板配置
     *
     * @param ids 主键ID列表
     * @return 结果
     */
    int deletePanelConfigByIds(List<String> ids);

    /**
     * 复制面板配置
     *
     * @param id 主键ID
     * @param userId 用户ID
     * @return 新面板ID
     */
    String copyPanelConfig(String id, Long userId);

    /**
     * 设为默认面板
     *
     * @param id 主键ID
     * @param userId 用户ID
     * @return 结果
     */
    int setDefaultPanel(String id, Long userId);

    /**
     * 获取当前用户生效的面板配置
     *
     * @param userId 用户ID
     * @param configType 配置类型
     * @return 生效的面板配置
     */
    PanelConfig getEffectivePanel(Long userId, Integer configType);

    /**
     * 获取面板配置及其包含的面板项
     *
     * @param id 主键ID
     * @return 面板配置(含面板项列表)
     */
    Map<String, Object> getPanelWithItems(String id);

    /**
     * 导出面板配置
     *
     * @param id 主键ID
     * @return 面板配置JSON
     */
    String exportPanelConfig(String id);

    /**
     * 导入面板配置
     *
     * @param panelConfigJson 面板配置JSON
     * @param userId 用户ID
     * @return 导入结果
     */
    Map<String, Object> importPanelConfig(String panelConfigJson, Long userId);
}
