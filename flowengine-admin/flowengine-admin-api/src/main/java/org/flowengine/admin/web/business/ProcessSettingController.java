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

import java.util.HashMap;
import java.util.Map;

/**
 * 流程详情设置控制器
 * 路径：/system/process/*
 * 承载 process.vue / flow-setting.vue 的流程详情界面配置（宽度/插件/WPS/文件服务器/通知等）
 * 20261002-补齐：原 404 接口，KV 落库 sys_personal_config（process_config），
 * 保存必须 merge 旧值（前端每次只传部分字段，全量覆盖会丢字段）
 *
 * @author ChenWeihua
 */
@Slf4j
@RestController("feProcessSettingController")
@RequiredArgsConstructor
@Tag(name = "流程详情设置", description = "流程详情界面配置")
public class ProcessSettingController {

    /** KV 配置键：流程详情设置（getConfig/saveConfig） */
    private static final String KEY_PROCESS_CONFIG = "process_config";

    private final PersonalConfigService personalConfigService;
    private final ObjectMapper objectMapper;

    /**
     * 获取流程详情配置
     * 无配置返回带默认 id 的空对象（前端按字段存在性渐进填充）
     */
    @SaCheckLogin
    @GetMapping("/system/process/getConfig")
    @Operation(summary = "获取流程详情配置")
    public R<Map<String, Object>> getConfig() {
        String json = personalConfigService.getValue(KEY_PROCESS_CONFIG);
        if (!StringUtils.hasText(json)) {
            Map<String, Object> empty = new HashMap<>();
            empty.put("id", "1");
            return R.ok(empty);
        }
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> map = objectMapper.readValue(json, Map.class);
            if (map == null) {
                map = new HashMap<>();
            }
            map.putIfAbsent("id", "1");
            return R.ok(map);
        } catch (Exception e) {
            log.error("解析流程详情配置失败: {}", e.getMessage(), e);
            return R.fail("读取流程详情配置失败");
        }
    }

    /**
     * 保存流程详情配置（merge 写回，不覆盖未提交字段）
     * 前端每次只传 {id, 某几个字段}：先读旧 KV，合并后整体写回，杜绝丢字段
     * 20261002-整改：真实落库，写库失败返回 fail（杜绝假成功）
     */
    @SaCheckPermission("system:config:edit")
    @PostMapping("/system/process/saveConfig")
    @Operation(summary = "保存流程详情配置")
    public R<Void> saveConfig(@RequestBody Map<String, Object> data) {
        log.info("保存流程详情配置: keys={}", data == null ? null : data.keySet());
        try {
            String existing = personalConfigService.getValue(KEY_PROCESS_CONFIG);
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
            merged.putIfAbsent("id", "1");
            String json = objectMapper.writeValueAsString(merged);
            boolean ok = personalConfigService.saveValue(KEY_PROCESS_CONFIG, json, "流程详情配置");
            return ok ? R.ok() : R.fail("流程详情配置保存失败");
        } catch (Exception e) {
            log.error("保存流程详情配置失败: {}", e.getMessage(), e);
            return R.fail("流程详情配置保存失败");
        }
    }
}