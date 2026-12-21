package org.flowengine.infrastructure.asset.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.infrastructure.asset.persistence.AssetDashboardPO;

import java.util.List;

/**
 * 工作台指标聚合 Mapper（@Select 注解零 XML）。
 *
 * <p><b>SQL 形态</b>：单表、无表别名、无 CTE，避免租户插件改写失配；
 * 条件聚合一律用 CASE WHEN 而非 FILTER 子句（jsqlparser 对 FILTER 支持不稳）。
 * 注解 SQL 禁裸 {@code <}，比较一律写成 {@code >} 方向。</p>
 *
 * <p><b>状态字面量对应常量</b>（SQL 不能引用 Java 常量，故写字面量并在此说明）：
 * 终态 = 需求规格书 02 册 §2.4.1 的 SCRAPPED / DISPOSED / LOST；
 * 闲置 = UseStatus.IDLE；长期闲置阈值 90 天 = AssetDashboardPolicy.LONG_IDLE_DAYS；
 * 盘点任务 DOING / PENDING = fe_asset_inventory_task.status 注释口径。</p>
 */
@Mapper
public interface AssetDashboardMapper {

    @Select("""
            SELECT
              COUNT(1) AS asset_total,
              COALESCE(SUM(CASE WHEN is_fixed_asset = '1' THEN 1 ELSE 0 END), 0) AS fixed_cnt,
              COALESCE(SUM(CASE WHEN status IN ('SCRAPPED', 'DISPOSED', 'LOST') THEN 1 ELSE 0 END), 0) AS final_cnt,
              COALESCE(SUM(CASE WHEN status NOT IN ('SCRAPPED', 'DISPOSED', 'LOST') THEN 1 ELSE 0 END), 0) AS active_cnt,
              COALESCE(SUM(CASE WHEN use_status = 'IDLE'
                                 AND status NOT IN ('SCRAPPED', 'DISPOSED', 'LOST') THEN 1 ELSE 0 END), 0) AS idle_cnt,
              COALESCE(SUM(CASE WHEN use_status = 'IDLE' AND idle_days > 90
                                 AND status NOT IN ('SCRAPPED', 'DISPOSED', 'LOST') THEN 1 ELSE 0 END), 0)
                AS long_idle_cnt,
              COALESCE(SUM(CASE WHEN is_fixed_asset = '1' THEN original_value ELSE 0 END), 0) AS original_value,
              COALESCE(SUM(CASE WHEN is_fixed_asset = '1' THEN net_value ELSE 0 END), 0) AS net_value,
              COALESCE(SUM(CASE WHEN is_fixed_asset = '1' THEN accumulated_depreciation ELSE 0 END), 0)
                AS accumulated_depreciation,
              COALESCE(SUM(CASE WHEN status NOT IN ('SCRAPPED', 'DISPOSED', 'LOST')
                                THEN original_value ELSE 0 END), 0) AS active_original_value,
              COALESCE(SUM(CASE WHEN use_status = 'IDLE'
                                AND status NOT IN ('SCRAPPED', 'DISPOSED', 'LOST')
                                THEN original_value ELSE 0 END), 0) AS idle_original_value
            FROM fe_asset_info
            WHERE tenant_id = #{tenantId} AND del_flag = '0'
            """)
    AssetDashboardPO.Kpi kpi(@Param("tenantId") String tenantId);

    @Select("""
            SELECT status, COUNT(1) AS cnt
            FROM fe_asset_info
            WHERE tenant_id = #{tenantId} AND del_flag = '0'
            GROUP BY status
            """)
    List<AssetDashboardPO.StatusCount> statusCounts(@Param("tenantId") String tenantId);

    @Select("""
            SELECT category_id, COUNT(1) AS asset_count, COALESCE(SUM(original_value), 0) AS original_value
            FROM fe_asset_info
            WHERE tenant_id = #{tenantId} AND del_flag = '0'
            GROUP BY category_id
            ORDER BY original_value DESC
            LIMIT #{limit}
            """)
    List<AssetDashboardPO.CategoryValue> categoryValues(@Param("tenantId") String tenantId, @Param("limit") int limit);

    @Select("""
            SELECT period, COALESCE(SUM(period_amount), 0) AS amount
            FROM fe_asset_depreciation
            WHERE tenant_id = #{tenantId} AND del_flag = '0'
            GROUP BY period
            ORDER BY period DESC
            LIMIT #{limit}
            """)
    List<AssetDashboardPO.PeriodAmount> depreciationByPeriod(@Param("tenantId") String tenantId,
                                                            @Param("limit") int limit);

    @Select("""
            SELECT
              COALESCE(SUM(CASE WHEN status = 'DOING' THEN 1 ELSE 0 END), 0) AS doing_tasks,
              COALESCE(SUM(CASE WHEN status = 'PENDING' THEN 1 ELSE 0 END), 0) AS pending_tasks,
              COALESCE(SUM(diff_count), 0) AS diff_total
            FROM fe_asset_inventory_task
            WHERE tenant_id = #{tenantId} AND del_flag = '0'
            """)
    AssetDashboardPO.InventoryBrief inventoryBrief(@Param("tenantId") String tenantId);
}
