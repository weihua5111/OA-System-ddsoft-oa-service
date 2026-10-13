package org.flowengine.database.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
import org.flowengine.database.domain.dto.ColumnDefineDTO;
import org.flowengine.database.domain.dto.ForeignKeyDTO;
import org.flowengine.database.domain.dto.IndexDefineDTO;
import org.flowengine.database.domain.dto.TableDefineDTO;
import org.flowengine.database.service.ITableObjectService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 20261013-chenweihua: 表对象（表结构）管理控制器。
 *
 * <p><b>存在的理由</b>：前端 {@code TableDesigner.vue} 保存时调的是
 * {@code /database/object/table/create}，此前<b>后端完全没有这个端点</b> ——
 * 也就是说「改表能力」在改造前是零。</p>
 *
 * <h2>🔴 权限注解必须内联字面量（《规范》§5.8）</h2>
 * <pre>
 * ✅ 正确：@SaCheckPermission("database:object:add")
 * ❌ 错误：@SaCheckPermission(value = OBJECT_PERMS, mode = SaMode.OR)
 * </pre>
 * <p>数组初始化<b>不是</b>编译期常量表达式（只有基本类型与 String 是），
 * 抽成 {@code String[]} 常量会编译失败。</p>
 *
 * <h2>🔴 危险操作的 confirm 参数是<b>服务端强制</b>的（F6.5）</h2>
 * <p>删表 / 删列 / truncate 三类不可逆操作必须显式传 {@code confirm=true}。
 * 前端弹窗可以被绕过（改代码、换客户端、发 curl），所以不能只靠前端。</p>
 *
 * @author chenweihua
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/database/object")
@RequiredArgsConstructor
public class TableObjectController {

    private final ITableObjectService tableObjectService;

    // ==================== 表级操作 ====================

    /**
     * 建表。
     */
    @SaCheckPermission("database:object:add")
    @PostMapping("/table/create")
    public R<Void> createTable(@RequestParam Long connectionId,
                               @RequestBody TableDefineDTO dto) {
        tableObjectService.createTable(connectionId, dto, currentUser());
        return R.ok("建表成功", null);
    }

    /**
     * 改表结构（新增/修改列、重命名表注释、增删索引与外键）。
     *
     * <p>⚠️ 语义：只处理「新增或修改」列，<b>不删除</b>未列出的列 ——
     * 删列不可逆，必须走独立的 {@code /column/{table}/{column}} 接口。</p>
     */
    @SaCheckPermission("database:object:edit")
    @PutMapping("/table/{name}")
    public R<Void> alterTable(@RequestParam Long connectionId,
                              @PathVariable String name,
                              @RequestBody TableDefineDTO dto) {
        tableObjectService.alterTable(connectionId, name, dto, currentUser());
        return R.ok("改表成功", null);
    }

    /**
     * 删表（需 confirm=true）。
     *
     * <p>🔴 表内有数据时会被拒绝，避免「以为只是清理结构」却丢了全部数据。</p>
     */
    @SaCheckPermission("database:object:remove")
    @DeleteMapping("/table/{name}")
    public R<Void> dropTable(@RequestParam Long connectionId,
                             @PathVariable String name,
                             @RequestParam(required = false, defaultValue = "false") boolean confirm) {
        tableObjectService.dropTable(connectionId, name, confirm, currentUser());
        return R.ok("删表成功", null);
    }

    /**
     * 清空数据（需 confirm=true）。
     */
    @SaCheckPermission("database:object:truncate")
    @PostMapping("/table/{name}/truncate")
    public R<Void> truncateTable(@RequestParam Long connectionId,
                                 @PathVariable String name,
                                 @RequestParam(required = false, defaultValue = "false") boolean confirm) {
        tableObjectService.truncateTable(connectionId, name, confirm, currentUser());
        return R.ok("清空成功", null);
    }

    /**
     * 重命名表。
     */
    @SaCheckPermission("database:object:edit")
    @PutMapping("/table/{name}/rename")
    public R<Void> renameTable(@RequestParam Long connectionId,
                               @PathVariable String name,
                               @RequestParam String newName) {
        tableObjectService.renameTable(connectionId, name, newName, currentUser());
        return R.ok("重命名成功", null);
    }

    // ==================== 列级操作 ====================

