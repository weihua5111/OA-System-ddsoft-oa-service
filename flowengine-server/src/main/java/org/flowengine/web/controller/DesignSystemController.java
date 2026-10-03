package org.flowengine.web.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.system.domain.bo.SysDesignWorkspaceBo;
import org.flowengine.system.domain.vo.SysDesignWorkspaceVo;
import org.flowengine.system.mapper.SysDesignPageMapper;
import org.flowengine.system.service.ISysConfigService;
import org.flowengine.system.service.ISysDesignPageService;
import org.flowengine.system.service.ISysDesignWorkspaceService;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.system.domain.SysDesignPage;
import org.flowengine.system.helper.DesignPageDeleteAuth;
import org.redisson.api.RBucket;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.*;

/**
 * 20260326-陈伟华-设计器系统兼容控制器
 * 补充前端 design 调用的缺失接口
 */
@Slf4j
@Tag(description = "DesignSystemController", name = "设计器系统兼容API")
@RestController
public class DesignSystemController {

    private static final String DESIGN_MENU_ID_KEY = "design:menu:typeId";

    private final ISysDesignPageService designPageService;
    private final ISysDesignWorkspaceService workspaceService;
    private final SysDesignPageMapper pageMapper;
    private final RedissonClient redissonClient;
    // 20260810-陈伟华-新增：用于 /config/getSystem 读取系统配置
    private final ISysConfigService configService;

    public DesignSystemController(
            ISysDesignPageService designPageService,
            ISysDesignWorkspaceService workspaceService,
            SysDesignPageMapper pageMapper,
            @Autowired(required = false) RedissonClient redissonClient,
            @Autowired(required = false) ISysConfigService configService) {
        this.designPageService = designPageService;
        this.workspaceService = workspaceService;
        this.pageMapper = pageMapper;
        this.redissonClient = redissonClient;
        this.configService = configService;
    }

    @Operation(summary = "会话检查", description = "兼容srjeeping的会话检查接口")
    @GetMapping("/admin/api/user/checkSession")
    @SaCheckLogin
    public Map<String, Object> checkSession() {
        log.debug("[checkSession] 会话有效，用户ID: {}", LoginHelper.getUserId());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("code", 0);
        result.put("msg", "会话有效");
        result.put("success", true);
        return result;
    }

    @Operation(summary = "获取当前用户信息", description = "兼容srjeeping接口")
    @GetMapping("/admin/api/user/info")
    @SaCheckLogin
    public R<Map<String, Object>> getUserInfo() {
        var loginUser = LoginHelper.getLoginUser();
        Map<String, Object> info = new HashMap<>();
        info.put("userId", loginUser.getUserId());
        info.put("username", loginUser.getUsername());
        info.put("nickname", loginUser.getNickname());
        info.put("tenantId", loginUser.getTenantId());
        return R.ok(info);
    }

