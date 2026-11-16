package org.flowengine.admin.infrastructure.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 菜单访问弹框次数 Mapper
 *
 * <p>依赖：sys_menu_popup_stat（迁移 V20261116_36）。</p>
 * <p>被依赖：SysMenuPopupService。</p>
 * <p>约束：判断与自增必须在同一条 SQL 内完成，否则并发访问时「仅首次弹」会弹两次。</p>
 */
@Mapper
public interface SysMenuPopupStatMapper {

    /**
     * 原子自增并返回本次自增后的次数。
     *
     * <p>20261116-chenweihua：用 CTE 包 INSERT ... ON CONFLICT ... RETURNING，
     * 一次往返同时完成「插入/累加」与「读回次数」。拆成先查再改会引入并发窗口：
     * 同一用户连点两次时两个请求都读到 0，周/月的「当天首次」就会弹两次。</p>
     */
    @Select("""
        WITH upsert AS (
            INSERT INTO sys_menu_popup_stat (menu_id, user_id, period_key, pop_count, update_time)
            VALUES (#{menuId}, #{userId}, #{periodKey}, 1, CURRENT_TIMESTAMP)
            ON CONFLICT (menu_id, user_id, period_key)
            DO UPDATE SET pop_count = sys_menu_popup_stat.pop_count + 1, update_time = CURRENT_TIMESTAMP
            RETURNING pop_count
        )
        SELECT pop_count FROM upsert
        """)
    Integer upsertAndCount(@Param("menuId") Long menuId,
                           @Param("userId") Long userId,
                           @Param("periodKey") String periodKey);

    /**
     * 清理当前用户在该菜单下过期的按天键，避免统计表随日期无限增长。
     * total 键是累计值，不参与清理。
     */
    @Delete("""
        DELETE FROM sys_menu_popup_stat
        WHERE menu_id = #{menuId}
          AND user_id = #{userId}
          AND period_key <> 'total'
          AND period_key < #{beforeDate}
        """)
    int deleteExpiredDateKeys(@Param("menuId") Long menuId,
                              @Param("userId") Long userId,
                              @Param("beforeDate") String beforeDate);
}