    /**
     * 加列。
     */
    @SaCheckPermission("database:object:edit")
    @PostMapping("/table/{table}/columns")
    public R<Void> addColumn(@RequestParam Long connectionId,
                             @PathVariable String table,
                             @RequestBody ColumnDefineDTO dto) {
        tableObjectService.addColumn(connectionId, table, dto, currentUser());
        return R.ok("加列成功", null);
    }

    /**
     * 改列（含改类型，会先跑存量兼容性检查）。
     */
    @SaCheckPermission("database:object:edit")
    @PutMapping("/column/{table}/{column}")
    public R<Void> modifyColumn(@RequestParam Long connectionId,
                                @PathVariable String table,
                                @PathVariable String column,
                                @RequestBody ColumnDefineDTO dto) {
        tableObjectService.modifyColumn(connectionId, table, column, dto, currentUser());
        return R.ok("改列成功", null);
    }

    /**
     * 删列（需 confirm=true）。
     */
    @SaCheckPermission("database:object:remove")
    @DeleteMapping("/column/{table}/{column}")
    public R<Void> dropColumn(@RequestParam Long connectionId,
                              @PathVariable String table,
                              @PathVariable String column,
                              @RequestParam(required = false, defaultValue = "false") boolean confirm) {
        tableObjectService.dropColumn(connectionId, table, column, confirm, currentUser());
        return R.ok("删列成功", null);
    }

    // ==================== 索引 ====================

    /**
     * 建索引。
     */
    @SaCheckPermission("database:object:edit")
    @PostMapping("/index")
    public R<Void> createIndex(@RequestParam Long connectionId,
                               @RequestBody IndexDefineDTO dto) {
        tableObjectService.createIndex(connectionId, dto, currentUser());
        return R.ok("建索引成功", null);
    }

    /**
     * 删索引。
     */
    @SaCheckPermission("database:object:edit")
    @DeleteMapping("/index/{table}/{index}")
    public R<Void> dropIndex(@RequestParam Long connectionId,
                             @PathVariable String table,
                             @PathVariable String index) {
        tableObjectService.dropIndex(connectionId, table, index, currentUser());
        return R.ok("删索引成功", null);
    }

    // ==================== 外键 ====================

    /**
     * 建外键。
     */
    @SaCheckPermission("database:object:edit")
    @PostMapping("/foreignkey")
    public R<Void> createForeignKey(@RequestParam Long connectionId,
                                    @RequestBody ForeignKeyDTO dto) {
        tableObjectService.createForeignKey(connectionId, dto, currentUser());
        return R.ok("建外键成功", null);
    }

    /**
     * 删外键。
     */
    @SaCheckPermission("database:object:edit")
    @DeleteMapping("/foreignkey/{table}/{name}")
    public R<Void> dropForeignKey(@RequestParam Long connectionId,
                                  @PathVariable String table,
                                  @PathVariable String name) {
        tableObjectService.dropForeignKey(connectionId, table, name, currentUser());
        return R.ok("删外键成功", null);
    }

    // ==================== 辅助 ====================

    /**
     * 建表语句预览（不执行），供前端「查看 SQL」使用。
     */
    @SaCheckPermission("database:sql:query")
    @GetMapping("/table/preview")
    public R<List<String>> previewCreateTable(@RequestParam Long connectionId,
                                              @RequestParam String tableName,
                                              @RequestParam(required = false) String schema) {
        return R.ok("预览成功", tableObjectService.previewCreateTableSql(connectionId, tableName, schema));
    }

    /**
     * 保护规则自查接口（供前端禁用按钮 + 联调验证）。
     *
     * <p>⚠️ 这只是给前端的<b>提示</b>，真正的强制在服务端
     * （{@code TableObjectServiceImpl} 每个方法的第一行）。
     * 前端禁用的是体验，服务端拦的是安全，两者不能互相替代。</p>
     */
    @SaCheckPermission("database:sql:query")
    @GetMapping("/table/protection-check")
    public R<Map<String, Object>> checkProtection(@RequestParam String tableName) {
        try {
            tableObjectService.assertStructureChangeAllowed(tableName);
            return R.ok("允许修改结构", Map.of("tableName", tableName, "protected", false));
        } catch (Exception e) {
            return R.ok(Map.of("tableName", tableName, "protected", true, "reason", e.getMessage()));
        }
    }

    private String currentUser() {
        try {
            return cn.dev33.satoken.stp.StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "system";
        }
    }
}