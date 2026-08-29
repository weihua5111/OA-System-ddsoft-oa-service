package org.flowengine.panel.mapper;

import org.flowengine.panel.domain.entity.PanelTemplate;
import org.flowengine.panel.domain.vo.PanelTemplateVo;
import org.flowengine.common.result.PageResult;
import org.flowengine.common.mybatis.core.mapper.BaseMapperPlus;
import org.flowengine.panel.domain.bo.PanelConfigBo;

/**
 * 面板模板Mapper接口
 *
 * @author 陈伟华
 */
public interface PanelTemplateMapper extends BaseMapperPlus<PanelTemplate, PanelTemplateVo> {

    /**
     * 分页查询面板模板
     *
     * @param bo 查询条件
     * @return 分页结果
     */
    PageResult<PanelTemplateVo> selectPagePanelTemplateList(PanelConfigBo bo);

    /**
     * 查询面板模板详情
     *
     * @param id 主键ID
     * @return 面板模板详情
     */
    PanelTemplateVo selectPanelTemplateById(String id);

    /**
     * 根据分类查询模板
     *
     * @param category 分类
     * @return 模板列表
     */
    java.util.List<PanelTemplate> selectByCategory(String category);

    /**
     * 查询推荐模板
     *
     * @return 推荐模板列表
     */
    java.util.List<PanelTemplate> selectRecommendTemplates();

    /**
     * 根据模板编码查询
     *
     * @param templateCode 模板编码
     * @return 模板
     */
    PanelTemplate selectByTemplateCode(String templateCode);
}
