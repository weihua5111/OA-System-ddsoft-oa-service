package org.flowengine.domain.model.form.repository;

import java.util.List;
import java.util.Map;

/**
 * 表格设计使用权限仓储端口（form_table_design_user）。
 *
 * <p>2026-12-12 M3 存量债务解除：FormTablePermissionController 原先直接注入
 * infrastructure 的 FormTablePermissionMapper，数据访问经本端口收口到
 * infrastructure 适配器，应用层只经端口编排。
 *
 * <p>方法签名与返回口径刻意保持 Mapper 原样（含 existsTableUser 的 Integer 计数、
 * 写操作的 int 影响行数），上层判定（count != null && count > 0）与异常文案逐字不变。
 * 排序（user_name ASC）与冲突恢复（ON CONFLICT DO UPDATE SET del_flag = 0）
 * 等语义由 SQL 侧承担，见 FormTablePermissionMapper.xml。
 */
public interface FormTablePermissionRepository {

    /**
     * 根据表单ID查询有权限的用户列表（SQL 侧按 user_name 升序）
     */
    List<Map<String, Object>> getTableUserList(Integer formId);

    /**
     * 添加表格使用权限（已存在则恢复 del_flag = 0）
     */
    int saveTableUser(Integer formId, String userId);

    /**
     * 批量添加表格使用权限（单条 INSERT 多 VALUES，名单顺序原样下发）
     */
    int batchSaveTableUser(Integer formId, List<String> userIds);

    /**
     * 删除表格使用权限（软删 del_flag = 1）
     */
    int deleteTableUser(Integer formId, String userId);

    /**
     * 删除表格所有使用权限（软删 del_flag = 1）
     */
    int deleteAllTableUser(Integer formId);

    /**
     * 统计用户对该表格的有效权限记录数（COUNT(*)，del_flag = 0）
     */
    Integer existsTableUser(Integer formId, String userId);
}