    @Operation(summary = "获取所有设计页面", description = "兼容oa-jees…系统旧路径；mode=meta 时仅当前顶层页带 objects")
    @GetMapping("/menu/getDesignData")
    @SaCheckLogin
    public R<Map<String, Object>> getDesignData(
            @Parameter(description = "项目ID，为空则返回未关联项目的全局页面（兼容旧版编辑器）") @RequestParam(required = false) String projectId,
            @Parameter(description = "full=全量 objects（默认）；meta=树形元数据+当前顶层页 objects") @RequestParam(required = false, defaultValue = "full") String mode) {
        try {
            // 20260810-陈伟华-修复：用 getLoginUser().getUserId() 而非 getUserId()，
            // 因为 PasswordAuthStrategy 登录时 setExtra 没写入 USER_KEY，
            // 只有 Redis 里存的 LoginUser 对象有 userId。这里走 Redis 优先通道。
            var loginUser = LoginHelper.getLoginUser();
            if (loginUser == null) {
                return R.fail("未登录或会话已过期");
            }
            Long userId = loginUser.getUserId();
            if (userId == null) {
                return R.fail("登录用户ID为空");
            }
            // 20260913-chenweihua-meta：首包不带未打开页 objects；未识别 mode 按 full，兼容旧客户端
            final boolean metaMode = mode != null && "meta".equalsIgnoreCase(mode.trim());

            com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysDesignPage> wrapper =
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
            // 20260810-陈伟华-修复：DB user_id 是 bigint，必须用 Long 而非 String 绑定参数，
            // 否则 PG 报 "operator does not exist: bigint = character varying"。
            wrapper.eq(SysDesignPage::getUserId, userId);
            // 2026-09-16 chenweihua：必须排除软删页。save 把删掉的页写成 del_flag='2'，
            // 若不过滤，刷新 getDesignData 会把整棵已删子树再加载回来（有子级的页删了又出现）。
            wrapper.eq(SysDesignPage::getDelFlag, "0");
            // 20260821-陈伟华-项目作用域：传了项目ID就只查该项目页面；
            //          未传则只查未关联项目的全局页面（project_id IS NULL），避免与项目页面混在一起。
            if (projectId != null && !projectId.isBlank()) {
                wrapper.eq(SysDesignPage::getProjectId, projectId);
            } else {
                wrapper.isNull(SysDesignPage::getProjectId);
            }
            wrapper.orderByAsc(SysDesignPage::getSort);
            // 20260913-chenweihua-meta 列表查询不拉 objects 大字段，首屏页再按 id 补全
            if (metaMode) {
                wrapper.select(
                    SysDesignPage::getId,
                    SysDesignPage::getName,
                    SysDesignPage::getWidth,
                    SysDesignPage::getHeight,
                    SysDesignPage::getZoom,
                    SysDesignPage::getClip,
                    SysDesignPage::getBackgroundImage,
                    SysDesignPage::getParentId,
                    SysDesignPage::getSort,
                    SysDesignPage::getCreateTime,
                    SysDesignPage::getProjectId,
                    // 20260914-chenweihua-meta 也要 extra_json：页事件/预览模式/每页网格不在 objects 里
                    SysDesignPage::getExtraJson
                );
            }

            // 20260913-chenweihua-pages 与 workspace 并行查询，缩短 getDesignData 串行 RTT（两路互不依赖）
            final var pageQuery = wrapper;
            java.util.concurrent.CompletableFuture<List<SysDesignPage>> pagesFut =
                java.util.concurrent.CompletableFuture.supplyAsync(() -> pageMapper.selectList(pageQuery));
            java.util.concurrent.CompletableFuture<R<SysDesignWorkspaceVo>> workspaceFut =
                java.util.concurrent.CompletableFuture.supplyAsync(() -> workspaceService.getOrCreate(userId));
            java.util.concurrent.CompletableFuture.allOf(pagesFut, workspaceFut).join();
            List<SysDesignPage> pages = pagesFut.join();
            R<SysDesignWorkspaceVo> workspaceResult = workspaceFut.join();

            Map<String, Object> globalSettings = new HashMap<>();
            Map<String, Object> userPreferences = new HashMap<>();
            if (workspaceResult != null && workspaceResult.getData() != null) {
                SysDesignWorkspaceVo ws = workspaceResult.getData();
                if (ws.getGlobalSettings() != null && !ws.getGlobalSettings().isBlank()) {
                    try {
                        globalSettings = pickWorkspaceSettings(ws.getGlobalSettings(), projectId);
                    } catch (Exception e) {
                        log.warn("[getDesignData] 解析 globalSettings 失败: {}", e.getMessage());
                    }
                }
                if (ws.getUserPreferences() != null && !ws.getUserPreferences().isBlank()) {
                    try {
                        userPreferences = pickWorkspaceSettings(ws.getUserPreferences(), projectId);
                    } catch (Exception e) {
                        log.warn("[getDesignData] 解析 userPreferences 失败: {}", e.getMessage());
                    }
                }
            }

            // 20260811-陈伟华-修复：把所有 page 转成扁平 Map，按 id 索引，
            //          然后按 parentId 还原嵌套 children 结构。
            //          后端数据库是平表（用 parentId 关联），前端 store 期望嵌套 children 树。
            java.util.Map<String, Map<String, Object>> pageMap = new java.util.LinkedHashMap<>();
            for (SysDesignPage page : pages) {
                Map<String, Object> tpl = new LinkedHashMap<>();
                tpl.put("id", page.getId());
                tpl.put("name", page.getName());
                tpl.put("width", page.getWidth());
                tpl.put("height", page.getHeight());
                tpl.put("zoom", page.getZoom() != null ? page.getZoom().doubleValue() : 1.0);
                tpl.put("clip", page.getClip());
                if (metaMode) {
                    // 占位；下方再给当前顶层页灌入 objects
                    tpl.put("objects", new ArrayList<>());
                    tpl.put("objectsLoaded", false);
                } else {
                    String objectsJson = page.getObjects();
                    if (objectsJson == null || objectsJson.isBlank()) {
                        tpl.put("objects", new ArrayList<>());
                    } else {
                        try {
                            tpl.put("objects", cn.hutool.json.JSONUtil.parseArray(objectsJson));
                        } catch (Exception ex) {
                            log.warn("[getDesignData] 页面 {} objects 解析失败: {}", page.getId(), ex.getMessage());
                            tpl.put("objects", new ArrayList<>());
                        }
                    }
                    tpl.put("objectsLoaded", true);
                }
                tpl.put("backgroundImage", page.getBackgroundImage());
                tpl.put("children", new ArrayList<>());
                tpl.put("version", "6.0.0");
                tpl.put("createTime", page.getCreateTime());
                // 2026-09-16 chenweihua：返回创建人，前端据此限制「仅本人可删」；以后可按角色扩展
                tpl.put("createBy", page.getCreateBy());
                tpl.put("userId", page.getUserId());
                // 20260811-陈伟华-修复：把 parentId / sort 也返回给前端（用于还原树形）
                tpl.put("parentId", page.getParentId());
                tpl.put("sort", page.getSort());
                // 20260914-chenweihua-从 extra_json 还原页级元数据，与 saveDesignData 对称
                applyPageExtraJson(tpl, page.getExtraJson());
                pageMap.put(page.getId(), tpl);
            }

            // 还原嵌套结构：遍历所有 page，把 parentId=null 的作为顶层，其余挂到父的 children
            List<Map<String, Object>> topTemplates = new ArrayList<>();
            for (Map<String, Object> tpl : pageMap.values()) {
                String parentId = (String) tpl.get("parentId");
                if (parentId == null || parentId.isBlank() || !pageMap.containsKey(parentId)) {
                    // 顶层（parentId 为空 / 找不到父节点 —— 数据异常时兜底作顶层）
                    topTemplates.add(tpl);
                } else {
                    Map<String, Object> parent = pageMap.get(parentId);
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> children = (List<Map<String, Object>>) parent.get("children");
                    children.add(tpl);
                }
            }
            // 顶层按 sort 升序
            topTemplates.sort((a, b) -> {
                Integer sa = (Integer) a.getOrDefault("sort", 0);
                Integer sb = (Integer) b.getOrDefault("sort", 0);
                return Integer.compare(sa == null ? 0 : sa, sb == null ? 0 : sb);
            });
            // 20260811-陈伟华-修复：children 内部也按 sort 升序（嵌套层级递归排序）
            sortChildrenRecursively(topTemplates);

            // 20260914-chenweihua-meta：按 workspace 上次 templateIndex 补 objects（越界回 0）
            if (metaMode && !topTemplates.isEmpty()) {
                int primaryIndex = 0;
                Object savedIdx = globalSettings.get("templateIndex");
                if (savedIdx instanceof Number) {
                    int idx = ((Number) savedIdx).intValue();
                    if (idx >= 0 && idx < topTemplates.size()) {
                        primaryIndex = idx;
                    }
                }
                Map<String, Object> primaryTpl = topTemplates.get(primaryIndex);
                String primaryId = (String) primaryTpl.get("id");
                if (primaryId != null && !primaryId.isBlank()) {
                    SysDesignPage fullPage = pageMapper.selectById(primaryId);
                    if (fullPage != null
                            && userId.equals(fullPage.getUserId())
                            && (fullPage.getDelFlag() == null || "0".equals(fullPage.getDelFlag()))) {
                        fillPageObjectsFromEntity(primaryTpl, fullPage);
                        primaryTpl.put("objectsLoaded", true);
                        if (fullPage.getBackgroundImage() != null) {
                            primaryTpl.put("backgroundImage", fullPage.getBackgroundImage());
                        }
                    } else {
                        primaryTpl.put("objectsLoaded", true);
                        primaryTpl.put("objects", new ArrayList<>());
                    }
                }
            }

            log.info("[getDesignData] userId={} mode={} 还原树形: 顶层 {} 个", userId, metaMode ? "meta" : "full", topTemplates.size());
            Map<String, Object> resultData = new HashMap<>();
            resultData.put("templates", topTemplates);
            resultData.put("globalSettings", globalSettings);
            resultData.put("userPreferences", userPreferences);
            resultData.put("mode", metaMode ? "meta" : "full");
            return R.ok(resultData);
        } catch (Exception e) {
            log.error("[getDesignData] 获取设计数据失败", e);
            return R.fail("获取设计数据失败: " + e.getMessage());
        }
    }

