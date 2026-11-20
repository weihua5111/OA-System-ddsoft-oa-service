package org.flowengine.oaproject.task.domain.ct.repository;

import java.util.List;

/**
 * 20261116-chenweihua：数据范围契约（ct 重构 T0-05）
 *
 * <p>由应用层从宿主 sys_role.data_scope 解析后传入，仓储据此强制过滤：
 * all=true 不加限制；否则 负责人=我 OR 创建人=我 OR 成员表 EXISTS OR 部门 IN 范围。
 * 成员匹配走 ct_member 半连接（可索引），根治旧 CSV LIKE 全表扫描。
 */
public record DataScope(boolean all, Long userId, List<Long> deptIds) {

    public static DataScope unrestricted() {
        return new DataScope(true, null, List.of());
    }

    public static DataScope self(Long userId) {
        return new DataScope(false, userId, List.of());
    }
}