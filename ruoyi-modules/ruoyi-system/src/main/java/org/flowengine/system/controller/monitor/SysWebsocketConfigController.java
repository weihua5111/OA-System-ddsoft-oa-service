package org.flowengine.system.controller.monitor;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.excel.utils.ExcelUtil;
import org.flowengine.common.log.annotation.Log;
import org.flowengine.common.log.enums.BusinessType;
import org.flowengine.common.mybatis.core.page.PageQuery;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.common.web.core.BaseController;
import org.flowengine.common.websocket.limiter.WebSocketConnectionLimiter;
import org.flowengine.system.domain.bo.SysWebsocketConfigBo;
import org.flowengine.system.domain.vo.SysWebsocketConfigVo;
import org.flowengine.system.service.ISysWebsocketConfigService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletResponse;
import java.util.List;

/**
 * WebSocket限流配置
 *
 * @author 陈伟华
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/monitor/websocket/config")
public class SysWebsocketConfigController extends BaseController {

    private final ISysWebsocketConfigService websocketConfigService;

    /**
     * 查询所有WebSocket限流配置
     */
    @SaCheckPermission("monitor:websocket:list")
    @GetMapping("/list")
    public R<List<SysWebsocketConfigVo>> list() {
        return R.ok(websocketConfigService.selectWebsocketConfigList());
    }

    /**
     * 新增WebSocket限流配置
     */
    @SaCheckPermission("monitor:websocket:edit")
    @Log(title = "WebSocket限流配置", businessType = BusinessType.INSERT)
    @PostMapping
    public R<Void> add(@Validated @RequestBody SysWebsocketConfigBo bo) {
        // 校验必填项
        if (bo.getConfigKey() == null || bo.getConfigKey().isBlank()) {
            return R.fail("配置键不能为空");
        }
        if (bo.getConfigValue() == null) {
            return R.fail("配置值不能为空");
        }
        if (bo.getMinValue() == null || bo.getMaxValue() == null) {
            return R.fail("最小值和最大值不能为空");
        }
        if (bo.getConfigValue() < bo.getMinValue() || bo.getConfigValue() > bo.getMaxValue()) {
            return R.fail("配置值必须在 " + bo.getMinValue() + " 到 " + bo.getMaxValue() + " 之间");
        }
        return toAjax(websocketConfigService.insertWebsocketConfig(bo));
    }

    /**
     * 导出WebSocket限流配置列表
     */
    @SaCheckPermission("monitor:websocket:export")
    @Log(title = "WebSocket限流配置", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HttpServletResponse response) {
        List<SysWebsocketConfigVo> list = websocketConfigService.selectWebsocketConfigList();
        ExcelUtil.exportExcel(list, "WebSocket限流配置", SysWebsocketConfigVo.class, response);
    }

    /**
     * 获取WebSocket限流配置详细信息
     */
    @SaCheckPermission("monitor:websocket:query")
    @GetMapping("/{id}")
    public R<SysWebsocketConfigVo> getInfo(@PathVariable Long id) {
        return R.ok(websocketConfigService.selectWebsocketConfigById(id));
    }

    /**
     * 修改WebSocket限流配置
     */
    @SaCheckPermission("monitor:websocket:edit")
    @Log(title = "WebSocket限流配置", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<Void> edit(@Validated @RequestBody SysWebsocketConfigBo bo) {
        // 校验配置值范围
        SysWebsocketConfigVo existing = websocketConfigService.selectWebsocketConfigById(bo.getId());
        if (existing != null) {
            if (bo.getConfigValue() < existing.getMinValue() || bo.getConfigValue() > existing.getMaxValue()) {
                return R.fail("配置值必须在 " + existing.getMinValue() + " 到 " + existing.getMaxValue() + " 之间");
            }
        }
        int rows = websocketConfigService.updateWebsocketConfig(bo);
        if (rows > 0) {
            // 同步更新限流器配置
            websocketConfigService.refreshConfigCache();
            WebSocketConnectionLimiter.updateConfig(bo.getConfigKey(), bo.getConfigValue().intValue());
        }
        return toAjax(rows);
    }

    /**
     * 重置单个配置为默认值
     */
    @SaCheckPermission("monitor:websocket:reset")
    @Log(title = "WebSocket限流配置", businessType = BusinessType.UPDATE)
    @PostMapping("/reset/{id}")
    public R<Void> reset(@PathVariable Long id) {
        return toAjax(websocketConfigService.resetWebsocketConfig(id));
    }

    /**
     * 重置所有配置为默认值
     */
    @SaCheckPermission("monitor:websocket:reset")
    @Log(title = "WebSocket限流配置", businessType = BusinessType.UPDATE)
    @PostMapping("/resetAll")
    public R<Void> resetAll() {
        return toAjax(websocketConfigService.resetAllWebsocketConfig());
    }

    /**
     * 刷新配置缓存
     */
    @SaCheckPermission("monitor:websocket:edit")
    @Log(title = "WebSocket限流配置", businessType = BusinessType.CLEAN)
    @PostMapping("/refreshCache")
    public R<Void> refreshCache() {
        websocketConfigService.refreshConfigCache();
        return R.ok("刷新成功");
    }

}
