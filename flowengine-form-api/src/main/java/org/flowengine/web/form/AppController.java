package org.flowengine.web.form;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.form.domain.service.AppQuicklyService;
import org.flowengine.form.domain.service.AppService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 20260402-应用 Controller
 * 迁移自 jeespring-formdesign/FormApplicationController.java
 * 前端API: /sys/form/app/*
 */
@RestController
@Tag(name = "FormAppController", description = "表单应用管理API")
@RequestMapping("/sys/form/app")
public class AppController {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(AppController.class);

    private final AppService appService;
    private final AppQuicklyService appQuicklyService;

    public AppController(
            @Qualifier("formAppService") AppService appService,
            @Qualifier("formAppQuicklyService") AppQuicklyService appQuicklyService) {
        this.appService = appService;
        this.appQuicklyService = appQuicklyService;
    }

    /**
     * 20260402-查询应用列表
     */
    @PostMapping("/list")
    @SaCheckLogin
    @Operation(summary = "查询应用列表", description = "查询应用列表")
    public R<List<Map<String, Object>>> list(@RequestBody(required = false) Map<String, Object> params) {
        try {
            String appName = params != null ? (String) params.get("appName") : null;
            String appGroup = params != null ? (String) params.get("appGroup") : null;
            Integer appShowStatus = params != null && params.get("appShowStatus") != null
                    ? ((Number) params.get("appShowStatus")).intValue() : null;
            String order = "app_group asc, sort_no asc";
            List<Map<String, Object>> result = appService.findList(appName, appGroup, appShowStatus, order);
            return R.ok(result);
        } catch (Exception e) {
            log.error("查询应用列表失败", e);
            return R.fail("查询失败：" + e.getMessage());
        }
    }

