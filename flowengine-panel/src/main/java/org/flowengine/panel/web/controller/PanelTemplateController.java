package org.flowengine.panel.web.controller;

import org.flowengine.common.result.R;
import org.flowengine.common.result.PageResult;
import org.flowengine.common.mybatis.core.page.PageQuery;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.common.log.annotation.Log;
import org.flowengine.common.log.enums.BusinessType;
import cn.dev33.satoken.annotation.SaCheckPermission;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.panel.domain.bo.PanelConfigBo;
import org.flowengine.panel.domain.entity.PanelTemplate;
import org.flowengine.panel.domain.vo.PanelTemplateVo;
import org.flowengine.panel.service.IPanelTemplateService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 面板模板控制器
 *
 * @author 陈伟华
 */
@RestController
@RequestMapping("/panel/template")
public class PanelTemplateController {

    private final IPanelTemplateService panelTemplateService;

    public PanelTemplateController(IPanelTemplateService panelTemplateService) {
        this.panelTemplateService = panelTemplateService;
    }

    /**
     * 获取模板列表
     */
    @GetMapping("/list")
    @SaCheckPermission("panel:template:list")
    public TableDataInfo<PanelTemplateVo> list(PanelConfigBo bo, PageQuery pageQuery) {
        PageResult<PanelTemplateVo> pageResult = panelTemplateService.selectPagePanelTemplateList(bo);
        return new TableDataInfo<>(pageResult.getList(), pageResult.getTotal());
    }

    /**
     * 获取模板详情
     */
    @GetMapping("/{id}")
    @SaCheckPermission("panel:template:query")
    public R<PanelTemplateVo> getInfo(@PathVariable("id") String id) {
        return R.ok(panelTemplateService.selectPanelTemplateById(id));
    }

    /**
     * 新增模板
     */
    @Log(title = "面板模板", businessType = BusinessType.INSERT)
    @PostMapping
    @SaCheckPermission("panel:template:add")
    public R<Void> add(@RequestBody PanelTemplate template) {
        template.setCreateBy(LoginHelper.getUsername());
        panelTemplateService.insertPanelTemplate(template);
        return R.ok();
    }

    /**
     * 修改模板
     */
    @Log(title = "面板模板", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}")
    @SaCheckPermission("panel:template:edit")
    public R<Void> edit(@PathVariable("id") String id, @RequestBody PanelTemplate template) {
        template.setId(id);
        template.setUpdateBy(LoginHelper.getUsername());
        panelTemplateService.updatePanelTemplate(template);
        return R.ok();
    }

    /**
     * 删除模板
     */
    @Log(title = "面板模板", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    @SaCheckPermission("panel:template:remove")
    public R<Void> remove(@PathVariable("ids") List<String> ids) {
        panelTemplateService.deletePanelTemplateByIds(ids);
        return R.ok();
    }

    /**
     * 发布模板
     */
    @Log(title = "面板模板", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/publish")
    @SaCheckPermission("panel:template:edit")
    public R<Void> publish(@PathVariable("id") String id) {
        panelTemplateService.publishTemplate(id);
        return R.ok();
    }

    /**
     * 应用模板到我的面板
     */
    @Log(title = "面板模板", businessType = BusinessType.UPDATE)
    @PostMapping("/apply/{templateId}")
    @SaCheckPermission("panel:settings:add")
    public R<String> applyTemplate(@PathVariable("templateId") String templateId) {
        Long userId = LoginHelper.getUserId();
        String configId = panelTemplateService.applyTemplate(templateId, userId);
        return R.ok(configId, "应用成功");
    }

    /**
     * 按分类获取模板
     */
    @GetMapping("/category/{category}")
    @SaCheckPermission("panel:template:list")
    public R<List<PanelTemplate>> getByCategory(@PathVariable("category") String category) {
        return R.ok(panelTemplateService.selectByCategory(category));
    }

    /**
     * 获取推荐模板
     */
    @GetMapping("/recommend")
    @SaCheckPermission("panel:template:list")
    public R<List<PanelTemplate>> getRecommend() {
        return R.ok(panelTemplateService.selectRecommendTemplates());
    }
}
