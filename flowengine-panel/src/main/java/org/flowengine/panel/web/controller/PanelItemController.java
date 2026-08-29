package org.flowengine.panel.web.controller;

import org.flowengine.common.result.R;
import org.flowengine.common.log.annotation.Log;
import org.flowengine.common.log.enums.BusinessType;
import cn.dev33.satoken.annotation.SaCheckPermission;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.panel.domain.entity.PanelItem;
import org.flowengine.panel.domain.vo.PanelItemVo;
import org.flowengine.panel.service.IPanelItemService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 面板项控制器
 *
 * @author 陈伟华
 */
@RestController
@RequestMapping("/panel/item")
public class PanelItemController {

    private final IPanelItemService panelItemService;

    public PanelItemController(IPanelItemService panelItemService) {
        this.panelItemService = panelItemService;
    }

    /**
     * 获取面板项列表
     */
    @GetMapping("/list/{configId}")
    @SaCheckPermission("panel:settings:query")
    public R<List<PanelItemVo>> list(@PathVariable("configId") String configId) {
        return R.ok(panelItemService.selectPanelItemListByConfigId(configId));
    }

    /**
     * 获取面板项详情
     */
    @GetMapping("/{id}")
    @SaCheckPermission("panel:settings:query")
    public R<PanelItemVo> getInfo(@PathVariable("id") String id) {
        return R.ok(panelItemService.selectPanelItemById(id));
    }

    /**
     * 新增面板项
     */
    @Log(title = "面板项", businessType = BusinessType.INSERT)
    @PostMapping
    @SaCheckPermission("panel:settings:add")
    public R<Void> add(@RequestBody PanelItem panelItem) {
        panelItem.setCreateBy(LoginHelper.getUsername());
        panelItemService.insertPanelItem(panelItem);
        return R.ok();
    }

    /**
     * 修改面板项
     */
    @Log(title = "面板项", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}")
    @SaCheckPermission("panel:settings:edit")
    public R<Void> edit(@PathVariable("id") String id, @RequestBody PanelItem panelItem) {
        panelItem.setId(id);
        panelItem.setUpdateBy(LoginHelper.getUsername());
        panelItemService.updatePanelItem(panelItem);
        return R.ok();
    }

    /**
     * 删除面板项
     */
    @Log(title = "面板项", businessType = BusinessType.DELETE)
    @DeleteMapping("/{ids}")
    @SaCheckPermission("panel:settings:remove")
    public R<Void> remove(@PathVariable("ids") List<String> ids) {
        panelItemService.deletePanelItemByIds(ids);
        return R.ok();
    }

    /**
     * 批量更新排序
     */
    @Log(title = "面板项", businessType = BusinessType.UPDATE)
    @PutMapping("/sort")
    @SaCheckPermission("panel:settings:edit")
    public R<Void> updateSortOrder(@RequestBody List<PanelItem> items) {
        panelItemService.updateSortOrder(items);
        return R.ok();
    }

    /**
     * 更新面板项位置
     */
    @Log(title = "面板项", businessType = BusinessType.UPDATE)
    @PutMapping("/position")
    @SaCheckPermission("panel:settings:edit")
    public R<Void> updatePosition(
            @RequestParam("id") String id,
            @RequestParam("positionX") Integer positionX,
            @RequestParam("positionY") Integer positionY) {
        panelItemService.updatePosition(id, positionX, positionY);
        return R.ok();
    }

    /**
     * 切换显示状态
     */
    @Log(title = "面板项", businessType = BusinessType.UPDATE)
    @PutMapping("/visible/{id}")
    @SaCheckPermission("panel:settings:edit")
    public R<Void> toggleVisible(@PathVariable("id") String id) {
        panelItemService.toggleVisible(id);
        return R.ok();
    }

    /**
     * 批量新增面板项
     */
    @Log(title = "面板项", businessType = BusinessType.INSERT)
    @PostMapping("/batch")
    @SaCheckPermission("panel:settings:add")
    public R<Void> batchAdd(@RequestBody List<PanelItem> items) {
        for (PanelItem item : items) {
            item.setCreateBy(LoginHelper.getUsername());
        }
        panelItemService.batchInsertPanelItem(items);
        return R.ok();
    }
}
