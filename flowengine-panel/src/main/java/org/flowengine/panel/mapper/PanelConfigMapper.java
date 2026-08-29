package org.flowengine.panel.mapper;

import org.flowengine.panel.domain.bo.PanelConfigBo;
import org.flowengine.panel.domain.entity.PanelConfig;
import org.flowengine.panel.domain.vo.PanelConfigVo;
import org.flowengine.common.result.PageResult;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;

/**
 * 面板配置Mapper接口
 *
 * @author 陈伟华
 */
public interface PanelConfigMapper extends BaseMapperPlus<PanelConfig, PanelConfigVo> {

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
     * @return 面板配置详情
     */
    PanelConfigVo selectPanelConfigById(String id);

    /**
     * 根据用户ID和配置类型查询生效的面板
     *
     * @param userId 用户ID
     * @param configType 配置类型
     * @return 面板配置
     */
    PanelConfig selectEffectivePanel(Long userId, Integer configType);

    /**
     * 查询用户的默认面板
     *
     * @param userId 用户ID
     * @return 面板配置
     */
    PanelConfig selectUserDefaultPanel(Long userId);

    /**
     * 查询公共默认面板
     *
     * @param configType 配置类型
     * @return 面板配置
     */
    PanelConfig selectPublicDefaultPanel(Integer configType);

    /**
     * 根据配置编码查询
     *
     * @param configCode 配置编码
     * @return 面板配置
     */
    PanelConfig selectByConfigCode(String configCode);
}