    /**
     * 20260913-chenweihua-把 DB objects JSON 写入模板 Map（getDesignData meta 补页 / full 共用解析）
     */
    private void fillPageObjectsFromEntity(Map<String, Object> tpl, SysDesignPage page) {
        String objectsJson = page.getObjects();
        if (objectsJson == null || objectsJson.isBlank()) {
            tpl.put("objects", new ArrayList<>());
            return;
        }
        try {
            tpl.put("objects", cn.hutool.json.JSONUtil.parseArray(objectsJson));
        } catch (Exception ex) {
            log.warn("[getDesignData] 页面 {} objects 解析失败: {}", page.getId(), ex.getMessage());
            tpl.put("objects", new ArrayList<>());
        }
    }

    /**
     * 20260914-chenweihua-把页级元数据打进 extra_json（pageEvents / previewDisplayMode / gridSettings）
     */
    private String packPageExtraJson(cn.hutool.json.JSONObject tpl) {
        cn.hutool.json.JSONObject extra = new cn.hutool.json.JSONObject();
        extra.set("pageEvents", tpl.getJSONArray("pageEvents"));
        String mode = tpl.getStr("previewDisplayMode");
        extra.set("previewDisplayMode", "autoScale".equals(mode) ? "autoScale" : "original");
        Object grid = tpl.get("gridSettings");
        if (grid != null) {
            extra.set("gridSettings", grid);
        }
        return extra.toString();
    }

    /**
     * 20260914-chenweihua-未加载页前端常带空 pageEvents，不能覆盖库里已有 extra
     */
    private boolean isBlankPageExtra(String extraJson) {
        if (extraJson == null || extraJson.isBlank() || "{}".equals(extraJson.trim())) {
            return true;
        }
        try {
            cn.hutool.json.JSONObject extra = cn.hutool.json.JSONUtil.parseObj(extraJson);
            cn.hutool.json.JSONArray events = extra.getJSONArray("pageEvents");
            boolean noEvents = events == null || events.isEmpty();
            boolean noGrid = extra.get("gridSettings") == null;
            String mode = extra.getStr("previewDisplayMode");
            boolean defaultMode = mode == null || mode.isBlank() || "original".equals(mode);
            return noEvents && noGrid && defaultMode;
        } catch (Exception e) {
            return true;
        }
    }

    /**
     * 20260914-chenweihua-加载时把 extra_json 拆回模板字段
     */
    private void applyPageExtraJson(Map<String, Object> tpl, String extraJson) {
        if (extraJson == null || extraJson.isBlank()) {
            return;
        }
        try {
            cn.hutool.json.JSONObject extra = cn.hutool.json.JSONUtil.parseObj(extraJson);
            if (extra.containsKey("pageEvents")) {
                tpl.put("pageEvents", extra.getJSONArray("pageEvents"));
            }
            if (extra.containsKey("previewDisplayMode")) {
                String mode = extra.getStr("previewDisplayMode");
                tpl.put("previewDisplayMode", "autoScale".equals(mode) ? "autoScale" : "original");
            }
            if (extra.containsKey("gridSettings") && extra.get("gridSettings") != null) {
                tpl.put("gridSettings", extra.get("gridSettings"));
            }
        } catch (Exception e) {
            log.warn("[getDesignData] extra_json 解析失败 id={}: {}", tpl.get("id"), e.getMessage());
        }
    }

    private static final String WORKSPACE_PROJECTS_KEY = "__projects";

