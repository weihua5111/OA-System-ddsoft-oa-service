package org.flowengine.database.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.R;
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
 * @author 陈伟华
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
     */
    @SaCheckPermission("database:conn:list")
    @GetMapping("/enabled")
    public R<List<DatabaseConnection>> listEnabledConnections() {
        return R.ok(databaseConnService.listEnabledConnections());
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
        return result ? R.ok() : R.fail("更新失败");
    }

    /**
     * 删除连接
     */
    @SaCheckPermission("database:conn:remove")
    @DeleteMapping("/{id}")
    public R<Void> deleteConnection(@PathVariable Long id) {
        boolean result = databaseConnService.deleteConnection(id);
        return result ? R.ok() : R.fail("删除失败");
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
            return R.ok();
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
        return result ? R.ok() : R.fail("设置失败");
    }

    /**
     * 更新连接状态
     */
    @SaCheckPermission("database:conn:edit")
    @PutMapping("/{id}/status")
    public R<Void> updateStatus(@PathVariable Long id, @RequestParam Integer status) {
        boolean result = databaseConnService.updateStatus(id, status);
        return result ? R.ok() : R.fail("状态更新失败");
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
