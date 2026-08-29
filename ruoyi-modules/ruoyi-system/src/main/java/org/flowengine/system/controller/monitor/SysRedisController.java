package org.flowengine.system.controller.monitor;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.web.core.BaseController;
import org.flowengine.system.domain.bo.RedisKeyValueBo;
import org.flowengine.system.service.impl.SysRedisService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Map;

/**
 * Redis 管理控制器
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/monitor/redis")
public class SysRedisController extends BaseController {

    private final SysRedisService redisService;

    /**
     * 获取 Redis 服务器信息
     */
    @SaCheckPermission("monitor:redis:list")
    @GetMapping("/info")
    public R<Map<String, Object>> getServerInfo() {
        return R.ok(redisService.getServerInfo());
    }

    /**
     * 搜索键列表
     *
     * @param pattern 匹配模式（支持 * ?）
     * @param page    页码
     * @param size    每页大小
     */
    @SaCheckPermission("monitor:redis:list")
    @GetMapping("/keys")
    public R<Map<String, Object>> searchKeys(
            @RequestParam(required = false, defaultValue = "*") String pattern,
            @RequestParam(required = false, defaultValue = "1") int page,
            @RequestParam(required = false, defaultValue = "50") int size) {
        return R.ok(redisService.searchKeys(pattern, page, size));
    }

    /**
     * 获取键详细信息
     *
     * @param key 键名
     */
    @SaCheckPermission("monitor:redis:list")
    @GetMapping("/key/{key}")
    public R<Map<String, Object>> getKeyInfo(@PathVariable String key) {
        return R.ok(redisService.getKeyInfo(key));
    }

    /**
     * 获取键的值
     *
     * @param key 键名
     */
    @SaCheckPermission("monitor:redis:list")
    @GetMapping("/value/{key}")
    public R<Map<String, Object>> getValue(@PathVariable String key) {
        return R.ok(redisService.getValue(key));
    }

    /**
     * 设置 String 类型的值
     */
    @SaCheckPermission("monitor:redis:edit")
    @PostMapping("/string")
    public R<Void> setString(@Validated @RequestBody RedisKeyValueBo bo) {
        if (redisService.setValue(bo.getKey(), bo.getValue(), bo.getExpire())) {
            return R.ok();
        }
        return R.fail("设置值失败");
    }

    /**
     * 设置 Hash 字段值
     */
    @SaCheckPermission("monitor:redis:edit")
    @PostMapping("/hash")
    public R<Void> setHash(@RequestParam String key, @RequestParam String field, @RequestParam String value) {
        if (redisService.setHashValue(key, field, value)) {
            return R.ok();
        }
        return R.fail("设置 Hash 字段失败");
    }

    /**
     * 添加 List 元素
     */
    @SaCheckPermission("monitor:redis:edit")
    @PostMapping("/list")
    public R<Void> addListElement(@RequestParam String key, @RequestParam String value) {
        if (redisService.addListElement(key, value)) {
            return R.ok();
        }
        return R.fail("添加 List 元素失败");
    }

    /**
     * 添加 Set 元素
     */
    @SaCheckPermission("monitor:redis:edit")
    @PostMapping("/set")
    public R<Void> addSetElement(@RequestParam String key, @RequestParam String value) {
        if (redisService.addSetElement(key, value)) {
            return R.ok();
        }
        return R.fail("添加 Set 元素失败");
    }

    /**
     * 添加 ZSet 元素
     */
    @SaCheckPermission("monitor:redis:edit")
    @PostMapping("/zset")
    public R<Void> addZSetElement(
            @RequestParam String key,
            @RequestParam String value,
            @RequestParam(defaultValue = "0") double score) {
        if (redisService.addZSetElement(key, value, score)) {
            return R.ok();
        }
        return R.fail("添加 ZSet 元素失败");
    }

    /**
     * 删除键
     */
    @SaCheckPermission("monitor:redis:remove")
    @DeleteMapping("/key/{key}")
    public R<Void> deleteKey(@PathVariable String key) {
        if (redisService.deleteKey(key)) {
            return R.ok("删除成功");
        }
        return R.fail("删除失败，键可能不存在");
    }

    /**
     * 批量删除键
     */
    @SaCheckPermission("monitor:redis:remove")
    @DeleteMapping("/keys")
    public R<Void> deleteKeys(@RequestParam(required = false, defaultValue = "*") String pattern) {
        long count = redisService.deleteKeys(pattern);
        return R.ok("已删除 " + count + " 个键");
    }

    /**
     * 删除 ZSet 字段
     */
    @SaCheckPermission("monitor:redis:remove")
    @DeleteMapping("/hash/{key}/{field}")
    public R<Void> deleteHashField(@PathVariable String key, @PathVariable String field) {
        if (redisService.deleteHashField(key, field)) {
            return R.ok();
        }
        return R.fail("删除 Hash 字段失败");
    }

    /**
     * 删除 List 指定元素
     */
    @SaCheckPermission("monitor:redis:remove")
    @DeleteMapping("/list/{key}")
    public R<Void> deleteListElement(@PathVariable String key, @RequestParam String value) {
        if (redisService.deleteListElement(key, value)) {
            return R.ok("删除 List 元素成功");
        }
        return R.fail("删除 List 元素失败");
    }

    /**
     * 删除 Set 指定元素
     */
    @SaCheckPermission("monitor:redis:remove")
    @DeleteMapping("/set/{key}")
    public R<Void> deleteSetElement(@PathVariable String key, @RequestParam String value) {
        if (redisService.deleteSetElement(key, value)) {
            return R.ok("删除 Set 元素成功");
        }
        return R.fail("删除 Set 元素失败");
    }

    /**
     * 删除 ZSet 指定元素
     */
    @SaCheckPermission("monitor:redis:remove")
    @DeleteMapping("/zset/{key}")
    public R<Void> deleteZSetElement(@PathVariable String key, @RequestParam String value) {
        if (redisService.deleteZSetElement(key, value)) {
            return R.ok("删除 ZSet 元素成功");
        }
        return R.fail("删除 ZSet 元素失败");
    }

    /**
     * 设置 TTL
     */
    @SaCheckPermission("monitor:redis:edit")
    @PutMapping("/expire/{key}")
    public R<Void> setExpire(@PathVariable String key, @RequestParam long expire) {
        if (redisService.setExpire(key, expire)) {
            return R.ok();
        }
        return R.fail("设置 TTL 失败");
    }

    /**
     * 重命名键
     */
    @SaCheckPermission("monitor:redis:edit")
    @PutMapping("/rename")
    public R<Void> renameKey(@RequestParam String oldKey, @RequestParam String newKey) {
        if (redisService.exists(newKey)) {
            return R.fail("目标键已存在");
        }
        if (redisService.renameKey(oldKey, newKey)) {
            return R.ok();
        }
        return R.fail("重命名失败");
    }

    /**
     * 检查键是否存在
     */
    @SaCheckPermission("monitor:redis:list")
    @GetMapping("/exists/{key}")
    public R<Boolean> exists(@PathVariable String key) {
        return R.ok(redisService.exists(key));
    }

    /**
     * 执行 LUA 脚本
     */
    @SaCheckPermission("monitor:redis:edit")
    @PostMapping("/script")
    public R<Map<String, Object>> executeScript(@RequestBody Map<String, Object> body) {
        String script = (String) body.get("script");
        if (script == null || script.isEmpty()) {
            return R.fail("script 参数不能为空");
        }
        Map<String, Object> result = redisService.executeScript(script, null, null);
        if (Boolean.TRUE.equals(result.get("success"))) {
            return R.ok(result);
        }
        return R.fail(result.get("error") != null ? result.get("error").toString() : "执行失败");
    }

    /**
     * 导出键值（JSON 格式）
     *
     * @param pattern 匹配模式，支持 * ?
     * @param limit 最大导出数量（防止内存溢出）
     */
    @SaCheckPermission("monitor:redis:list")
    @GetMapping("/export")
    public void exportKeys(
            @RequestParam(required = false, defaultValue = "*") String pattern,
            @RequestParam(required = false, defaultValue = "1000") int limit,
            HttpServletResponse response) {
        try {
            String json = redisService.exportKeys(pattern, limit);
            response.setContentType("application/json;charset=UTF-8");
            response.setHeader("Content-Disposition",
                "attachment;filename=redis-export-" + System.currentTimeMillis() + ".json");
            response.getWriter().write(json);
            response.getWriter().flush();
        } catch (Exception e) {
            log.error("导出 Redis 数据失败", e);
            try {
                response.setContentType("application/json;charset=UTF-8");
                response.setStatus(HttpServletResponse.SC_OK);
                response.getWriter().write("{\"error\":\"" + e.getMessage() + "\"}");
                response.getWriter().flush();
            } catch (Exception ignored) {}
        }
    }

    /**
     * 导入键值（JSON 格式）
     *
     * @param data JSON 格式的键值数据
     * @param overwrite 是否覆盖已存在的键
     */
    @SaCheckPermission("monitor:redis:edit")
    @PostMapping("/import")
    public R<Map<String, Object>> importKeys(
            @RequestBody Map<String, Object> data) {
        try {
            String jsonData = (String) data.get("data");
            boolean overwrite = Boolean.TRUE.equals(data.get("overwrite"));
            Map<String, Object> result = redisService.importKeys(jsonData, overwrite);
            return R.ok(result);
        } catch (Exception e) {
            log.error("导入 Redis 数据失败", e);
            return R.fail("导入失败: " + e.getMessage());
        }
    }
}
