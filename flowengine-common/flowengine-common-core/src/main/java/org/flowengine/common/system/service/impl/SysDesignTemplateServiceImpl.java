package org.flowengine.common.system.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.system.domain.bo.SysDesignTemplateBo;
import org.flowengine.common.system.domain.bo.SysDesignTemplateCollectBo;
import org.flowengine.common.system.domain.vo.SysDesignTemplateVo;
import org.flowengine.common.system.domain.vo.SysDesignTemplateCategoryVo;
import org.flowengine.common.system.service.ISysDesignTemplateService;

import java.util.ArrayList;
import java.util.List;

@Slf4j
public class SysDesignTemplateServiceImpl implements ISysDesignTemplateService {

    @Override
    public SysDesignTemplateVo selectDesignTemplateById(Long templateId) {
        return null;
    }

    @Override
    public List<SysDesignTemplateVo> selectDesignTemplateList(SysDesignTemplateVo vo) {
        return List.of();
    }

    @Override
    public int insertDesignTemplate(SysDesignTemplateBo bo) {
        return 0;
    }

    @Override
    public int updateDesignTemplate(SysDesignTemplateBo bo) {
        return 0;
    }

    @Override
    public int deleteDesignTemplateById(Long templateId) {
        return 0;
    }

    @Override
    public R<SysDesignTemplateVo> getById(String id) {
        return R.ok();
    }

    @Override
    public R<Void> deleteById(String id) {
        return R.ok();
    }

    @Override
    public R<List<SysDesignTemplateVo>> getPublicTemplates() {
        return R.ok(new ArrayList<>());
    }

    @Override
    public R<List<SysDesignTemplateVo>> getMyTemplates() {
        return R.ok(new ArrayList<>());
    }

    @Override
    public R<SysDesignTemplateVo> save(SysDesignTemplateBo bo) {
        return R.fail("模板保存功能暂未实现");
    }

    @Override
    public R<Void> toggleCollect(SysDesignTemplateCollectBo bo) {
        return R.fail("模板收藏功能暂未实现");
    }

    @Override
    public R<List<SysDesignTemplateVo>> getCollectedTemplates() {
        return R.ok(new ArrayList<>());
    }

    @Override
    public R<List<SysDesignTemplateCategoryVo>> getCategories() {
        return R.ok(new ArrayList<>());
    }

    @Override
    public R<List<SysDesignTemplateVo>> queryPage(SysDesignTemplateBo bo) {
        return R.ok(new ArrayList<>());
    }

    @Override
    public R<SysDesignTemplateVo> useTemplate(String templateId) {
        return R.fail("使用模板功能暂未实现");
    }
}
