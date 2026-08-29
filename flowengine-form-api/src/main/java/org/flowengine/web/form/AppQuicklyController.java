package org.flowengine.web.form;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.form.domain.service.AppQuicklyService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 20260402-快捷应用 Controller
 * 前端API: /sys/form/appQuickly/*
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "FormAppQuicklyController", description = "快捷应用管理API")
@RequestMapping("/sys/form/appQuickly")
public class AppQuicklyController {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(AppQuicklyController.class);

    private final AppQuicklyService appQuicklyService;

    /**
     * 20260402-查询快捷应用列表
     */
    @PostMapping("/list")
    @SaCheckLogin
    @Operation(summary = "查询快捷应用列表", description = "查询当前用户的快捷应用列表")
    public R<List<Map<String, Object>>> list() {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            List<Map<String, Object>> result = appQuicklyService.findList(userId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("查询快捷应用列表失败", e);
            return R.fail("查询失败：" + e.getMessage());
        }
    }

    /**
     * 20260402-保存快捷应用
     */
    @PostMapping("/save")
    @SaCheckLogin
    @Operation(summary = "保存快捷应用", description = "添加应用到快捷应用")
    public R<Void> save(@RequestBody Map<String, Object> params) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            String error = appQuicklyService.save(params, userId);
            if (error != null) {
                return R.fail(error);
            }
            return R.ok();
        } catch (Exception e) {
            log.error("保存快捷应用失败", e);
            return R.fail("保存失败：" + e.getMessage());
        }
    }

    /**
     * 20260402-删除快捷应用
     */
    @PostMapping("/del")
    @SaCheckLogin
    @Operation(summary = "删除快捷应用", description = "从快捷应用中移除")
    public R<Void> delete(@RequestBody Map<String, Object> params) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            String appId = (String) params.get("appId");
            if (appId != null) {
                appQuicklyService.deleteByUserIdAndAppId(userId, appId);
            }
            return R.ok();
        } catch (Exception e) {
            log.error("删除快捷应用失败", e);
            return R.fail("删除失败：" + e.getMessage());
        }
    }
}
