package org.flowengine.workflow.infrastructure.portal.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Update;
import org.apache.ibatis.annotations.Insert;
import org.flowengine.workflow.infrastructure.portal.persistence.NotePO;

import java.util.List;

/**
 * 笔记Mapper接口
 */
@Mapper
public interface NoteMapper extends BaseMapper<NotePO> {

    /**
     * 查询用户所有未删除笔记（按更新时间倒序）
     */
    @Select("SELECT id, title, content, summary, note_type, category, project_id, label_ids, color_tag, is_top, is_star, password, visibility, like_count, comment_count, view_count, del_flag, status, user_id, create_by, create_time, update_by, update_time FROM fe_note WHERE user_id = #{userId} AND del_flag = 0 ORDER BY update_time DESC")
    List<NotePO> selectByUserId(@Param("userId") String userId);

    /**
     * 查询用户未删除笔记（分页）
     */
    @Select("SELECT id, title, content, summary, note_type, category, project_id, label_ids, color_tag, is_top, is_star, password, visibility, like_count, comment_count, view_count, del_flag, status, user_id, create_by, create_time, update_by, update_time FROM fe_note WHERE user_id = #{userId} AND del_flag = 0 ORDER BY is_top DESC, update_time DESC LIMIT #{limit} OFFSET #{offset}")
    List<NotePO> selectByUserIdPaginated(@Param("userId") String userId, @Param("limit") int limit, @Param("offset") int offset);

    /**
     * 根据ID和用户ID查询笔记
     */
    @Select("SELECT id, title, content, summary, note_type, category, project_id, label_ids, color_tag, is_top, is_star, password, visibility, like_count, comment_count, view_count, del_flag, status, user_id, create_by, create_time, update_by, update_time FROM fe_note WHERE id = #{id} AND user_id = #{userId} AND del_flag = 0")
    NotePO selectByIdAndUserId(@Param("id") Long id, @Param("userId") String userId);

    /**
     * 查询用户置顶笔记
     */
    @Select("SELECT id, title, content, summary, note_type, category, project_id, label_ids, color_tag, is_top, is_star, password, visibility, like_count, comment_count, view_count, del_flag, status, user_id, create_by, create_time, update_by, update_time FROM fe_note WHERE user_id = #{userId} AND del_flag = 0 AND is_top = 1 ORDER BY update_time DESC")
    List<NotePO> selectTopNotesByUserId(@Param("userId") String userId);

    /**
     * 查询用户星标笔记
     */
    @Select("SELECT id, title, content, summary, note_type, category, project_id, label_ids, color_tag, is_top, is_star, password, visibility, like_count, comment_count, view_count, del_flag, status, user_id, create_by, create_time, update_by, update_time FROM fe_note WHERE user_id = #{userId} AND del_flag = 0 AND is_star = 1 ORDER BY update_time DESC")
    List<NotePO> selectStarNotesByUserId(@Param("userId") String userId);

    /**
     * 搜索用户笔记（按标题/内容模糊搜索）
     */
    @Select("""
        SELECT id, title, content, summary, note_type, category, project_id, label_ids, color_tag, is_top, is_star, password, visibility, like_count, comment_count, view_count, del_flag, status, user_id, create_by, create_time, update_by, update_time FROM fe_note
        WHERE user_id = #{userId} AND del_flag = 0
        AND (title ILIKE #{keyword} OR content ILIKE #{keyword})
        ORDER BY update_time DESC
        LIMIT #{limit}
        """)
    List<NotePO> searchByKeyword(@Param("userId") String userId, @Param("keyword") String keyword, @Param("limit") int limit);

    /**
     * 查询用户笔记数量
     */
    @Select("SELECT COUNT(*) FROM fe_note WHERE user_id = #{userId} AND del_flag = 0")
    int countByUserId(@Param("userId") String userId);

    /**
     * 逻辑删除笔记
     */
    @Update("UPDATE fe_note SET del_flag = 1, update_by = #{operator}, update_time = CURRENT_TIMESTAMP WHERE id = #{id} AND user_id = #{userId}")
    int softDelete(@Param("id") Long id, @Param("userId") String userId, @Param("operator") String operator);

    /**
     * 恢复已删除笔记
     */
    @Update("UPDATE fe_note SET del_flag = 0, update_by = #{operator}, update_time = CURRENT_TIMESTAMP WHERE id = #{id} AND user_id = #{userId}")
    int restore(@Param("id") Long id, @Param("userId") String userId, @Param("operator") String operator);

    /**
     * 永久删除笔记
     */
    @Delete("DELETE FROM fe_note WHERE id = #{id} AND user_id = #{userId}")
    int permanentDelete(@Param("id") Long id, @Param("userId") String userId);

    /**
     * 增量阅读数
     */
    @Update("UPDATE fe_note SET view_count = view_count + 1 WHERE id = #{id}")
    int incrementViewCount(@Param("id") Long id);

    /**
     * 增量点赞数
     */
    @Update("UPDATE fe_note SET like_count = like_count + 1 WHERE id = #{id}")
    int incrementLikeCount(@Param("id") Long id);

    /**
     * 增量评论数
     */
    @Update("UPDATE fe_note SET comment_count = comment_count + 1 WHERE id = #{id}")
    int incrementCommentCount(@Param("id") Long id);
}
