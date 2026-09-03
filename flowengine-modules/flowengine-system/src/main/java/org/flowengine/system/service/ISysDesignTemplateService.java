package org.flowengine.system.service;

import org.flowengine.common.core.domain.R;
import org.flowengine.system.domain.bo.SysDesignTemplateBo;
import org.flowengine.system.domain.bo.SysDesignTemplateCollectBo;
import org.flowengine.system.domain.vo.PageResultVo;
import org.flowengine.system.domain.vo.SysDesignTemplateCategoryVo;
import org.flowengine.system.domain.vo.SysDesignTemplateVo;

import java.util.List;

/**
 * 设计模板服务接口
 *
 * @author 陈伟华
 */
public interface ISysDesignTemplateService {

    /**
     * 保存模板
     */
    R<SysDesignTemplateVo> save(SysDesignTemplateBo bo);

    /**
     * 获取模板详情
     */
    R<SysDesignTemplateVo> getById(String id);

    /**
     * 删除模板
     */
    R<Void> deleteById(String id);

    /**
     * 获取我的模板列表
     */
    R<List<SysDesignTemplateVo>> getMyTemplates();

    /**
     * 获取公开模板列表
     */
    R<List<SysDesignTemplateVo>> getPublicTemplates();

    /**
     * 收藏模板
     */
    R<Void> collect(SysDesignTemplateCollectBo bo);

    /**
     * 取消收藏模板
     */
    R<Void> uncollect(String templateId);

    /**
     * 切换收藏状态
     */
    R<Void> toggleCollect(SysDesignTemplateCollectBo bo);

    /**
     * 获取我收藏的模板列表
     */
    R<List<SysDesignTemplateVo>> getMyCollectedTemplates();

    /**
     * 获取收藏的模板列表
     */
    R<List<SysDesignTemplateVo>> getCollectedTemplates();

    /**
     * 使用模板（增加使用次数）
     */
    R<SysDesignTemplateVo> useTemplate(String id);

    /**
     * 获取模板分类列表
     */
    R<List<SysDesignTemplateCategoryVo>> getCategories();

    /**
     * 分页查询模板（支持权限过滤）
     */
    R<PageResultVo<SysDesignTemplateVo>> queryPage(SysDesignTemplateBo bo);
}