package org.flowengine.teable.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.teable.service.TeableProxyService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Teable 多维表格代理控制器。
 *
 * 20261113-chenweihua：OA 侧统一入口 /teable/**——OA 鉴权（全局登录拦截）+
 * 细粒度权限注解后转发 Teable open-api。API key 只存服务端（TeableApiClient 注入），
 * 前端与产物绝不持有；分享走 Teable shareId 能力凭证，OA token 不进第三方 URL。
 * 数据归 Teable 所有，响应透传 JsonNode（R 包装），分页/过滤下推 Teable。
 */
@Slf4j
@RestController
@RequestMapping("/teable")
@RequiredArgsConstructor
public class TeableController {

    private final TeableProxyService service;

    // ── 集成状态（登录即可查，前端据此渲染启用/未配置/不可达提示） ──────

    @GetMapping("/status")
    public R<Map<String, Object>> status() {
        return R.ok(service.status());
    }

    // ── Space ────────────────────────────────────────────────────────

    @SaCheckPermission("teable:space:list")
    @GetMapping("/space")
    public R<JsonNode> listSpaces() {
        return R.ok(service.listSpaces());
    }

    // ── Base ─────────────────────────────────────────────────────────

    @SaCheckPermission("teable:base:list")
    @GetMapping("/base")
    public R<JsonNode> listBases() {
        return R.ok(service.listBases());
    }

    @SaCheckPermission("teable:base:add")
    @PostMapping("/base")
    public R<JsonNode> createBase(@RequestBody Map<String, Object> body) {
        return R.ok(service.createBase(body));
    }

    @SaCheckPermission("teable:base:query")
    @GetMapping("/base/{baseId}")
    public R<JsonNode> getBase(@PathVariable String baseId) {
        return R.ok(service.getBase(baseId));
    }

    @SaCheckPermission("teable:base:edit")
    @PatchMapping("/base/{baseId}")
    public R<JsonNode> updateBase(@PathVariable String baseId, @RequestBody Map<String, Object> body) {
        return R.ok(service.updateBase(baseId, body));
    }

    @SaCheckPermission("teable:base:remove")
    @DeleteMapping("/base/{baseId}")
    public R<JsonNode> deleteBase(@PathVariable String baseId) {
        return R.ok(service.deleteBase(baseId));
    }

    // ── Table ────────────────────────────────────────────────────────

    @SaCheckPermission("teable:table:list")
    @GetMapping("/base/{baseId}/table")
    public R<JsonNode> listTables(@PathVariable String baseId) {
        return R.ok(service.listTables(baseId));
    }

    @SaCheckPermission("teable:table:add")
    @PostMapping("/base/{baseId}/table")
    public R<JsonNode> createTable(@PathVariable String baseId, @RequestBody Map<String, Object> body) {
        return R.ok(service.createTable(baseId, body));
    }

    @SaCheckPermission("teable:table:list")
    @GetMapping("/base/{baseId}/table/{tableId}")
    public R<JsonNode> getTable(@PathVariable String baseId, @PathVariable String tableId) {
        return R.ok(service.getTable(baseId, tableId));
    }

    @SaCheckPermission("teable:table:edit")
    @PatchMapping("/base/{baseId}/table/{tableId}")
    public R<JsonNode> updateTable(@PathVariable String baseId, @PathVariable String tableId,
                                   @RequestBody Map<String, Object> body) {
        return R.ok(service.updateTable(baseId, tableId, body));
    }

    @SaCheckPermission("teable:table:remove")
    @DeleteMapping("/base/{baseId}/table/{tableId}")
    public R<JsonNode> deleteTable(@PathVariable String baseId, @PathVariable String tableId) {
        return R.ok(service.deleteTable(baseId, tableId));
    }

    @SaCheckPermission("teable:table:add")
    @PostMapping("/base/{baseId}/table/{tableId}/duplicate")
    public R<JsonNode> duplicateTable(@PathVariable String baseId, @PathVariable String tableId,
                                      @RequestBody(required = false) Map<String, Object> body) {
        return R.ok(service.duplicateTable(baseId, tableId, body != null ? body : Map.of()));
    }

    // ── Field ────────────────────────────────────────────────────────

    @SaCheckPermission("teable:table:list")
    @GetMapping("/table/{tableId}/field")
    public R<JsonNode> listFields(@PathVariable String tableId) {
        return R.ok(service.listFields(tableId));
    }

    @SaCheckPermission("teable:table:edit")
    @PostMapping("/table/{tableId}/field")
    public R<JsonNode> createField(@PathVariable String tableId, @RequestBody Map<String, Object> body) {
        return R.ok(service.createField(tableId, body));
    }

