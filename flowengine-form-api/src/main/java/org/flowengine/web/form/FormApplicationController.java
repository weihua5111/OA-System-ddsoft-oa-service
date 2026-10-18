package org.flowengine.web.form;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.application.form.service.FormApplicationService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 20260328-陈伟华-业务应用 Controller
 * 迁移自 jeespring-formdesign/FormApplicationController.java
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/bus/application")
public class FormApplicationController {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FormApplicationController.class);

    private final FormApplicationService formApplicationService;

    /**
     * 20260328-陈伟华-根据ID列表查询应用
     */
    @PostMapping("/findByIds")
    public R<List<Map<String, Object>>> findByIds(@RequestBody Map<String, Object> params) {
        try {
            List<String> ids = params.get("ids") != null ? 
                (List<String>) params.get("ids") : null;
            List<Map<String, Object>> result = formApplicationService.findByIds(ids);
            return R.ok(result);
        } catch (Exception e) {
            log.error("查询应用失败", e);
            return R.fail("查询失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-查询应用列表
     */
    @GetMapping("/findList")
    public R<List<Map<String, Object>>> findList(
            @RequestParam(required = false) String appName,
            @RequestParam(required = false) String typeStatus,
            @RequestParam(required = false) String appGroup,
            @RequestParam(required = false) Integer appShowStatus,
            @RequestParam(required = false, defaultValue = "app_group asc, sort_no asc") String order) {
        try {
            List<Map<String, Object>> result = formApplicationService.findList(appName, typeStatus, appGroup, appShowStatus, order);
            return R.ok(result);
        } catch (Exception e) {
            log.error("查询应用列表失败", e);
            return R.fail("查询失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-分页查询应用
     */
    @GetMapping("/findPage")
    public R<Map<String, Object>> findPage(
            @RequestParam(required = false) String appName,
            @RequestParam(required = false) String appGroup,
            @RequestParam(required = false) Integer appShowStatus,
            @RequestParam(required = false) String appType,
            @RequestParam(required = false) String appIndustry,
            @RequestParam(defaultValue = "1") Integer pageNo,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String option,
            @RequestParam(required = false) String ranking,
            @RequestParam(required = false) String boutique,
            @RequestParam(required = false) String recommend,
            @RequestParam(required = false, defaultValue = "app_group asc, sort_no asc") String order) {
        try {
            Map<String, Object> result = formApplicationService.findPage(
                    appName, appGroup, appShowStatus, appType, appIndustry, 
                    pageNo, pageSize, option, ranking, boutique, recommend, order);
            return R.ok(result);
        } catch (Exception e) {
            log.error("分页查询应用失败", e);
            return R.fail("查询失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-获取带角标的应用列表
     */
    @GetMapping("/findSubscriptAppList")
    public R<Map<String, Object>> findSubscriptAppList(
            @RequestParam(required = false) String id,
            @RequestParam(required = false) String appName,
            @RequestParam(required = false) String appGroup,
            @RequestParam(required = false) String source,
            @RequestParam(required = false, defaultValue = "app_group asc, sort_no asc") String order) {
        try {
            Map<String, Object> result = formApplicationService.findSubscriptAppList(id, appName, appGroup, source, order);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取带角标应用列表失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-获取批量角标数量
     */
    @GetMapping("/getBatchBadgeCount")
    public R<Map<String, Integer>> getBatchBadgeCount(@RequestParam String appIds) {
        try {
            Map<String, Integer> result = formApplicationService.getBatchBadgeCount(appIds);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取角标数量失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-获取角标列表（无角标）
     */
    @GetMapping("/findSubscriptAppListNoSubscript")
    public R<Map<String, Object>> findSubscriptAppListNoSubscript(
            @RequestParam(required = false) String id,
            @RequestParam(required = false) String appName,
            @RequestParam(required = false) String appGroup,
            @RequestParam(required = false) String source,
            @RequestParam(required = false, defaultValue = "app_group asc, sort_no asc") String order) {
        try {
            Map<String, Object> result = formApplicationService.findSubscriptAppListNoSubscript(id, appName, appGroup, source, order);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取应用列表失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-获取置顶应用列表
     */
    @GetMapping("/getTopAppList")
    public R<List<Map<String, Object>>> getTopAppList(
            @RequestParam(required = false) String id,
            @RequestParam(required = false) String appName,
            @RequestParam(required = false) String appGroup,
            @RequestParam(required = false) String source,
            @RequestParam(required = false, defaultValue = "app_group asc, sort_no asc") String order) {
        try {
            List<Map<String, Object>> result = formApplicationService.getTopAppList(id, appName, appGroup, source, order);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取置顶应用列表失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-保存应用
     */
    // R2-F-05：全局应用注册表写操作无已注册权限点，按规范用管理员内联守卫，不新增未注册权限点
    @PostMapping("/save")
    public R<String> save(@RequestBody Map<String, Object> appData) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("无权新增应用注册表项");
            }
            org.flowengine.common.core.domain.R<String> result = formApplicationService.save(appData);
            if (result != null && result.getData() != null) {
                return R.ok("保存成功", result.getData());
            }
            return R.fail("保存失败");
        } catch (Exception e) {
            log.error("保存应用失败", e);
            return R.fail("保存失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-删除应用
     * R2-F-05：删除误用 GET（CSRF 面），改为 DELETE；保留受管理员守卫的 GET 兼容旧前端。
     * 全局注册表删除无已注册权限点，按规范用管理员内联守卫。
     */
    @DeleteMapping("/delete")
    @GetMapping("/delete")
    public R<Void> delete(@RequestParam String... id) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("无权删除应用注册表项");
            }
            boolean result = formApplicationService.delete(id);
            if (result) {
                return R.ok();
            } else {
                return R.fail("删除失败");
            }
        } catch (Exception e) {
            log.error("删除应用失败", e);
            return R.fail("删除失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-查询最近使用的应用
     */
    @GetMapping("/findUsedApplication")
    public R<Map<String, Object>> findUsedApplication(@RequestParam(required = false) String source) {
        try {
            Map<String, Object> result = formApplicationService.findUsedApplication(source);
            return R.ok(result);
        } catch (Exception e) {
            log.error("查询最近使用应用失败", e);
            return R.fail("查询失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-插入最近使用应用
     */
    @GetMapping("/insertUsedApplication")
    public R<Void> insertUsedApplication(@RequestParam String appId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            formApplicationService.insertUsedApplication(userId, appId);
            return R.ok();
        } catch (Exception e) {
            log.error("插入最近使用应用失败", e);
            return R.fail("操作失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-获取应用详情
     */
    @GetMapping("/findOne")
    public R<Map<String, Object>> findOne(@RequestParam String id) {
        try {
            Map<String, Object> result = formApplicationService.findOne(id);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取应用详情失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-根据UUID获取应用
     */
    @GetMapping("/findByUuid")
    public R<Map<String, Object>> findByUuid(@RequestParam String uuid) {
        try {
            Map<String, Object> result = formApplicationService.findByUuid(uuid);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取应用失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-更新排序
     */
    // R2-F-05：全局排序属注册表管理写操作，管理员内联守卫
    @PostMapping("/updateSortNo")
    public R<Void> updateSortNo(@RequestBody Map<String, Object> params) {
        try {
            if (!LoginHelper.isAdmin()) {
                return R.fail("无权调整应用排序");
            }
            String[] ids = params.get("id") != null ?
                ((List<String>) params.get("id")).toArray(new String[0]) : null;
            Integer[] sortNos = params.get("sortNo") != null ? 
                ((List<Integer>) params.get("sortNo")).toArray(new Integer[0]) : null;
            boolean result = formApplicationService.updateSortNo(ids, sortNos);
            if (result) {
                return R.ok();
            } else {
                return R.fail("更新排序失败");
            }
        } catch (Exception e) {
            log.error("更新排序失败", e);
            return R.fail("更新失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-保存我的应用
     */
    @PostMapping("/saveMyApp")
    public R<Void> saveMyApp(@RequestBody Map<String, Object> params) {
        try {
            String userId = LoginHelper.getUserIdStr();
            String appId = params.get("appId") != null ? params.get("appId").toString() : null;
            boolean result = formApplicationService.saveMyApp(userId, appId);
            if (result) {
                return R.ok();
            } else {
                return R.fail("保存失败");
            }
        } catch (Exception e) {
            log.error("保存我的应用失败", e);
            return R.fail("保存失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-删除我的应用
     */
    @DeleteMapping("/deleteMyApp")
    public R<Void> deleteMyApp(@RequestBody Map<String, Object> params) {
        try {
            String userId = LoginHelper.getUserIdStr();
            String appId = params.get("appId") != null ? params.get("appId").toString() : null;
            boolean result = formApplicationService.deleteMyApp(userId, appId);
            if (result) {
                return R.ok();
            } else {
                return R.fail("删除失败");
            }
        } catch (Exception e) {
            log.error("删除我的应用失败", e);
            return R.fail("删除失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-获取我的应用列表
     */
    @GetMapping("/findMyAppList")
    public R<List<Map<String, Object>>> findMyAppList() {
        try {
            String userId = LoginHelper.getUserIdStr();
            List<Map<String, Object>> result = formApplicationService.findMyAppList(userId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取我的应用列表失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-获取应用角标数量
     */
    @GetMapping("/findSubscriptAppNumById")
    public R<Integer> findSubscriptAppNumById(@RequestParam(required = false) String id) {
        try {
            Integer result = formApplicationService.findSubscriptAppNumById(id);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取角标数量失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-置顶应用
     */
    @PostMapping("/updateDesc")
    public R<Void> updateDesc(@RequestBody List<Map<String, Object>> list) {
        try {
            String userId = LoginHelper.getUserIdStr();
            formApplicationService.updateDesc(userId, list);
            return R.ok();
        } catch (Exception e) {
            log.error("置顶应用失败", e);
            return R.fail("置顶失败：" + e.getMessage());
        }
    }

    /**
     * 20260328-陈伟华-获取角标列表（APP专用）
     */
    @GetMapping("/findAppSubscriptAppList")
    public R<List<Map<String, Object>>> findAppSubscriptAppList(
            @RequestParam(required = false) String id,
            @RequestParam(required = false) String appName,
            @RequestParam(required = false) String appGroup,
            @RequestParam(required = false) String source,
            @RequestParam(required = false, defaultValue = "app_group asc, sort_no asc") String order) {
        try {
            List<Map<String, Object>> result = formApplicationService.findAppSubscriptAppList(id, appName, appGroup, source, order);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取应用列表失败", e);
            return R.fail("获取失败：" + e.getMessage());
        }
    }
}