    /**
     * 20260914-chenweihua-按 projectId 取出网格等偏好，避免多项目互相覆盖
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> pickWorkspaceSettings(String json, String projectId) {
        cn.hutool.json.JSONObject root = cn.hutool.json.JSONUtil.parseObj(json);
        if (projectId != null && !projectId.isBlank()) {
            cn.hutool.json.JSONObject projects = root.getJSONObject(WORKSPACE_PROJECTS_KEY);
            if (projects != null && projects.containsKey(projectId)) {
                cn.hutool.json.JSONObject one = projects.getJSONObject(projectId);
                if (one != null) {
                    one.remove(WORKSPACE_PROJECTS_KEY);
                    return new HashMap<String, Object>(one);
                }
            }
        }
        root.remove(WORKSPACE_PROJECTS_KEY);
        return new HashMap<String, Object>(root);
    }

    /**
     * 20260914-chenweihua-写入当前项目偏好，同时保留其它项目的 __projects
     */
    private String mergeWorkspaceSettings(String existingJson, String incomingJson, String projectId) {
        cn.hutool.json.JSONObject incoming = (incomingJson == null || incomingJson.isBlank())
                ? new cn.hutool.json.JSONObject()
                : cn.hutool.json.JSONUtil.parseObj(incomingJson);
        incoming.remove(WORKSPACE_PROJECTS_KEY);
        cn.hutool.json.JSONObject existing = (existingJson == null || existingJson.isBlank())
                ? new cn.hutool.json.JSONObject()
                : cn.hutool.json.JSONUtil.parseObj(existingJson);
        if (projectId == null || projectId.isBlank()) {
            cn.hutool.json.JSONObject projects = existing.getJSONObject(WORKSPACE_PROJECTS_KEY);
            if (projects != null) {
                incoming.set(WORKSPACE_PROJECTS_KEY, projects);
            }
            return incoming.toString();
        }
        cn.hutool.json.JSONObject projects = existing.getJSONObject(WORKSPACE_PROJECTS_KEY);
        if (projects == null) {
            projects = new cn.hutool.json.JSONObject();
        }
        projects.set(projectId, cn.hutool.json.JSONUtil.parseObj(incoming.toString()));
        cn.hutool.json.JSONObject out = cn.hutool.json.JSONUtil.parseObj(incoming.toString());
        out.set(WORKSPACE_PROJECTS_KEY, projects);
        return out.toString();
    }

    @Operation(summary = "获取设计菜单ID", description = "兼容oa-jees…系统旧路径")
    @GetMapping("/menu/getDesignMenuId")
    @SaCheckLogin
    public R<Map<String, Object>> getDesignMenuId() {
        try {
            if (redissonClient == null) {
                return R.fail("Redis 未配置");
            }
            RBucket<String> bucket = redissonClient.getBucket(DESIGN_MENU_ID_KEY);
            String menuId = bucket.get();
            Map<String, Object> result = new HashMap<>();
            result.put("menuId", menuId != null ? Long.parseLong(menuId) : null);
            return R.ok(result);
        } catch (Exception e) {
            log.warn("[getDesignMenuId] 获取设计菜单ID失败", e);
            return R.fail("获取设计菜单ID失败");
        }
    }

    @Operation(summary = "设置设计菜单ID", description = "兼容oa-jees…系统旧路径")
    // 写入的是全局设计菜单指向，影响所有人的设计入口，需授权
    @SaCheckPermission("system:designSystem:edit")
    @PostMapping("/menu/setDesignMenuId")
    @SaCheckLogin
    public R<Void> setDesignMenuId(@RequestParam Long menuId) {
        try {
            if (redissonClient == null) {
                return R.fail("Redis 未配置");
            }
            RBucket<String> bucket = redissonClient.getBucket(DESIGN_MENU_ID_KEY);
            bucket.set(String.valueOf(menuId));
            return R.ok();
        } catch (Exception e) {
            log.warn("[setDesignMenuId] 设置设计菜单ID失败", e);
            return R.fail("设置设计菜单ID失败");
        }
    }

    // ====================================================================
    // 20260810-陈伟华-新增 4 个缺失接口，兼容 design 设计器前端调用
    // - POST /menu/saveDesignData  : 全量保存（templates + globalSettings + userPreferences）
    // - GET  /menu/getDesignMenu  : 获取设计菜单 ID（同 setDesignMenuId 语义）
    // - POST /menu/setDesignMenu  : 设置设计菜单 ID
    // - POST /config/getSystem    : 获取系统配置（浏览器标题 / 图标等）
    // ====================================================================

