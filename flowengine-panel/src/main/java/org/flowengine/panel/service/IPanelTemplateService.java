package org.flowengine.panel.service;

import org.flowengine.common.result.PageResult;
import org.flowengine.panel.domain.bo.PanelConfigBo;
import org.flowengine.panel.domain.entity.PanelTemplate;
import org.flowengine.panel.domain.vo.PanelTemplateVo;

import java.util.List;

/**
 * 面板模板Service接口
 *
 * @author 陈伟华
 */
public interface IPanelTemplateService {

    /**
     * 分页查询面板模板
     *
     * @param bo 查询条件
     * @return 分页结果
     */
    PageResult<PanelTemplateVo> selectPagePanelTemplateList(PanelConfigBo bo);

    /**
     * 查询模板详情
     *
     * @param id 主键ID
     * @return 模板
     */
    PanelTemplateVo selectPanelTemplateById(String id);

    /**
     * 新增模板
     *
     * @param template 模板
     * @return 结果
     */
    int insertPanelTemplate(PanelTemplate template);

    /**
     * 修改模板
     *
     * @param template 模板
     * @return 结果
     */
    int updatePanelTemplate(PanelTemplate template);

    /**
     * 删除模板
     *
     * @param id 主键ID
     * @return 结果
     */
    int deletePanelTemplateById(String id);

    /**
     * 批量删除模板
     *
     * @param ids 主键ID列表
     * @return 结果
     */
    int deletePanelTemplateByIds(List<String> ids);

    /**
     * 发布模板
     *
     * @param id 主键ID
     * @return 结果
     */
    int publishTemplate(String id);

    /**
     * 应用模板到我的面板
     *
     * @param templateId 模板ID
     * @param userId 用户ID
     * @return 新建的面板配置ID
     */
    String applyTemplate(String templateId, Long userId);

    /**
     * 按分类获取模板
     *
     * @param category 分类
     * @return 模板列表
     */
    List<PanelTemplate> selectByCategory(String category);

    /**
     * 获取推荐模板
     *
     * @return 推荐模板列表
     */
    List<PanelTemplate> selectRecommendTemplates();
}