    @SaCheckPermission("teable:table:edit")
    @PatchMapping("/table/{tableId}/field/{fieldId}")
    public R<JsonNode> updateField(@PathVariable String tableId, @PathVariable String fieldId,
                                   @RequestBody Map<String, Object> body) {
        return R.ok(service.updateField(tableId, fieldId, body));
    }

    @SaCheckPermission("teable:table:edit")
    @DeleteMapping("/table/{tableId}/field/{fieldId}")
    public R<JsonNode> deleteField(@PathVariable String tableId, @PathVariable String fieldId) {
        return R.ok(service.deleteField(tableId, fieldId));
    }

    // ── Record ───────────────────────────────────────────────────────

    @SaCheckPermission("teable:record:list")
    @GetMapping("/table/{tableId}/record")
    public R<JsonNode> listRecords(@PathVariable String tableId, @RequestParam Map<String, String> query) {
        return R.ok(service.listRecords(tableId, query));
    }

    @SaCheckPermission("teable:record:query")
    @GetMapping("/table/{tableId}/record/{recordId}")
    public R<JsonNode> getRecord(@PathVariable String tableId, @PathVariable String recordId) {
        return R.ok(service.getRecord(tableId, recordId));
    }

    @SaCheckPermission("teable:record:add")
    @PostMapping("/table/{tableId}/record")
    public R<JsonNode> createRecord(@PathVariable String tableId, @RequestBody Map<String, Object> body) {
        return R.ok(service.createRecord(tableId, body));
    }

    @SaCheckPermission("teable:record:edit")
    @PatchMapping("/table/{tableId}/record/{recordId}")
    public R<JsonNode> updateRecord(@PathVariable String tableId, @PathVariable String recordId,
                                    @RequestBody Map<String, Object> body) {
        return R.ok(service.updateRecord(tableId, recordId, body));
    }

    @SaCheckPermission("teable:record:edit")
    @PatchMapping("/table/{tableId}/record")
    public R<JsonNode> batchUpdateRecords(@PathVariable String tableId, @RequestBody Map<String, Object> body) {
        return R.ok(service.batchUpdateRecords(tableId, body));
    }

    @SaCheckPermission("teable:record:remove")
    @DeleteMapping("/table/{tableId}/record/{recordId}")
    public R<JsonNode> deleteRecord(@PathVariable String tableId, @PathVariable String recordId) {
        return R.ok(service.deleteRecord(tableId, recordId));
    }

    @SaCheckPermission("teable:record:remove")
    @DeleteMapping("/table/{tableId}/record")
    public R<JsonNode> batchDeleteRecords(@PathVariable String tableId, @RequestParam String recordIds) {
        return R.ok(service.batchDeleteRecords(tableId, recordIds));
    }

    // ── View ─────────────────────────────────────────────────────────

    @SaCheckPermission("teable:table:list")
    @GetMapping("/table/{tableId}/view")
    public R<JsonNode> listViews(@PathVariable String tableId) {
        return R.ok(service.listViews(tableId));
    }

    @SaCheckPermission("teable:view:edit")
    @PostMapping("/table/{tableId}/view")
    public R<JsonNode> createView(@PathVariable String tableId, @RequestBody Map<String, Object> body) {
        return R.ok(service.createView(tableId, body));
    }

    @SaCheckPermission("teable:view:edit")
    @DeleteMapping("/table/{tableId}/view/{viewId}")
    public R<JsonNode> deleteView(@PathVariable String tableId, @PathVariable String viewId) {
        return R.ok(service.deleteView(tableId, viewId));
    }

    // ── Share（shareId 能力凭证，OA token 不进第三方 URL） ─────────────

    @SaCheckPermission("teable:share:edit")
    @PostMapping("/table/{tableId}/view/{viewId}/enable-share")
    public R<JsonNode> enableShare(@PathVariable String tableId, @PathVariable String viewId,
                                   @RequestBody(required = false) Map<String, Object> body) {
        return R.ok(service.enableShare(tableId, viewId, body != null ? body : Map.of()));
    }

    @SaCheckPermission("teable:share:edit")
    @PostMapping("/table/{tableId}/view/{viewId}/disable-share")
    public R<JsonNode> disableShare(@PathVariable String tableId, @PathVariable String viewId) {
        return R.ok(service.disableShare(tableId, viewId));
    }

    @SaCheckPermission("teable:share:edit")
    @PostMapping("/table/{tableId}/view/{viewId}/refresh-share-id")
    public R<JsonNode> refreshShareId(@PathVariable String tableId, @PathVariable String viewId) {
        return R.ok(service.refreshShareId(tableId, viewId));
    }

    @SaCheckPermission("teable:share:edit")
    @PutMapping("/table/{tableId}/view/{viewId}/share-meta")
    public R<JsonNode> updateShareMeta(@PathVariable String tableId, @PathVariable String viewId,
                                       @RequestBody Map<String, Object> body) {
        return R.ok(service.updateShareMeta(tableId, viewId, body));
    }
}