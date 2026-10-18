package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.AppService;
import org.flowengine.admin.application.business.service.PersonalConfigService;
import org.flowengine.admin.domain.model.business.entity.AppEntity;
import org.flowengine.admin.infrastructure.business.mapper.CmsPublicMapper;
import org.flowengine.common.core.domain.R;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * 应用分类/首页/个人设置控制器
 * 路径：/admin/application/*、/admin/questions/*、/admin/setSystem/*
 * 承载 app-classify-setting.vue 的应用列表、首页设置、个人信息，
 * 20261002-补齐：原 404 接口，KV 落库 sys_personal_config（app_persion/app_index_setting），
 * 保存必须 merge 旧值（前端每次只传部分字段），写库失败返回 fail（杜绝假成功）
 *
 * @author ChenWeihua
 */
@Slf4j
@RestController("feApplicationSettingController")
@RequiredArgsConstructor
@Tag(name = "应用分类设置", description = "应用列表/首页设置/个人信息配置")
public class ApplicationSettingController {

    /** KV 配置键：个人信息（getPersion/savePersion） */
    private static final String KEY_APP_PERSION = "app_persion";
    /** KV 配置键：首页设置（getFindIndexSetting/saveIndexSetting） */
    private static final String KEY_APP_INDEX_SETTING = "app_index_setting";

    private final PersonalConfigService personalConfigService;
    private final AppService appService;
    private final CmsPublicMapper cmsPublicMapper;
    private final ObjectMapper objectMapper;

    // ==================== 应用列表 ====================

    /**
     * 获取应用子分类列表值（app-classify 应用列表）
     * 复用 AppService.listShow() 返回 sys_app 显示列表，映射为 {id, name}
     */
    @SaCheckLogin
    @GetMapping("/admin/application/getSubclassListValue")
    @Operation(summary = "获取应用列表")
    public R<List<Map<String, Object>>> getSubclassListValue() {
        List<AppEntity> list = appService.listShow();
        List<Map<String, Object>> result = new ArrayList<>();
        if (list != null) {
            for (AppEntity app : list) {
                Map<String, Object> item = new HashMap<>();
                item.put("id", app.getId());
                item.put("name", app.getAppName());
                result.add(item);
            }
        }
        return R.ok(result);
    }

    // ==================== 个人信息 ====================

