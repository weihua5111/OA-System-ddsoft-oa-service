package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.infrastructure.business.mapper.OaPlanningMapper;
import org.flowengine.common.core.domain.R;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * OA流程计划控制器
 * 路径：/admin/oa/planning/*
 * 承载 flow-setting.vue / demo-mode.vue 的时间/文件/用户存储计划配置，
 * 20261002-补齐：原 404 接口，落库 sys_oa_planning，保存失败返回 fail（杜绝假成功）
 *
 * @author ChenWeihua
 */
@Slf4j
@RestController("feOaPlanningController")
@RequiredArgsConstructor
@Tag(name = "OA流程计划", description = "流程计划配置（flow-setting/demo-mode）")
public class OaPlanningController {

    private static final String TYPE_TIME = "time";
    private static final String TYPE_FILE = "file";
    private static final String TYPE_USER = "user";

    private final OaPlanningMapper oaPlanningMapper;
    private final ObjectMapper objectMapper;

    // ==================== 查询 ====================

    /**
     * 获取全部流程计划（时间/文件/用户存储三组）
     * 前端 flow-setting 期望 {oaplanning, fileplanning, userplanning} 对象结构
     */
    @SaCheckLogin
    @GetMapping("/admin/oa/planning/getAllOaPlanning")
    @Operation(summary = "获取全部流程计划")
    public R<Map<String, Object>> getAllOaPlanning() {
        Map<String, Object> result = new HashMap<>();
        result.put("oaplanning", loadByType(TYPE_TIME));
        result.put("fileplanning", loadByType(TYPE_FILE));
        result.put("userplanning", loadByType(TYPE_USER));
        return R.ok(result);
    }

    // ==================== 保存 ====================

    /**
     * 保存时间计划（新增或更新，整条 item upsert）
     * 前端传整条对象：id 存在且库中有记录则更新；否则新增（忽略前端临时 id，用库自增）
     */
    @SaCheckPermission("system:config:edit")
    @PostMapping("/admin/oa/planning/saveTimePlanning")
    @Operation(summary = "保存时间计划")
    public R<Void> saveTimePlanning(@RequestBody Map<String, Object> item) {
        return savePlanning(TYPE_TIME, item);
    }

    /**
     * 保存文件计划（新增或更新）
     */
    @SaCheckPermission("system:config:edit")
    @PostMapping("/admin/oa/planning/saveFilePlanning")
    @Operation(summary = "保存文件计划")
    public R<Void> saveFilePlanning(@RequestBody Map<String, Object> item) {
        return savePlanning(TYPE_FILE, item);
    }

    /**
     * 保存用户存储计划（新增或更新）
     */
    @SaCheckPermission("system:config:edit")
    @PostMapping("/admin/oa/planning/saveUserPlanning")
    @Operation(summary = "保存用户存储计划")
    public R<Void> saveUserPlanning(@RequestBody Map<String, Object> item) {
        return savePlanning(TYPE_USER, item);
    }

    // ==================== 删除 ====================

    /**
     * 删除流程计划（逻辑删除，幂等：不存在也返回成功）
     * 前端 delPlanning 传列表项 id（可能是 Date.now() 临时值，未保存项不落库）
     */
    @SaCheckPermission("system:config:edit")
    @GetMapping("/admin/oa/planning/delPlanning")
    @Operation(summary = "删除流程计划")
    public R<Void> delPlanning(@RequestParam("id") Long id) {
        log.info("删除流程计划: id={}", id);
        if (id == null) {
            return R.ok();
        }
        try {
            oaPlanningMapper.logicDelete(id);
            return R.ok();
        } catch (Exception e) {
            log.error("删除流程计划失败: id={}, err={}", id, e.getMessage(), e);
            return R.fail("删除流程计划失败");
        }
    }

    // ==================== 私有方法 ====================

    /** 按类型加载计划列表：每条 {id, ...content 展开字段} */
    private List<Map<String, Object>> loadByType(String planningType) {
        List<Map<String, Object>> rows = oaPlanningMapper.selectByType(planningType);
        List<Map<String, Object>> result = new ArrayList<>();
        if (rows == null) {
            return result;
        }
        for (Map<String, Object> row : rows) {
            try {
                Map<String, Object> item = new HashMap<>();
                item.put("id", row.get("id"));
                String content = (String) row.get("content");
                if (StringUtils.hasText(content)) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> fields = objectMapper.readValue(content, Map.class);
                    if (fields != null) {
                        item.putAll(fields);
                    }
                }
                result.add(item);
            } catch (Exception e) {
                log.error("解析流程计划内容失败: id={}, err={}", row.get("id"), e.getMessage(), e);
            }
        }
        return result;
    }

    /** 保存计划（upsert）：id 非空且库中存在 → 更新；否则新增（库自增 id） */
    private R<Void> savePlanning(String planningType, Map<String, Object> item) {
        if (item == null) {
            return R.fail("计划数据不能为空");
        }
        try {
            String content = objectMapper.writeValueAsString(item);
            Object idObj = item.get("id");
            Long id = null;
            if (idObj != null) {
                try {
                    id = Long.valueOf(String.valueOf(idObj));
                } catch (NumberFormatException e) {
                    // 前端临时 id（如 Date.now()）非库记录 id，按新增处理
                    id = null;
                }
            }
            boolean updated = false;
            if (id != null) {
                Map<String, Object> existing = oaPlanningMapper.selectById(id);
                if (existing != null) {
                    updated = oaPlanningMapper.updateContent(id, content) > 0;
                }
            }
            if (!updated) {
                // 新增：忽略前端临时 id，content 中仍保留前端 id 字段以便回显兼容
                oaPlanningMapper.insert(planningType, content);
            }
            return R.ok();
        } catch (Exception e) {
            log.error("保存流程计划失败: type={}, err={}", planningType, e.getMessage(), e);
            return R.fail("保存流程计划失败");
        }
    }
}