package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.PersonalConfigService;
import org.flowengine.common.core.domain.R;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * OA任务设置控制器
 * 路径：/admin/oatask/*
 * 承载 task-setting.vue 的任务超时提醒/任务权限配置，
 * 20261002-补齐：原 404 接口，KV 落库 sys_personal_config，保存失败返回 fail（杜绝假成功）
 *
 * @author ChenWeihua
 */
@Slf4j
@RestController("feOaTaskSettingController")
@RequiredArgsConstructor
@Tag(name = "OA任务设置", description = "任务提醒与任务权限配置")
public class OaTaskSettingController {

    /** KV 配置键：任务提醒选项（数组 [{type:1,...},{type:2,...}]） */
    private static final String KEY_TASK_NOTICE_OPTION = "task_notice_option";
    /** KV 配置键：任务权限（{ckList, jkList}） */
    private static final String KEY_TASK_AUTH = "task_auth";

    private final PersonalConfigService personalConfigService;
    private final ObjectMapper objectMapper;

    // ==================== 任务提醒选项 ====================

    /**
     * 获取任务提醒选项
     * 前端期望数组 [ {type:1, minutes, memberType, noticeType}, {type:2, ...} ]，取[0]/[1]
     */
    @SaCheckLogin
    @GetMapping("/admin/oatask/getTaskNoticeOption")
    @Operation(summary = "获取任务提醒选项")
    public R<List<Map<String, Object>>> getTaskNoticeOption() {
        String json = personalConfigService.getValue(KEY_TASK_NOTICE_OPTION);
        if (!StringUtils.hasText(json)) {
            return R.ok(new ArrayList<>());
        }
        try {
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> list = objectMapper.readValue(json, List.class);
            return R.ok(list == null ? new ArrayList<>() : list);
        } catch (Exception e) {
            log.error("解析任务提醒选项失败: {}", e.getMessage(), e);
            return R.fail("读取任务提醒选项失败");
        }
    }

    /**
     * 保存任务提醒选项（body 为完整数组）
     * 20261002-整改：真实落库，写库失败返回 fail（杜绝假成功）
     */
    @SaCheckPermission("system:config:edit")
    @PostMapping("/admin/oatask/saveTaskNoticeOption")
    @Operation(summary = "保存任务提醒选项")
    public R<Void> saveTaskNoticeOption(@RequestBody List<Map<String, Object>> data) {
        log.info("保存任务提醒选项: {}", data == null ? 0 : data.size());
        try {
            String json = objectMapper.writeValueAsString(data == null ? new ArrayList<>() : data);
            boolean ok = personalConfigService.saveValue(KEY_TASK_NOTICE_OPTION, json, "任务提醒选项");
            return ok ? R.ok() : R.fail("任务提醒选项保存失败");
        } catch (Exception e) {
            log.error("保存任务提醒选项失败: {}", e.getMessage(), e);
            return R.fail("任务提醒选项保存失败");
        }
    }

    // ==================== 任务权限 ====================

    /**
     * 获取任务权限
     * 前端期望 {ckList:[...], jkList:[...]}
     */
    @SaCheckLogin
    @GetMapping("/admin/oatask/getTaskAuth")
    @Operation(summary = "获取任务权限")
    public R<Map<String, Object>> getTaskAuth() {
        String json = personalConfigService.getValue(KEY_TASK_AUTH);
        if (!StringUtils.hasText(json)) {
            Map<String, Object> empty = new HashMap<>();
            empty.put("ckList", new ArrayList<>());
            empty.put("jkList", new ArrayList<>());
            return R.ok(empty);
        }
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> map = objectMapper.readValue(json, Map.class);
            if (map == null) {
                map = new HashMap<>();
            }
            map.putIfAbsent("ckList", new ArrayList<>());
            map.putIfAbsent("jkList", new ArrayList<>());
            return R.ok(map);
        } catch (Exception e) {
            log.error("解析任务权限失败: {}", e.getMessage(), e);
            return R.fail("读取任务权限失败");
        }
    }

    /**
     * 保存任务权限（body 为 {ckList, jkList}）
     * 20261002-整改：真实落库，写库失败返回 fail（杜绝假成功）
     */
    @SaCheckPermission("system:config:edit")
    @PostMapping("/admin/oatask/saveTaskAuth")
    @Operation(summary = "保存任务权限")
    public R<Void> saveTaskAuth(@RequestBody Map<String, Object> data) {
        log.info("保存任务权限: ckList={}, jkList={}",
                data == null || data.get("ckList") == null ? 0 : ((List<?>) data.get("ckList")).size(),
                data == null || data.get("jkList") == null ? 0 : ((List<?>) data.get("jkList")).size());
        try {
            String json = objectMapper.writeValueAsString(data == null ? new HashMap<>() : data);
            boolean ok = personalConfigService.saveValue(KEY_TASK_AUTH, json, "任务权限");
            return ok ? R.ok() : R.fail("任务权限保存失败");
        } catch (Exception e) {
            log.error("保存任务权限失败: {}", e.getMessage(), e);
            return R.fail("任务权限保存失败");
        }
    }
}