    /**
     * 获取个人信息（首页导航/底部导航）
     * 前端期望 {id, topApp, belowApp}，topApp/belowApp 为 JSON 字符串
     */
    @SaCheckLogin
    @GetMapping("/admin/application/getPersion")
    @Operation(summary = "获取个人信息")
    public R<Map<String, Object>> getPersion() {
        String json = personalConfigService.getValue(KEY_APP_PERSION);
        if (!StringUtils.hasText(json)) {
            return R.ok(new HashMap<>());
        }
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> map = objectMapper.readValue(json, Map.class);
            return R.ok(map == null ? new HashMap<>() : map);
        } catch (Exception e) {
            log.error("解析个人信息失败: {}", e.getMessage(), e);
            return R.fail("读取个人信息失败");
        }
    }

    /**
     * 保存个人信息（merge 写回）
     * 20261002-整改：真实落库，写库失败返回 fail（杜绝假成功）
     */
    @SaCheckPermission("system:config:edit")
    @PostMapping("/admin/application/savePersion")
    @Operation(summary = "保存个人信息")
    public R<Void> savePersion(@RequestBody Map<String, Object> data) {
        log.info("保存个人信息: keys={}", data == null ? null : data.keySet());
        try {
            String json = mergeAndSave(KEY_APP_PERSION, data, "个人信息");
            return json == null ? R.fail("个人信息保存失败") : R.ok();
        } catch (Exception e) {
            log.error("保存个人信息失败: {}", e.getMessage(), e);
            return R.fail("个人信息保存失败");
        }
    }

    // ==================== 首页设置 ====================

    /**
     * 获取首页设置（返回数组 [config]，前端取 res.data[0]）
     * 字段：id/indexRotation/newsDataSources/personalPanelApplication/... 均为 JSON 字符串
     */
    @SaCheckLogin
    @GetMapping("/admin/application/getFindIndexSetting")
    @Operation(summary = "获取首页设置")
    public R<List<Map<String, Object>>> getFindIndexSetting() {
        String json = personalConfigService.getValue(KEY_APP_INDEX_SETTING);
        List<Map<String, Object>> result = new ArrayList<>();
        if (!StringUtils.hasText(json)) {
            result.add(new HashMap<>());
            return R.ok(result);
        }
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> map = objectMapper.readValue(json, Map.class);
            result.add(map == null ? new HashMap<>() : map);
            return R.ok(result);
        } catch (Exception e) {
            log.error("解析首页设置失败: {}", e.getMessage(), e);
            return R.fail("读取首页设置失败");
        }
    }

    /**
     * 保存首页设置（merge 写回，前端每次只传部分字段）
     * 20261002-整改：真实落库，写库失败返回 fail（杜绝假成功）
     */
    @SaCheckPermission("system:config:edit")
    @PostMapping("/admin/application/saveIndexSetting")
    @Operation(summary = "保存首页设置")
    public R<Void> saveIndexSetting(@RequestBody Map<String, Object> data) {
        log.info("保存首页设置: keys={}", data == null ? null : data.keySet());
        try {
            String json = mergeAndSave(KEY_APP_INDEX_SETTING, data, "首页设置");
            return json == null ? R.fail("首页设置保存失败") : R.ok();
        } catch (Exception e) {
            log.error("保存首页设置失败: {}", e.getMessage(), e);
            return R.fail("首页设置保存失败");
        }
    }

    // ==================== 栏目/分类（/admin/questions/*） ====================

    /**
     * 获取栏目列表（info_column）
     * app-classify 栏目表：期望 [{id, name, ...}]
     */
    @SaCheckLogin
    @GetMapping("/admin/questions/getListColumn")
    @Operation(summary = "获取栏目列表")
    public R<List<Map<String, Object>>> getListColumn() {
        return R.ok(cmsPublicMapper.selectColumnList());
    }

    /**
     * 获取分类列表（fe_cms_category，按栏目ID过滤）
     * app-classify 分类下拉：期望 [{id, name, ...}]
     */
    @SaCheckLogin
    @GetMapping("/admin/questions/getListClass")
    @Operation(summary = "获取分类列表")
    public R<List<Map<String, Object>>> getListClass(@RequestParam("columnId") Long columnId) {
        return R.ok(cmsPublicMapper.selectClassList(columnId));
    }

    // ==================== 删除应用URL设置（/admin/setSystem/*） ====================

    /**
     * 删除应用URL设置（dleAppUrlSettin 保持旧拼写）
     * 前端删列表项时传该项 id（可能为 Date.now() 临时值，可能尚未落库）。
     * 幂等：从 KV 中尝试移除 id 匹配项；不存在视为已删除返回成功（前端随后 saveIndexSetting 整体持久化）
     */
    @SaCheckPermission("system:config:edit")
    @PostMapping("/admin/setSystem/dleAppUrlSettin")
    @Operation(summary = "删除应用URL设置")
    public R<Void> dleAppUrlSettin(@RequestParam("id") Long id) {
        log.info("删除应用URL设置: id={}", id);
        try {
            String json = personalConfigService.getValue(KEY_APP_INDEX_SETTING);
            if (StringUtils.hasText(json)) {
                @SuppressWarnings("unchecked")
                Map<String, Object> map = objectMapper.readValue(json, Map.class);
                if (map != null) {
                    boolean removed = removeByIdFromMap(map, id);
                    if (removed) {
                        String newJson = objectMapper.writeValueAsString(map);
                        boolean ok = personalConfigService.saveValue(KEY_APP_INDEX_SETTING, newJson, "首页设置");
                        if (!ok) {
                            return R.fail("删除应用URL设置失败");
                        }
                    }
                }
            }
            return R.ok();
        } catch (Exception e) {
            log.error("删除应用URL设置失败: {}", e.getMessage(), e);
            return R.fail("删除应用URL设置失败");
        }
    }

    // ==================== 私有方法 ====================

    /** 从 KV 配置的所有 JSON 数组字段中移除 id 匹配项，返回是否发生移除 */
    private boolean removeByIdFromMap(Map<String, Object> map, Long id) {
        boolean removed = false;
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            Object val = entry.getValue();
            if (val instanceof String s && s.trim().startsWith("[")) {
                try {
                    List<?> list = objectMapper.readValue(s, List.class);
                    if (list != null) {
                        // 20261002-整改：removeIf 返回值不再丢弃；仅当确有元素被移除时才写回并标记
                        boolean changed = list.removeIf(item -> {
                            if (item instanceof Map<?, ?> m) {
                                Object itemId = m.get("id");
                                return itemId != null && String.valueOf(itemId).equals(String.valueOf(id));
                            }
                            return false;
                        });
                        if (changed) {
                            entry.setValue(objectMapper.writeValueAsString(list));
                            removed = true;
                        }
                    }
                } catch (Exception ignored) {
                    // 非数组 JSON 字段跳过
                }
            }
        }
        return removed;
    }

    /** 读取旧 KV 合并新值写回，返回新 JSON；异常或写库失败返回 null */
    private String mergeAndSave(String configKey, Map<String, Object> data, String description) throws Exception {
        String existing = personalConfigService.getValue(configKey);
        Map<String, Object> merged = new HashMap<>();
        if (StringUtils.hasText(existing)) {
            @SuppressWarnings("unchecked")
            Map<String, Object> old = objectMapper.readValue(existing, Map.class);
            if (old != null) {
                merged.putAll(old);
            }
        }
        if (data != null) {
            merged.putAll(data);
        }
        String json = objectMapper.writeValueAsString(merged);
        boolean ok = personalConfigService.saveValue(configKey, json, description);
        return ok ? json : null;
    }
}