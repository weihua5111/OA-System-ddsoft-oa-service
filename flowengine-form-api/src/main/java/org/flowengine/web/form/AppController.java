package org.flowengine.web.form;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.domain.app.port.AppAdminActionPort;
import org.flowengine.form.domain.service.AppQuicklyService;
import org.flowengine.form.domain.service.AppService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Controller
 * 迁移自 jeespring-formdesign/FormApplicationController.java
 * 前端API: /sys/form/app/*
 *
 * <p>双轨同源（APP-ADMIN）：应用目录读写（list/page/get/findByIds/save/del）委托
 * {@link AppAdminActionPort}（与 Action Gateway 的 app.* Action 共用同一领域端口与确定性应用服务），
 * 保持原 URL、权限注解、DTO 与返回体兼容。
 */
@RestController
@Tag(name = "FormAppController", description = "表单应用管理API")
@RequestMapping("/sys/form/app")
public class AppController {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(AppController.class);

    private final AppService appService;
    private final AppQuicklyService appQuicklyService;
    private final AppAdminActionPort appAdminActionPort;

    public AppController(
            @Qualifier("formAppService") AppService appService,
            @Qualifier("formAppQuicklyService") AppQuicklyService appQuicklyService,
            AppAdminActionPort appAdminActionPort) {
        this.appService = appService;
        this.appQuicklyService = appQuicklyService;
        this.appAdminActionPort = appAdminActionPort;
    }

    /**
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
            return R.ok(appItems(appAdminActionPort.listApps(appName, appGroup, appShowStatus, order)));
        } catch (Exception e) {
            log.error("查询应用列表失败", e);
            return R.fail("查询失败：" + e.getMessage());
        }
    }

    /**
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
            Map<String, Object> result = appAdminActionPort.pageApps(appName, appGroup, appShowStatus,
                    appType, appIndustry, pageNo, pageSize, order);
            return R.ok(result);
        } catch (Exception e) {
            log.error("分页查询应用失败", e);
            return R.fail("查询失败：" + e.getMessage());
        }
    }

    /**
     */
    @GetMapping("/get")
    @SaCheckLogin
    @Operation(summary = "获取应用详情", description = "根据ID获取应用详细信息")
    public R<Map<String, Object>> get(@Parameter(description = "应用ID") @RequestParam String id) {
        try {
            Map<String, Object> result = appAdminActionPort.getApp(id);
            Object item = result == null ? null : result.get("item");
            @SuppressWarnings("unchecked")
            Map<String, Object> data = item instanceof Map<?, ?> raw
                    ? (Map<String, Object>) raw : new java.util.LinkedHashMap<>();
            return R.ok(data);
        } catch (Exception e) {
            log.error("获取应用详情失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     */
    @PostMapping("/save")
    @SaCheckLogin
    @Operation(summary = "保存应用", description = "新增或编辑应用")
    public R<Void> save(@RequestBody Map<String, Object> params) {
        try {
            // APP-ADMIN：写权限（sys:app:add / sys:app:edit）与租户由领域端口统一 fail-closed 校验，
            // 与 Action Gateway 的 app.create / app.update 共用同一权限口径。
            appAdminActionPort.saveApp(params, null, false);
            return R.ok();
        } catch (Exception e) {
            log.error("保存应用失败", e);
            return R.fail("保存失败：" + e.getMessage());
        }
    }

    /**
     */
    @PostMapping("/del")
    @SaCheckLogin
    @Operation(summary = "删除应用", description = "根据ID删除应用")
    public R<Void> delete(@RequestBody Map<String, Object> params) {
        try {
            // APP-ADMIN：删除权限（sys:app:remove）与租户由领域端口统一 fail-closed 校验，
            // 与 Action Gateway 的 app.delete 共用同一权限口径。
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
            Map<String, Object> result = appAdminActionPort.deleteApps(
                    java.util.Arrays.asList(ids), null, false);
            if (result == null || !Boolean.TRUE.equals(result.get("deleted"))) {
                return R.fail("删除失败");
            }
            return R.ok();
        } catch (Exception e) {
            log.error("删除应用失败", e);
            return R.fail("删除失败：" + e.getMessage());
        }
    }

    /**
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
            return R.ok(appItems(appAdminActionPort.findAppsByIds(ids)));
        } catch (Exception e) {
            log.error("批量查询应用失败", e);
            return R.fail("查询失败：" + e.getMessage());
        }
    }

    /**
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

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> appItems(Map<String, Object> result) {
        Object value = result == null ? null : result.get("items");
        return value instanceof List<?> list ? (List<Map<String, Object>>) list : List.of();
    }
}