    /**
     * 20260402-分页查询应用
     */
    @GetMapping("/page")
    @SaCheckLogin
    @Operation(summary = "分页查询应用", description = "分页查询应用列表")
    public R<Map<String, Object>> page(
            @RequestParam(required = false) String appName,
            @RequestParam(required = false) String appGroup,
            @RequestParam(required = false) Integer appShowStatus,
            @RequestParam(required = false) String appType,
            @RequestParam(required = false) String appIndustry,
            @RequestParam(defaultValue = "1") Integer pageNo,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false, defaultValue = "app_group asc, sort_no asc") String order) {
        try {
            Map<String, Object> result = appService.findPage(appName, appGroup, appShowStatus,
                    appType, appIndustry, pageNo, pageSize, order);
            return R.ok(result);
        } catch (Exception e) {
            log.error("分页查询应用失败", e);
            return R.fail("查询失败：" + e.getMessage());
        }
    }

    /**
     * 20260402-获取应用详情
     */
    @GetMapping("/get")
    @SaCheckLogin
    @Operation(summary = "获取应用详情", description = "根据ID获取应用详细信息")
    public R<Map<String, Object>> get(@Parameter(description = "应用ID") @RequestParam String id) {
        try {
            Map<String, Object> result = appService.findOne(id);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取应用详情失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     * 20260402-保存应用
     */
    @PostMapping("/save")
    @SaCheckLogin
    @Operation(summary = "保存应用", description = "新增或编辑应用")
    public R<Void> save(@RequestBody Map<String, Object> params) {
        try {
            // R2-F-08：全局应用目录写操作无已注册权限点，按规范用管理员内联守卫
            if (!LoginHelper.isAdmin()) {
                return R.fail("无权维护应用目录");
            }
            String userId = LoginHelper.getUserIdStr();
            String userName = LoginHelper.getUsername();
            R<String> result = appService.save(params, userId, userName);
            if (result.getCode() != 200) {
                return R.fail(result.getMsg());
            }
            return R.ok();
        } catch (Exception e) {
            log.error("保存应用失败", e);
            return R.fail("保存失败：" + e.getMessage());
        }
    }

    /**
     * 20260402-删除应用
     */
    @PostMapping("/del")
    @SaCheckLogin
    @Operation(summary = "删除应用", description = "根据ID删除应用")
    public R<Void> delete(@RequestBody Map<String, Object> params) {
        try {
            // R2-F-08：全局应用目录删除无已注册权限点，按规范用管理员内联守卫
            if (!LoginHelper.isAdmin()) {
                return R.fail("无权删除应用目录");
            }
            // 注意：JSON 反序列化后 ids 为 List 而非 String[]，需做类型兼容转换
            Object idsObj = params.get("ids");
            if (idsObj == null) {
                return R.fail("请选择要删除的应用");
            }
            String[] ids;
            if (idsObj instanceof List) {
                @SuppressWarnings("unchecked")
                List<String> idList = (List<String>) idsObj;
                ids = idList.toArray(new String[0]);
            } else if (idsObj instanceof String) {
                ids = new String[]{(String) idsObj};
            } else {
                ids = new String[]{idsObj.toString()};
            }
            if (ids.length == 0) {
                return R.fail("请选择要删除的应用");
            }
            boolean success = appService.delete(ids);
            if (!success) {
                return R.fail("删除失败");
            }
            return R.ok();
        } catch (Exception e) {
            log.error("删除应用失败", e);
            return R.fail("删除失败：" + e.getMessage());
        }
    }

    /**
     * 20260402-根据ID列表查询应用
     */
    @PostMapping("/findByIds")
    @SaCheckLogin
    @Operation(summary = "根据ID列表查询应用", description = "批量查询应用")
    public R<List<Map<String, Object>>> findByIds(@RequestBody Map<String, Object> params) {
        try {
            List<String> ids = params.get("ids") != null
                    ? (java.util.List<String>) params.get("ids") : null;
            if (ids == null || ids.isEmpty()) {
                return R.ok(java.util.Collections.emptyList());
            }
            List<Map<String, Object>> result = appService.findByIds(ids);
            return R.ok(result);
        } catch (Exception e) {
            log.error("批量查询应用失败", e);
            return R.fail("查询失败：" + e.getMessage());
        }
    }

    /**
     * 20260402-获取角标数量
     */
    @PostMapping("/getBadge")
    @SaCheckLogin
    @Operation(summary = "获取角标数量", description = "获取应用的待办角标数量")
    public R<Map<String, Integer>> getBadge(@RequestBody Map<String, Object> params) {
        try {
            String appIds = (String) params.get("appIds");
            Map<String, Integer> result = appService.getBatchBadgeCount(appIds);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取角标数量失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     * 20260402-获取最近使用的应用
     */
    @PostMapping("/recentlyUsed")
    @SaCheckLogin
    @Operation(summary = "获取最近使用的应用", description = "获取当前用户最近使用的应用")
    public R<Map<String, Object>> recentlyUsed(@RequestBody(required = false) Map<String, Object> params) {
        try {
            String source = params != null ? (String) params.get("source") : null;
            String userId = LoginHelper.getUserIdStr();
            Map<String, Object> result = appService.findUsedApplication(source, userId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取最近使用的应用失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     * 20260402-初始化应用（记录使用）
     */
    @PostMapping("/initApp")
    @SaCheckLogin
    @Operation(summary = "初始化应用", description = "记录应用使用次数")
    public R<Void> initApp(@RequestBody Map<String, Object> params) {
        try {
            String appId = (String) params.get("appId");
            String source = (String) params.get("source");
            String userId = LoginHelper.getUserIdStr();
            appService.insertUsedApplication(appId, userId, source);
            return R.ok();
        } catch (Exception e) {
            log.error("初始化应用失败", e);
            return R.fail("操作失败：" + e.getMessage());
        }
    }

    /**
     * 20260402-获取带角标的应用列表
     */
    @GetMapping("/findSubscriptAppList")
    @SaCheckLogin
    @Operation(summary = "获取带角标的应用列表", description = "获取带待办角标的应用列表")
    public R<Map<String, Object>> findSubscriptAppList(
            @RequestParam(required = false) String id,
            @RequestParam(required = false) String appName,
            @RequestParam(required = false) String appGroup,
            @RequestParam(required = false) String source,
            @RequestParam(required = false, defaultValue = "app_group asc, sort_no asc") String order) {
        try {
            String userId = LoginHelper.getUserIdStr();
            Map<String, Object> result = appService.findSubscriptAppList(id, appName, appGroup, source, order, userId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取带角标的应用列表失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }
}
