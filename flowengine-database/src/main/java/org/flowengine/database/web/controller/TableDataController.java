package org.flowengine.database.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.database.domain.dto.RowUpdateDTO;
import org.flowengine.database.domain.dto.SqlPreviewDTO;
import org.flowengine.database.service.ITableDataService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 20261013-chenweihua: 表数据行编辑控制器（B2）。
 *
 * <p><b>存在的理由</b>：Web 数据库管理最常用的场景是「查数据发现问题 → 直接改数据」，
 * 而不是写 SQL。在此之前只能靠手写 SQL 改，操作不可预览、不可审计。</p>
 *
 * <h2>🔴 与结构操作的分工</h2>
 * <p>本控制器只做<b>行级 DML</b>，对动态表单表（{@code fe_frm_fd_*_v1}）完全开放 ——
 * 在数据表格里编辑表单数据正是本模块的核心用途。
 * 结构保护在 {@link TableObjectController} 与 {@code SqlEditorServiceImpl}。</p>
 *
 * <h2>🔴 权限注解必须内联字面量（《规范》§5.8）</h2>
 * <p>数组初始化不是编译期常量表达式，抽成 String[] 常量会编译失败。</p>
 *
 * @author chenweihua
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/database/data")
@RequiredArgsConstructor
public class TableDataController {

    private final ITableDataService tableDataService;

    // ==================== 行编辑 ====================

    /**
     * 更新单行。
     *
     * <p>请求体：<code>{ "pkColumns": {"id":123}, "row": {"col1":"val1"} }</code></p>
     *
     * <p>返回更新后的<b>完整行</b>（用 {@code RETURNING *} 在库里取，
     * 避免「更新后再查一次」带来的并发窗口）。</p>
     */
    @SaCheckPermission("database:data:edit")
    @PostMapping("/table/{table}/update")
    public R<Map<String, Object>> updateRow(@RequestParam Long connectionId,
                                            @PathVariable String table,
                                            @RequestBody RowUpdateDTO dto) {
        Map<String, Object> row = tableDataService.updateRow(
                connectionId, table, dto, currentUserId(), currentUser(), clientIp());
        return R.ok("更新成功", row);
    }

    /**
     * 删除单行（<b>需 confirm=true</b>）。
     */
    @SaCheckPermission("database:data:remove")
    @PostMapping("/table/{table}/delete")
    public R<Integer> deleteRow(@RequestParam Long connectionId,
                                @PathVariable String table,
                                @RequestBody RowUpdateDTO dto) {
        int affected = tableDataService.deleteRow(
                connectionId, table, dto, currentUserId(), currentUser(), clientIp());
        return R.ok("删除成功", affected);
    }

    /**
     * 插入单行。
     */
    @SaCheckPermission("database:data:add")
    @PostMapping("/table/{table}/insert")
    public R<Map<String, Object>> insertRow(@RequestParam Long connectionId,
                                            @PathVariable String table,
                                            @RequestBody RowUpdateDTO dto) {
        Map<String, Object> row = tableDataService.insertRow(
                connectionId, table, dto, currentUserId(), currentUser(), clientIp());
        return R.ok("插入成功", row);
    }

    // ==================== 批量 ====================

    /**
     * 批量更新：<b>要么全成功，要么全回滚</b>。
     *
     * <p>⚠️ 不做「部分成功」：那是本模块最危险的失败形态 ——
     * 用户看到「第 1、3 行成功」会以为整批都存了，
     * 实际第 2 行被静默跳过，数据停在中间态且无人知晓。</p>
     */
    @SaCheckPermission("database:data:edit")
    @PostMapping("/table/{table}/batch-update")
    public R<Map<String, Object>> batchUpdate(@RequestParam Long connectionId,
                                              @PathVariable String table,
                                              @RequestBody RowUpdateDTO dto) {
        List<RowUpdateDTO> updates = dto.getUpdates();
        Map<String, Object> result = tableDataService.batchUpdate(
                connectionId, table, updates, currentUserId(), currentUser(), clientIp());
        return R.ok("批量更新成功", result);
    }

    // ==================== 预览（不执行）====================

    /**
     * 预览更新 SQL。
     *
     * <p>🔴 <b>契约（A8）</b>：本接口返回的 SQL 与真正执行时用的 SQL
     * 是<b>同一个构建方法</b>的产物（{@code RowSqlBuilder}），
     * 因此预览与执行必然一致。若将来有人给两边写了不同逻辑，
     * 这个功能就退化成「给用户看一个假的东西」，比不做更危险。</p>
     */
    @SaCheckPermission("database:data:query")
    @PostMapping("/table/{table}/preview")
    public R<SqlPreviewDTO> previewUpdate(@RequestParam Long connectionId,
                                          @PathVariable String table,
                                          @RequestBody RowUpdateDTO dto) {
        return R.ok("预览成功", tableDataService.previewUpdate(connectionId, table, dto));
    }

    /**
     * 预览删除 SQL。
     */
    @SaCheckPermission("database:data:query")
    @PostMapping("/table/{table}/preview-delete")
    public R<SqlPreviewDTO> previewDelete(@RequestParam Long connectionId,
                                          @PathVariable String table,
                                          @RequestBody RowUpdateDTO dto) {
        return R.ok("预览成功", tableDataService.previewDelete(connectionId, table, dto));
    }

    /**
     * 预览插入 SQL。
     */
    @SaCheckPermission("database:data:query")
    @PostMapping("/table/{table}/preview-insert")
    public R<SqlPreviewDTO> previewInsert(@RequestParam Long connectionId,
                                          @PathVariable String table,
                                          @RequestBody RowUpdateDTO dto) {
        return R.ok("预览成功", tableDataService.previewInsert(connectionId, table, dto));
    }

    // ==================== 辅助 ====================

    private Long currentUserId() {
        try {
            Object loginId = cn.dev33.satoken.stp.StpUtil.getLoginId();
            if (loginId instanceof Number n) {
                return n.longValue();
            }
            return Long.parseLong(String.valueOf(loginId));
        } catch (Exception e) {
            return 0L;
        }
    }

    private String currentUser() {
        try {
            return cn.dev33.satoken.stp.StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "system";
        }
    }

    /**
     * 20261013-chenweihua: 取真实来源 IP。
     *
     * <p>⚠️ 不复用 {@code SqlEditorController.getClientIp()} ——
     * 那个方法名不副实，实际返回的是 {@code StpUtil.getTokenValue()}，
     * 也就是把<b>登录令牌</b>写进了审计表的 ip_address 字段。
     * 令牌属于凭据，落库即扩大泄露面；这里必须取真正的客户端 IP。</p>
     */
    private String clientIp() {
        try {
            var request = org.springframework.web.context.request.RequestContextHolder
                    .getRequestAttributes();
            if (request instanceof org.springframework.web.context.request.ServletRequestAttributes attrs) {
                var http = attrs.getRequest();
                String forwarded = http.getHeader("X-Forwarded-For");
                if (forwarded != null && !forwarded.isBlank()) {
                    // X-Forwarded-For 可能是「客户端, 代理1, 代理2」，第一段才是客户端
                    return forwarded.split(",")[0].trim();
                }
                String realIp = http.getHeader("X-Real-IP");
                if (realIp != null && !realIp.isBlank()) {
                    return realIp.trim();
                }
                return http.getRemoteAddr();
            }
        } catch (Exception e) {
            log.debug("获取客户端 IP 失败: {}", e.getMessage());
        }
        return "unknown";
    }
}