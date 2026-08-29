package org.flowengine.panel.web.controller;

import cn.hutool.core.util.StrUtil;
import org.flowengine.common.result.R;
import org.flowengine.common.result.PageResult;
import org.flowengine.common.mybatis.core.page.PageQuery;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.common.log.annotation.Log;
import org.flowengine.common.log.enums.BusinessType;
import cn.dev33.satoken.annotation.SaCheckPermission;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.panel.domain.bo.PanelConfigBo;
import org.flowengine.panel.domain.entity.PanelConfig;
import org.flowengine.panel.domain.vo.PanelConfigVo;
import org.flowengine.panel.service.IPanelConfigService;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * 面板配置控制器
 *
 * @author 陈伟华
 */
@RestController
@RequestMapping("/panel/config")
public class PanelConfigController {

    private final IPanelConfigService panelConfigService;

    public PanelConfigController(IPanelConfigService panelConfigService) {
        this.panelConfigService = panelConfigService;
    }

    /**
     * 获取面板配置列表
     */
    @GetMapping("/list")
    @SaCheckPermission("panel:settings:list")
    public TableDataInfo<PanelConfigVo> list(PanelConfigBo bo, PageQuery pageQuery) {
        PageResult<PanelConfigVo> pageResult = panelConfigService.selectPagePanelConfigList(bo);
        return new TableDataInfo<>(pageResult.getList(), pageResult.getTotal());
    }

    /**
     * 获取面板配置详情
     */
    @GetMapping("/{id}")
    @SaCheckPermission("panel:settings:query")
    public R<PanelConfigVo> getInfo(@PathVariable("id") String id) {
        return R.ok(panelConfigService.selectPanelConfigById(id));
    }

    /**
     * 获取当前用户生效的面板
     */
    @GetMapping("/effective")
    public R<PanelConfig> getEffectivePanel(
            @RequestParam(value = "configType", required = false, defaultValue = "1") Integer configType) {
        Long userId = LoginHelper.getUserId();
        PanelConfig config = panelConfigService.getEffectivePanel(userId, configType);
        return R.ok(config);
    }

    /**
     * 获取面板配置(含面板项)
     */
    @GetMapping("/withItems/{id}")
    @SaCheckPermission("panel:settings:query")
    public R<Map<String, Object>> getPanelWithItems(@PathVariable("id") String id) {
        return R.ok(panelConfigService.getPanelWithItems(id));
    }

    /**
     * 新增面板配置
     */
    @Log(title = "面板配置", businessType = BusinessType.INSERT)
    @PostMapping
    @SaCheckPermission("panel:settings:add")
    public R<Void> add(@RequestBody PanelConfig panelConfig) {
        panelConfig.setCreateBy(LoginHelper.getUsername());
        Long userId = LoginHelper.getUserId();
        if (userId != null) {
            panelConfig.setUserId(userId);
        }
        panelConfigService.insertPanelConfig(panelConfig);
        return R.ok();
    }

    /**
     * 修改面板配置
     */
    @Log(title = "面板配置", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}")
    @SaCheckPermission("panel:settings:edit")
    public R<Void> edit(@PathVariable("id") String id, @RequestBody PanelConfig panelConfig) {
        panelConfig.setId(id);
        panelConfig.setUpdateBy(LoginHelper.getUsername());
        panelConfigService.updatePanelConfig(panelConfig);
        return R.ok();
    }

    /**
     * 删除面板配置
     */
    @Log(title = "面板配置", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    @SaCheckPermission("panel:settings:remove")
    public R<Void> remove(@PathVariable("ids") List<String> ids) {
        panelConfigService.deletePanelConfigByIds(ids);
        return R.ok();
    }

    /**
     * 复制面板配置
     */
    @Log(title = "面板配置", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/copy")
    @SaCheckPermission("panel:settings:edit")
    public R<String> copy(@PathVariable("id") String id) {
        Long userId = LoginHelper.getUserId();
        String newId = panelConfigService.copyPanelConfig(id, userId);
        return R.ok(newId, "复制成功");
    }

    /**
     * 设为默认面板
     */
    @Log(title = "面板配置", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/default")
    @SaCheckPermission("panel:settings:edit")
    public R<Void> setDefault(@PathVariable("id") String id) {
        Long userId = LoginHelper.getUserId();
        panelConfigService.setDefaultPanel(id, userId);
        return R.ok();
    }

    /**
     * 导入面板配置
     */
    @Log(title = "面板配置", businessType = BusinessType.IMPORT)
    @PostMapping("/import")
    @SaCheckPermission("panel:settings:import")
    public R<Map<String, Object>> importData(MultipartFile file) throws Exception {
        if (!file.getOriginalFilename().endsWith(".json")) {
            return R.fail("请上传JSON格式文件");
        }
        String content = new String(file.getBytes());
        Long userId = LoginHelper.getUserId();
        Map<String, Object> result = panelConfigService.importPanelConfig(content, userId);
        return R.ok(result);
    }

    /**
     * 导出面板配置
     */
    @Log(title = "面板配置", businessType = BusinessType.EXPORT)
    @GetMapping("/export/{id}")
    @SaCheckPermission("panel:settings:export")
    public R<String> export(@PathVariable("id") String id) {
        String json = panelConfigService.exportPanelConfig(id);
        return R.ok("导出成功", json);
    }
}