    /**
     * 20260810-陈伟华-全量保存设计数据
     * <p>
     * 前端 design store/modules/template.ts 在 saveToServer 中调用，
     * body 形如：
     * <pre>
     * {
     *   "templates":         [ { id, name, width, height, objects, ... } ],
     *   "globalSettings":    { ... },
     *   "userPreferences":   { ... }
     * }
     * </pre>
     * 实现策略（与 getDesignData 严格对称）：
     * 1) templates 数组：按 userId 全量同步到 sys_design_page
     *    - 已存在 id（雪花字符串）：更新（objects/backgroundImage/width/height/zoom/clip/sort/name）
     *    - 不存在 id：插入（userId 取当前登录用户）
     *    - 数据库中存在但本次未提交的：软删除（del_flag='2'）
     * 2) globalSettings + userPreferences：写入当前用户的 sys_design_workspace（saveOrUpdate）
     * <p>
     * 关键点：
     * - SysDesignPage.id 是 String（MyBatis-Plus ASSIGN_ID 雪花），不是 Long
     * - SysDesignPage.delFlag 是软删字段，对应 DB 列 deleted='2'（与 RuoYi 约定一致）
     * - SysDesignPage.userId 是 Long 类型
     */
    @Operation(summary = "全量保存设计数据", description = "保存 templates / globalSettings / userPreferences 到 sys_design_page 与 sys_design_workspace")
    // 全量设计数据里含事件动作脚本（前端 new Function 求值），必须收口到授权角色
    @SaCheckPermission("system:designSystem:edit")
    @PostMapping("/menu/saveDesignData")
    @SaCheckLogin
    @Transactional(rollbackFor = Exception.class)
    public R<?> saveDesignData(
            @Parameter(description = "项目ID，为空则保存到全局（兼容旧版编辑器）") @RequestParam(required = false) String projectId,
            @RequestBody String rawBody) {
        try {
            // 20260811-陈伟华-修复：不能用 LoginHelper.getUserId()，它读 Sa-Token session 的 extra，
            //          在 PasswordAuthStrategy 登录时没写入 USER_KEY，导致返回 null → 写库时 user_id=NULL。
            //          改用 getLoginUser().getUserId()（Redis 优先通道），与 getDesignData 保持一致。
            var loginUser = LoginHelper.getLoginUser();
            if (loginUser == null) {
                return R.fail("未登录或会话已过期");
            }
            Long userId = loginUser.getUserId();
            if (userId == null) {
                return R.fail("登录用户ID为空");
            }

            // ---------- 1) 解析 JSON ----------
            cn.hutool.json.JSONObject root;
            try {
                root = cn.hutool.json.JSONUtil.parseObj(rawBody);
            } catch (Exception parseEx) {
                log.warn("[saveDesignData] 请求体 JSON 解析失败: {}", parseEx.getMessage());
                return R.fail("请求数据格式错误，无法解析为 JSON");
            }

            cn.hutool.json.JSONArray templatesArray = root.getJSONArray("templates");
            String globalSettings = root.getStr("globalSettings");
            String userPreferences = root.getStr("userPreferences");

            // globalSettings / userPreferences 允许为 JSONObject，自动 toJson
            if (globalSettings == null && root.get("globalSettings") instanceof cn.hutool.json.JSONObject) {
                globalSettings = root.getJSONObject("globalSettings").toString();
            }
            if (userPreferences == null && root.get("userPreferences") instanceof cn.hutool.json.JSONObject) {
                userPreferences = root.getJSONObject("userPreferences").toString();
            }

            // ---------- 2) 同步 templates 到 sys_design_page ----------
            // 越权删除被后端拦下的 page id，保存成功后回传前端提示（与 designPageAuth 双端一致）
            List<String> skippedUnauthorizedDeletes = new ArrayList<>();
            if (templatesArray != null && !templatesArray.isEmpty()) {
                // 20260811-陈伟华-修复：递归处理顶层 + children 子模板。
                // 之前只遍历顶层模板，子模板（addChildTemplate 添加的"子页面"）被默默丢弃，
                // 导致刷新后子页面丢失 + 软删除误删历史子页面。
                // 软删除安全前提：必须把所有子孙节点的 id 都收集到 incomingIds。
                //
                // 处理顺序：
                //   1) DFS 递归遍历整棵树，把每个模板转到 SysDesignPage，加入 insertList/updateList
                //      同时记录"父 page → 子 page"的配对到 parentChildRefs（INSERT 路径下用于回填 parentId）
                //   2) 2.4 INSERT 时 MyBatis-Plus 会回填 page.id
                //   3) INSERT 完后，根据 parentChildRefs 把子 page.parentId 设为父 page.id，重新 UPDATE
                //   4) UPDATE 路径下 parentId 由前端提交的 parentId 字段决定，无需回填
                Set<String> incomingIds = new HashSet<>();
                // 20260913-chenweihua-meta 未加载页：UPDATE 时不得用空 objects 覆盖库
                Set<String> preserveObjectsIds = new HashSet<>();
                List<SysDesignPage> insertList = new ArrayList<>();
                Date now = new Date();

                // 父子配对（仅 INSERT 路径需要——UPDATE 父节点已经有 parentId）
                class ParentChildRef {
                    SysDesignPage parent;
                    SysDesignPage child;
                    ParentChildRef(SysDesignPage parent, SysDesignPage child) {
                        this.parent = parent;
                        this.child = child;
                    }
                }
                List<ParentChildRef> parentChildRefs = new java.util.ArrayList<>();

                // DFS：父 page 优先转换，再递归处理 children；父子配对记到 parentChildRefs
                // 20260811-陈伟华-修复：原本是 lambda 内自递归（编译失败 walkTree 未初始化），
                //          改成"显式递归方法 + 内部类持有"的模式，避免 lambda effectively-final 限制。
                class TreeWalker {
                    void walk(cn.hutool.json.JSONObject tpl, SysDesignPage parentPage) {
                        if (tpl == null) return;

                        String templateId = null;
                        Object rawId = tpl.get("id");
                        if (rawId instanceof String && !((String) rawId).isBlank()) {
                            templateId = (String) rawId;
                        } else if (rawId instanceof Number) {
                            templateId = String.valueOf(((Number) rawId).longValue());
                        }

                        SysDesignPage page = new SysDesignPage();
                        page.setName(tpl.getStr("name"));
                        page.setWidth(tpl.getInt("width", 1920));
                        page.setHeight(tpl.getInt("height", 1080));
                        page.setZoom(new BigDecimal(String.valueOf(tpl.getDouble("zoom", 1.0))));
                        page.setClip(tpl.getInt("clip", 0));
                        cn.hutool.json.JSONArray objs = tpl.getJSONArray("objects");
                        page.setObjects(objs != null ? objs.toString() : "[]");
                        page.setBackgroundImage(tpl.getStr("backgroundImage"));
                        // 20260914-chenweihua-页事件/预览模式/每页网格写入 extra_json，避免刷新丢失
                        page.setExtraJson(packPageExtraJson(tpl));
                        page.setSort(insertList.size());
                        page.setUserId(userId);
                        // 20260821-陈伟华-项目作用域：写入当前项目ID，为空则保持 null（全局页面）
                        if (projectId != null && !projectId.isBlank()) {
                            page.setProjectId(projectId);
                        }
                        page.setDelFlag("0"); // 0=正常
                        page.setUpdateBy(userId);
                        page.setUpdateTime(now);

                        // 20260811-陈伟华-修复：核心 bug——之前按 "templateId 是否非空" 决定走 INSERT 还是 UPDATE，
                        //          但前端总是带 id（"default-page-时间戳" 或 nanoid），所有 page 都进 updateList。
                        //          updateById 影响 0 行（数据库没这 id），数据库就始终是空的。
                        //
                        // 修复：统一走 INSERT，让 MyBatis-Plus 用前端传来的 id 作 PK。
                        //       - 新 id（数据库没有）→ 正常 INSERT，affected=1
                        //       - 已有 id（前端重新保存了已存在的 page）→ INSERT 因主键冲突抛 DuplicateKeyException，
                        //         catch 后回退为 UPDATE。SaveOrUpdate 语义。
                        //
                        // parentId 同样处理：INSERT 后 MyBatis-Plus 回填 id，再写 parentId 字段。
                        String resolvedId = (templateId != null && !templateId.isBlank()) ? templateId : null;
                        if (resolvedId != null) {
                            page.setId(resolvedId);
                        }
                        // 20260913-chenweihua-objectsLoaded=false：该页前端未拉 objects，UPDATE 时保留库内 objects
                        if (resolvedId != null && tpl.containsKey("objectsLoaded") && Boolean.FALSE.equals(tpl.getBool("objectsLoaded"))) {
                            preserveObjectsIds.add(resolvedId);
                        }
                        // 2026-09-16 chenweihua：父子以本次提交的树位置为准，不用前端残留 parentId。
                        // 子页拖成一级后 tpl 里常还挂旧 parentId；若照抄，刷新又变回子页。
                        // MyBatis-Plus updateById 默认跳过 null，顶层清空须后面用 UpdateWrapper。
                        if (parentPage != null) {
                            String treeParentId = parentPage.getId();
                            if (treeParentId == null || treeParentId.isBlank()) {
                                String frontParentId = tpl.getStr("parentId");
                                if (frontParentId != null && !frontParentId.isBlank()) {
                                    treeParentId = frontParentId;
                                }
                            }
                            if (treeParentId != null && !treeParentId.isBlank()) {
                                page.setParentId(treeParentId);
                            }
                            parentChildRefs.add(new ParentChildRef(parentPage, page));
                        } else {
                            page.setParentId(null);
                        }
                        if (resolvedId != null) {
                            incomingIds.add(resolvedId);
                        }
                        insertList.add(page);

                        cn.hutool.json.JSONArray children = tpl.getJSONArray("children");
                        if (children != null && !children.isEmpty()) {
                            for (int ci = 0; ci < children.size(); ci++) {
                                cn.hutool.json.JSONObject child = children.getJSONObject(ci);
                                walk(child, page);
                            }
                        }
                    }
                }
                TreeWalker walker = new TreeWalker();

                for (int i = 0; i < templatesArray.size(); i++) {
                    cn.hutool.json.JSONObject tpl = templatesArray.getJSONObject(i);
                    walker.walk(tpl, null);
                }

                // 2.2 软删除：当前项目/全局下、未在本次提交中的有效页面（del_flag='0'）
                // 2026-09-16 chenweihua：仅创建人本人可软删。暂不按角色；以后改为权限码时改此处与前端 designPageAuth。
                // 20260811-陈伟华-调试：先统计 database 现有页数 vs incoming 数
                com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysDesignPage> existWrapper =
                        new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
                existWrapper.eq(SysDesignPage::getDelFlag, "0");
                // 20260821-陈伟华-项目作用域：软删除仅针对当前项目（或全局）内、未在本次提交中的页面，
                //          不能误删其它项目页面。
                if (projectId != null && !projectId.isBlank()) {
                    existWrapper.eq(SysDesignPage::getProjectId, projectId);
                } else {
                    existWrapper.isNull(SysDesignPage::getProjectId);
                }
                List<SysDesignPage> existing = pageMapper.selectList(existWrapper);
                List<String> toSoftDelete = new ArrayList<>();
                for (SysDesignPage p : existing) {
                    String pid = p.getId();
                    if (pid == null || incomingIds.contains(pid)) {
                        continue;
                    }
                    // 2026-09-16 chenweihua：后端强制校验创建人；与 DesignPageDeleteAuth / 前端 designPageAuth 双端一致
                    if (DesignPageDeleteAuth.canDelete(p, userId)) {
                        toSoftDelete.add(pid);
                    } else {
                        skippedUnauthorizedDeletes.add(pid);
                        log.info("[saveDesignData] 跳过软删非本人页面 id={} createBy={} userId={} operator={}",
                                pid, p.getCreateBy(), p.getUserId(), userId);
                    }
                }
                log.info("[saveDesignData] 数据库现存 {} 页，本次 incomingIds={} 页，软删除目标={} 页，越权跳过={} 页",
                        existing.size(), incomingIds.size(), toSoftDelete.size(), skippedUnauthorizedDeletes.size());
                if (!toSoftDelete.isEmpty()) {
                    log.warn("[saveDesignData] 即将软删除 ids: {}", toSoftDelete);
                    com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<SysDesignPage> delWrapper =
                            new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<>();
                    delWrapper.in(SysDesignPage::getId, toSoftDelete)
                            .eq(SysDesignPage::getDelFlag, "0")
                            .and(w -> w.eq(SysDesignPage::getCreateBy, userId)
                                    .or()
                                    .nested(n -> n.isNull(SysDesignPage::getCreateBy)
                                            .eq(SysDesignPage::getUserId, userId)))
                            .set(SysDesignPage::getDelFlag, "2")
                            .set(SysDesignPage::getUpdateBy, userId)
                            .set(SysDesignPage::getUpdateTime, now);
                    int deleted = pageMapper.update(null, delWrapper);
                    log.info("[saveDesignData] 实际软删除 {} 个失效页面 (userId={})", deleted, userId);
                }

// 20260811-陈伟华-修复：核心 bug 不能用 "try insert catch DuplicateKey" 也不能 try-catch 任意 SQLException。
//      PostgreSQL 行为：事务中任意一条 SQL 抛错，整个事务被 abort，
//      后续所有 SQL（包括 catch 里的 updateById）都被 PG 拒绝执行，
//      报 "current transaction is aborted, commands ignored until end of transaction block" (SQLState 25P02)。
//      这种 abort 状态不可逆，只能 ROLLBACK 重新开始。
//
//      正确方案：先 SELECT 判存在性，再决定 INSERT 还是 UPDATE。这种方案在事务中不会抛异常，
//      因此不会被 PG 的事务 abort 机制搞挂。
//
//      流程：
//      1) 收集 insertList 里所有 id
//      2) pageMapper.selectBatchIds(ids) 查出已存在的 id 集合
//      3) for 循环：存在 → updateById；不存在 → insert
if (!insertList.isEmpty()) {
    int insertCount = 0;
    int updateCount = 0;
    // 1) 收集所有 page id
    java.util.Set<String> allIds = new java.util.HashSet<>();
    for (SysDesignPage p : insertList) {
        if (p.getId() != null) {
            allIds.add(p.getId());
        }
    }
    // 2) 批量查已存在的 id
    java.util.Set<String> existingIds = new java.util.HashSet<>();
    java.util.Map<String, SysDesignPage> existingById = new java.util.HashMap<>();
    if (!allIds.isEmpty()) {
        List<SysDesignPage> existed = pageMapper.selectBatchIds(allIds);
        for (SysDesignPage e : existed) {
            existingIds.add(e.getId());
            existingById.put(e.getId(), e);
        }
    }
    log.info("[saveDesignData] insertList={} 个，对应 id={} 个，数据库已存在={} 个",
            insertList.size(), allIds.size(), existingIds.size());

    // 3) 按存在性分流：不存在 → INSERT；存在 → UPDATE
    for (SysDesignPage page : insertList) {
        String pid = page.getId();
        boolean exists = pid != null && existingIds.contains(pid);
        if (!exists) {
            // 新建：写入创建人；删除权限依赖 createBy（仅本人可删，以后可按角色扩展）
            page.setCreateBy(userId);
            page.setCreateTime(now);
            int affected = pageMapper.insert(page);
            if (affected > 0) {
                insertCount++;
                log.info("[saveDesignData] INSERT 成功, id={}, name={}", pid, page.getName());
            } else {
                log.warn("[saveDesignData] INSERT 影响 0 行（affected={}）, id={}, name={}",
                        affected, pid, page.getName());
            }
        } else {
            // 2026-09-16 chenweihua：UPDATE 不得改写 createBy/createTime/userId，否则他人保存后会变成「可删归属」
            SysDesignPage dbPage = existingById.get(pid);
            if (dbPage != null) {
                page.setCreateBy(dbPage.getCreateBy());
                page.setCreateTime(dbPage.getCreateTime());
                if (dbPage.getUserId() != null) {
                    page.setUserId(dbPage.getUserId());
                }
            }
            // 20260913-chenweihua-未加载页保留库内 objects / backgroundImage，避免空数组覆盖
            if (pid != null && preserveObjectsIds.contains(pid)) {
                if (dbPage != null) {
                    page.setObjects(dbPage.getObjects());
                    if (page.getBackgroundImage() == null || page.getBackgroundImage().isBlank()) {
                        page.setBackgroundImage(dbPage.getBackgroundImage());
                    }
                    // 20260914-chenweihua-未加载页 extra 可能是默认空，保留库内 extra_json
                    if (isBlankPageExtra(page.getExtraJson()) && dbPage.getExtraJson() != null) {
                        page.setExtraJson(dbPage.getExtraJson());
                    }
                }
            }
            int upd = pageMapper.updateById(page);
            if (upd > 0) {
                updateCount++;
                log.info("[saveDesignData] UPDATE 成功（已有 id）id={}, name={}", pid, page.getName());
            } else {
                log.warn("[saveDesignData] updateById 影响 0 行（id={}）— 该 id 已存在但 UPDATE 0 行的诡异情况", pid);
            }
        }
    }
    log.info("[saveDesignData] insertList 共 {} 个，实际 INSERT 成功 {} 个，UPDATE 成功 {} 个",
            insertList.size(), insertCount, updateCount);
}

                // 20260811-陈伟华-修复：INSERT 后统一回填 parentChildRefs 中的子节点 parentId。
                // 因为 DFS 顺序保证父在前子在后，但父 INSERT 完时子还没 INSERT。
                // 全部 INSERT 后，子 page.id 都已生成，父 page.id 也已生成，统一回填 + 一次性 UPDATE。
                if (!parentChildRefs.isEmpty()) {
                    for (ParentChildRef ref : parentChildRefs) {
                        SysDesignPage parent = ref.parent;
                        SysDesignPage child = ref.child;
                        if (parent != null && child != null && parent.getId() != null) {
                            child.setParentId(parent.getId());
                        }
                    }
                }
                // 2026-09-16 chenweihua：全量校正 parent_id（含顶层置 null）。
                // updateById 默认 NOT_NULL 策略写不进 null，子页升一级后库里会残留旧父。
                for (SysDesignPage child : insertList) {
                    if (child.getId() == null) {
                        continue;
                    }
                    com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<SysDesignPage> up =
                            new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<>();
                    up.eq(SysDesignPage::getId, child.getId())
                            .set(SysDesignPage::getParentId, child.getParentId());
                    pageMapper.update(null, up);
                }
                if (!parentChildRefs.isEmpty()) {
                    log.info("[saveDesignData] 回填 {} 个父子关联 (userId={})", parentChildRefs.size(), userId);
                }
            }

            // ---------- 3) 写 globalSettings / userPreferences 到 workspace ----------
            // 即使 templates 为空，也要保存设置项
            // 注意：必须在 BO 上设 userId，否则 SysDesignWorkspaceServiceImpl.saveOrUpdate 中
            // BeanUtil.copyProperties(bo, workspace) 会把 workspace.userId 覆盖成 null，
            // 触发 NOT NULL 约束异常。我们这里显式传入，绕开 service 实现的 copy 顺序问题。
            SysDesignWorkspaceBo bo = new SysDesignWorkspaceBo();
            bo.setUserId(userId);
            R<SysDesignWorkspaceVo> existingWs = workspaceService.getOrCreate(userId);
            String oldGs = existingWs != null && existingWs.getData() != null
                    ? existingWs.getData().getGlobalSettings() : null;
            String oldUp = existingWs != null && existingWs.getData() != null
                    ? existingWs.getData().getUserPreferences() : null;
            bo.setGlobalSettings(mergeWorkspaceSettings(oldGs, globalSettings, projectId));
            bo.setUserPreferences(mergeWorkspaceSettings(oldUp, userPreferences, projectId));
            workspaceService.saveOrUpdate(userId, bo);

            log.info("[saveDesignData] 全量保存成功 userId={}, templates={}",
                    userId, templatesArray == null ? 0 : templatesArray.size());
            if (!skippedUnauthorizedDeletes.isEmpty()) {
                Map<String, Object> data = new HashMap<>();
                data.put("skippedUnauthorizedDeletes", skippedUnauthorizedDeletes);
                return R.ok(data);
            }
            return R.ok();
        } catch (Exception e) {
            log.error("[saveDesignData] 全量保存失败", e);
            return R.fail("全量保存失败: " + e.getMessage());
        }
    }

