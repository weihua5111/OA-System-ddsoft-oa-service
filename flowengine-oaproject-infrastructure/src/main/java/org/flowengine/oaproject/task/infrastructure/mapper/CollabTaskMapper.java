package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskPO;

import java.util.List;

/**
 * 协同任务 Mapper（MyBatis-Plus BaseMapper，基础CRUD自动具有）
 *
 * <p>回收站方法（B-P1-03）须绕过 {@code @TableLogic} 逻辑过滤：
 * 普通查询自动追加 del_flag=0，若要读回已软删数据需用原生 SQL 显式 del_flag=1。
 * 全部使用 #{} 占位符，防 SQL 注入，兼容 PostgreSQL。
 *
 */
@Mapper
public interface CollabTaskMapper extends BaseMapper<CollabTaskPO> {

    /**
     * 分页查询回收站（已软删任务，按删除时间倒序）。
     * 关键词匹配标题或任务ID；deptId 传空则不过滤部门。
     */
    @Select("""
            <script>
            SELECT t.* FROM collab_task t
            WHERE t.del_flag = 1
            <if test="keyword != null and keyword != ''">
                AND (t.title LIKE CONCAT('%', #{keyword}, '%') OR CAST(t.id AS VARCHAR) = #{keyword})
            </if>
            <if test="deptId != null">
                AND t.dept_id = #{deptId}
            </if>
            ORDER BY t.delete_time DESC
            LIMIT #{size} OFFSET #{offset}
            </script>
            """)
    List<CollabTaskPO> selectRecyclePage(@Param("keyword") String keyword,
                                         @Param("deptId") Long deptId,
                                         @Param("offset") int offset,
                                         @Param("size") int size);

    /**
     * 统计回收站数量（与 {@link #selectRecyclePage} 条件一致）。
     */
    @Select("""
            <script>
            SELECT COUNT(*) FROM collab_task t
            WHERE t.del_flag = 1
            <if test="keyword != null and keyword != ''">
                AND (t.title LIKE CONCAT('%', #{keyword}, '%') OR CAST(t.id AS VARCHAR) = #{keyword})
            </if>
            <if test="deptId != null">
                AND t.dept_id = #{deptId}
            </if>
            </script>
            """)
    long countRecycle(@Param("keyword") String keyword, @Param("deptId") Long deptId);

    /**
     * 从回收站恢复任务（将 del_flag 置 0，并连带恢复其直接软删子任务）。
     */
    @Update("""
            <script>
            UPDATE collab_task SET
                del_flag = 0, delete_by = NULL, delete_time = NULL, update_time = CURRENT_TIMESTAMP
            WHERE id = #{id} AND del_flag = 1
            </script>
            """)
    int restoreById(@Param("id") Long id);

    /**
     * 递归收集某任务的全部后代 ID（不含自身，含已软删行——
     * 子树结构以 parent_id 为准，与 del_flag 无关）。原只查一层的做法在 5 层嵌套下
     * 会留下孤儿孙任务，统一改走递归 CTE。
     *
     * <p>租户隔离：递归 CTE 的 {@code subtree s} 只产出 id 列，MyBatis-Plus 租户行拦截器若自动改写
     * 会给它追加 {@code s.tenant_id = ?}，PostgreSQL 直接报 column s.tenant_id does not exist。
     * 故本方法（及下方同形态递归 CTE）用 {@code @InterceptorIgnore(tenantLine = "true")} 跳过自动改写，
     * 并在两段递归与最终语句里显式绑定 {@code tenant_id = #{tenantId}}，租户隔离由 SQL 自己保证。
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("""
            WITH RECURSIVE subtree AS (
                SELECT id FROM collab_task WHERE parent_id = #{id} AND tenant_id = #{tenantId}
                UNION ALL
                SELECT t.id FROM collab_task t JOIN subtree s ON t.parent_id = s.id AND t.tenant_id = #{tenantId}
            )
            SELECT id FROM subtree
            """)
    List<Long> selectSubtreeIds(@Param("id") Long id, @Param("tenantId") String tenantId);

    /**
     * 级联软删整棵子树（不含根，根由调用方单独软删），补删除人/删除时间。
     * 租户条件显式绑定（见 {@link #selectSubtreeIds} 注释）。
     */
    @InterceptorIgnore(tenantLine = "true")
    @Update("""
            WITH RECURSIVE subtree AS (
                SELECT id FROM collab_task WHERE parent_id = #{id} AND tenant_id = #{tenantId}
                UNION ALL
                SELECT t.id FROM collab_task t JOIN subtree s ON t.parent_id = s.id AND t.tenant_id = #{tenantId}
            )
            UPDATE collab_task SET del_flag = 1, delete_by = #{userId}, delete_time = CURRENT_TIMESTAMP
            WHERE id IN (SELECT id FROM subtree) AND del_flag = 0 AND tenant_id = #{tenantId}
            """)
    int softDeleteSubtree(@Param("id") Long id, @Param("userId") Long userId, @Param("tenantId") String tenantId);

    /**
     * 从回收站整棵恢复子树（父任务恢复时连带，del_flag=1 的后代全部置 0）。
     * 租户条件显式绑定（见 {@link #selectSubtreeIds} 注释）。
     */
    @InterceptorIgnore(tenantLine = "true")
    @Update("""
            WITH RECURSIVE subtree AS (
                SELECT id FROM collab_task WHERE parent_id = #{id} AND tenant_id = #{tenantId}
                UNION ALL
                SELECT t.id FROM collab_task t JOIN subtree s ON t.parent_id = s.id AND t.tenant_id = #{tenantId}
            )
            UPDATE collab_task SET
                del_flag = 0, delete_by = NULL, delete_time = NULL, update_time = CURRENT_TIMESTAMP
            WHERE id IN (SELECT id FROM subtree) AND del_flag = 1 AND tenant_id = #{tenantId}
            """)
    int restoreSubtree(@Param("id") Long id, @Param("tenantId") String tenantId);

    /**
     * 彻底删除回收站中的任务（仅删除已软删行，避免误删有效数据）。
     */
    @Delete("""
            <script>
            DELETE FROM collab_task WHERE id = #{id} AND del_flag = 1
            </script>
            """)
    int deleteForeverById(@Param("id") Long id);

    /**
     * 彻底删除整棵软删子树（父任务彻底删除时连带清理）。
     * 租户条件显式绑定（见 {@link #selectSubtreeIds} 注释）。
     */
    @InterceptorIgnore(tenantLine = "true")
    @Delete("""
            WITH RECURSIVE subtree AS (
                SELECT id FROM collab_task WHERE parent_id = #{id} AND tenant_id = #{tenantId}
                UNION ALL
                SELECT t.id FROM collab_task t JOIN subtree s ON t.parent_id = s.id AND t.tenant_id = #{tenantId}
            )
            DELETE FROM collab_task WHERE id IN (SELECT id FROM subtree) AND del_flag = 1 AND tenant_id = #{tenantId}
            """)
    int deleteForeverSubtree(@Param("id") Long id, @Param("tenantId") String tenantId);
}