package org.flowengine.common.system.service;

import org.flowengine.common.core.domain.R;
import org.flowengine.common.system.domain.bo.SysDesignTemplateBo;
import org.flowengine.common.system.domain.bo.SysDesignTemplateCollectBo;
import org.flowengine.common.system.domain.vo.SysDesignTemplateCategoryVo;
import org.flowengine.common.system.domain.vo.SysDesignTemplateVo;

import java.util.List;

public interface ISysDesignTemplateService {

    SysDesignTemplateVo selectDesignTemplateById(Long templateId);

    List<SysDesignTemplateVo> selectDesignTemplateList(SysDesignTemplateVo vo);

    int insertDesignTemplate(SysDesignTemplateBo bo);

    int updateDesignTemplate(SysDesignTemplateBo bo);

    int deleteDesignTemplateById(Long templateId);

    R<SysDesignTemplateVo> getById(String id);

    R<Void> deleteById(String id);

    /**
     * 获取公开模板列表
     */
    R<List<SysDesignTemplateVo>> getPublicTemplates();

    /**
     * 获取我的模板列表
     */
    R<List<SysDesignTemplateVo>> getMyTemplates();

    /**
     * 保存模板
     */
    R<SysDesignTemplateVo> save(SysDesignTemplateBo bo);

    /**
     * 收藏/取消收藏模板
     */
    R<Void> toggleCollect(SysDesignTemplateCollectBo bo);

    /**
     * 获取收藏的模板列表
     */
    R<List<SysDesignTemplateVo>> getCollectedTemplates();

    /**
     * 获取模板分类列表
     */
    R<List<SysDesignTemplateCategoryVo>> getCategories();

    /**
     * 分页查询模板（支持权限过滤）
     */
    R<List<SysDesignTemplateVo>> queryPage(SysDesignTemplateBo bo);

    /**
     * 使用模板
     */
    R<SysDesignTemplateVo> useTemplate(String templateId);
}