    /**
     * 20260810-陈伟华-获取设计菜单 ID
     * <p>
     * 兼容 design 前端 design.ts 中的 getDesignMenu（无 Id 后缀）调用。
     * 内部语义与 /menu/getDesignMenuId 完全一致：用 Redis 存储设计菜单 ID（菜单管理用）。
     * 返回结构 { menuId: Long | null }。
     */
    @Operation(summary = "获取设计菜单信息", description = "兼容 design 前端 /menu/getDesignMenu 调用")
    @GetMapping("/menu/getDesignMenu")
    @SaCheckLogin
    public R<Map<String, Object>> getDesignMenu() {
        try {
            if (redissonClient == null) {
                return R.fail("Redis 未配置");
            }
            RBucket<String> bucket = redissonClient.getBucket(DESIGN_MENU_ID_KEY);
            String menuId = bucket.get();
            Map<String, Object> result = new HashMap<>();
            result.put("menuId", menuId != null ? Long.parseLong(menuId) : null);
            return R.ok(result);
        } catch (Exception e) {
            log.warn("[getDesignMenu] 获取设计菜单失败", e);
            return R.fail("获取设计菜单失败");
        }
    }

    /**
     * 20260810-陈伟华-设置设计菜单 ID
     * <p>
     * 兼容 design 前端 design.ts 中的 setDesignMenu（无 Id 后缀）调用。
     * 内部语义与 /menu/setDesignMenuId 完全一致：用 Redis 存储设计菜单 ID。
     */
    @Operation(summary = "设置设计菜单", description = "兼容 design 前端 /menu/setDesignMenu 调用")
    @SaCheckPermission("system:designSystem:edit")
    @PostMapping("/menu/setDesignMenu")
    @SaCheckLogin
    public R<Void> setDesignMenu(@Parameter(description = "菜单ID") @RequestParam Long menuId) {
        try {
            if (redissonClient == null) {
                return R.fail("Redis 未配置");
            }
            if (menuId == null || menuId <= 0) {
                return R.fail("菜单ID不合法");
            }
            RBucket<String> bucket = redissonClient.getBucket(DESIGN_MENU_ID_KEY);
            bucket.set(String.valueOf(menuId));
            return R.ok();
        } catch (Exception e) {
            log.warn("[setDesignMenu] 设置设计菜单失败", e);
            return R.fail("设置设计菜单失败");
        }
    }

