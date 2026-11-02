package org.flowengine.infrastructure.studio.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 预览数据指纹查询 Mapper（无实体，纯聚合查询）。
 * 20261028-chenweihua
 *
 * @author chenweihua
 */
@Mapper
public interface StudioPreviewFingerprintMapper {

    /**
     * 一次查询聚合页 / 画布 / 文件夹三表的指纹。
     * <p>
     * 每表把活跃行的「id:revision:update_time」按 id 排序串起来取 MD5，
     * 三段再拼成总 MD5。三个子查询的活跃过滤条件与 preview-bundle 取数
     * （selectListWithContentByProject / selectListByProject）逐条对齐：
     * <ul>
     *   <li>页 / 画布：del_flag='0' AND deleted_at IS NULL（回收站排除）；</li>
     *   <li>文件夹：del_flag='0'（无软删时间列）。</li>
     * </ul>
     * string_agg 对零行返回 NULL，各子查询单独 COALESCE 兜底，避免整体 NULL。
     */
    @Select("""
            SELECT md5(concat(
              COALESCE((SELECT string_agg(
                          id || ':' || COALESCE(revision, 0) || ':' || COALESCE(update_time::text, ''),
                          ',' ORDER BY id)
                        FROM studio_page
                        WHERE project_id = #{projectId} AND del_flag = '0' AND deleted_at IS NULL), 'e'),
              '|',
              COALESCE((SELECT string_agg(
                          id || ':' || COALESCE(revision, 0) || ':' || COALESCE(update_time::text, ''),
                          ',' ORDER BY id)
                        FROM studio_canvas
                        WHERE project_id = #{projectId} AND del_flag = '0' AND deleted_at IS NULL), 'e'),
              '|',
              COALESCE((SELECT string_agg(
                          id || ':' || COALESCE(update_time::text, ''),
                          ',' ORDER BY id)
                        FROM studio_folder
                        WHERE project_id = #{projectId} AND del_flag = '0'), 'e')
            ))
            """)
    String selectTableFingerprint(@Param("projectId") Long projectId);
}
