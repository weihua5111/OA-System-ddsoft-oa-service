package org.flowengine.database.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.database.domain.bo.ConnectionQueryBo;
import org.flowengine.database.domain.bo.TestConnectionBo;
import org.flowengine.database.domain.entity.DatabaseConnection;
import org.flowengine.database.domain.vo.DatabaseConnectionVo;
import org.flowengine.database.domain.vo.DatabaseInfoVo;
import org.flowengine.database.domain.vo.TestConnectionResultVo;
import org.flowengine.database.service.IDatabaseConnService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 数据库连接管理控制器
 *
 * <p>提供数据库连接的配置管理功能。
 *
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/database/conn")
@RequiredArgsConstructor
public class DatabaseConnController {

    private final IDatabaseConnService databaseConnService;

    // ==================== 连接列表查询 ====================

    /**
     * 获取连接分页列表
     */
    @SaCheckPermission("database:conn:list")
    @GetMapping("/list")
    public R<Map<String, Object>> listConnections(ConnectionQueryBo query) {
        Map<String, Object> result = databaseConnService.pageConnections(query);
        return R.ok(result);
    }

    /**
     * 获取启用的连接列表
     *
     * <p>：本接口直接返回实体，而 {@code selectEnabledList} 走的是
     * {@code BaseResultMap}（含 password），此前没有像 {@link #getConnection} 那样置空，
     * 于是 GET /database/conn/enabled 会把所有启用连接的密码密文整批下发。
     * 调用方只有 SQL 执行页的连接下拉框，只需要 id/名称/类型，不需要密码。</p>
     *
     * <p>置空是否安全：{@code updateConnection} 走 MyBatis-Plus {@code updateById}，
     * 而 {@code GlobalConfig$DbConfig} 的默认 {@code updateStrategy = NOT_NULL}
     * （mybatis-plus-core 3.5.17 字节码实测，全仓无覆盖配置），
     * 因此后续编辑回传空密码时该列会被跳过、库中密文保留，不会被抹成空。</p>
     */
    @SaCheckPermission("database:conn:list")
    @GetMapping("/enabled")
    public R<List<DatabaseConnection>> listEnabledConnections() {
        List<DatabaseConnection> connections = databaseConnService.listEnabledConnections();
        // 隐藏密码（与 getConnection 保持同一口径）
        if (connections != null) {
            connections.forEach(connection -> connection.setPassword(null));
        }
        return R.ok(connections);
    }

    /**
     * 获取连接详情
     */
    @SaCheckPermission("database:conn:query")
    @GetMapping("/{id}")
    public R<DatabaseConnection> getConnection(@PathVariable Long id) {
        DatabaseConnection connection = databaseConnService.getConnectionById(id);
        if (connection == null) {
            return R.fail("连接不存在");
        }
        // 隐藏密码
        connection.setPassword(null);
        return R.ok(connection);
    }

    /**
     * 获取数据库信息
     */
    @SaCheckPermission("database:conn:query")
    @GetMapping("/{id}/info")
    public R<DatabaseInfoVo> getDatabaseInfo(@PathVariable Long id) {
        return R.ok(databaseConnService.getDatabaseInfo(id));
    }

    // ==================== 连接CRUD ====================

    /**
     * 新增连接
     */
    @SaCheckPermission("database:conn:add")
    @PostMapping
    public R<Long> saveConnection(@RequestBody DatabaseConnection connection) {
        String operator = getCurrentUsername();
        boolean result = databaseConnService.saveConnection(connection, operator);
        if (result) {
            return R.ok("保存成功", connection.getId());
        } else {
            return R.fail("保存失败");
        }
    }

    /**
     * 更新连接
     */
    @SaCheckPermission("database:conn:edit")
    @PutMapping("/{id}")
    public R<Void> updateConnection(@PathVariable Long id, @RequestBody DatabaseConnection connection) {
        connection.setId(id);
        String operator = getCurrentUsername();
        boolean result = databaseConnService.updateConnection(connection, operator);
        return result ? R.ok("success") : R.fail("更新失败");
    }

    /**
     * 删除连接
     */
    @SaCheckPermission("database:conn:remove")
    @DeleteMapping("/{id}")
    public R<Void> deleteConnection(@PathVariable Long id) {
        boolean result = databaseConnService.deleteConnection(id);
        return result ? R.ok("success") : R.fail("删除失败");
    }

    /**
     * 批量删除连接
     */
    @SaCheckPermission("database:conn:remove")
    @DeleteMapping("/batch")
    public R<Void> batchDeleteConnections(@RequestBody List<Long> ids) {
        int count = databaseConnService.batchDeleteConnections(ids);
        return R.ok("成功删除 " + count + " 条记录", null);
    }

    // ==================== 连接测试 ====================

    /**
     * 测试连接（通过ID）
     */
    @SaCheckPermission("database:conn:edit")
    @PutMapping("/{id}/test")
    public R<Void> testConnection(@PathVariable Long id) {
        boolean result = databaseConnService.testConnection(id);
        if (result) {
            return R.ok("success");
        } else {
            return R.fail("连接失败");
        }
    }

    /**
     * 测试新建连接（不保存）
     */
    @SaCheckPermission("database:conn:add")
    @PostMapping("/test")
    public R<TestConnectionResultVo> testNewConnection(@RequestBody TestConnectionBo testBo) {
        TestConnectionResultVo result = databaseConnService.testNewConnection(testBo);
        if (result.getSuccess()) {
            return R.ok(result);
        } else {
            return R.fail(result.getMessage());
        }
    }

    // ==================== 状态管理 ====================

    /**
     * 设为默认连接
     */
    @SaCheckPermission("database:conn:edit")
    @PutMapping("/{id}/default")
    public R<Void> setDefaultConnection(@PathVariable Long id) {
        boolean result = databaseConnService.setDefaultConnection(id);
        return result ? R.ok("success") : R.fail("设置失败");
    }

    /**
     * 更新连接状态
     */
    @SaCheckPermission("database:conn:edit")
    @PutMapping("/{id}/status")
    public R<Void> updateStatus(@PathVariable Long id, @RequestParam Integer status) {
        boolean result = databaseConnService.updateStatus(id, status);
        return result ? R.ok("success") : R.fail("状态更新失败");
    }

    // ==================== 辅助方法 ====================

    /**
     * 获取当前用户名
     */
    private String getCurrentUsername() {
        try {
            return cn.dev33.satoken.stp.StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "system";
        }
    }
}