    /**
     * 20260810-陈伟华-获取系统配置
     * <p>
     * 兼容 design 前端 design/api/config.ts 中的 findConfigData。
     * 设计器使用此接口设置浏览器标题、favicon。
     * <p>
     * 返回字段：
     * <ul>
     *   <li>systemTitle      - 浏览器标题（兼容多种 config_key：sys.app.title / sys.title / system.title）</li>
     *   <li>systemTitleIcon  - favicon URL（兼容多种 config_key：sys.app.icon / sys.icon / system.icon）</li>
     * </ul>
     * 如果某项配置不存在，返回空字符串而非 null，避免前端 null 报错。
     * <p>
     * 注：本接口为公开接口（不加 @SaCheckLogin），方便设计器独立访问。
     */
    @Operation(summary = "获取系统配置", description = "返回 systemTitle / systemTitleIcon，用于浏览器标题与 favicon")
    @PostMapping("/config/getSystem")
    public R<Map<String, Object>> getSystem() {
        String title = "";
        String icon = "";
        if (configService != null) {
            // 兼容多种历史命名，按优先级依次尝试
            title = firstNonBlankConfig(configService,
                    "sys.app.title", "sys.title", "system.title", "systemTitle");
            icon = firstNonBlankConfig(configService,
                    "sys.app.icon", "sys.icon", "system.icon", "systemTitleIcon");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("systemTitle", title);
        result.put("systemTitleIcon", icon);
        return R.ok(result);
    }

    /**
     * 20260810-陈伟华-工具方法：按顺序尝试多个 configKey，返回第一个非空值。
     * 任意 key 查询异常不影响其他 key。
     */
    private static String firstNonBlankConfig(ISysConfigService svc, String... keys) {
        if (svc == null || keys == null) return "";
        for (String key : keys) {
            try {
                String v = svc.selectConfigByKey(key);
                if (v != null && !v.isBlank()) {
                    return v;
                }
            } catch (Exception ignore) {
                /* 继续尝试下一个 key */
            }
        }
        return "";
    }

    /**
     * 20260811-陈伟华-工具方法：递归对嵌套 templates 的 children 按 sort 升序排序。
     * getDesignData 还原平表 → 树形结构后，每层 children 需要按 sort 升序排列，
     * 否则前端 PageTree 显示顺序错乱。
     */
    private static void sortChildrenRecursively(List<Map<String, Object>> templates) {
        if (templates == null || templates.isEmpty()) return;
        for (Map<String, Object> tpl : templates) {
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> children = (List<Map<String, Object>>) tpl.get("children");
            if (children != null && !children.isEmpty()) {
                children.sort((a, b) -> {
                    Integer sa = (Integer) a.getOrDefault("sort", 0);
                    Integer sb = (Integer) b.getOrDefault("sort", 0);
                    return Integer.compare(sa == null ? 0 : sa, sb == null ? 0 : sb);
                });
                sortChildrenRecursively(children);
            }
        }
    }
}
