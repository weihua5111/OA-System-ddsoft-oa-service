package org.flowengine.note.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.note.infrastructure.persistence.NoteTotalPO;

import java.util.List;

/**
 * NoteTotal mapper interface
 */
@Mapper
public interface NoteTotalMapper extends BaseMapper<NoteTotalPO> {

    @Select("SELECT id, user_id, note_content, note_directory, note_label, note_title, " +
            "note_label_type, note_parent_id, note_sort, note_share_user, create_by, create_time, " +
            "update_by, update_time, del_flag, is_top, is_star FROM fe_note_total WHERE del_flag = 0 ORDER BY create_time DESC")
    List<NoteTotalPO> selectAll();

    @Select("SELECT id, user_id, note_content, note_directory, note_label, note_title, " +
            "note_label_type, note_parent_id, note_sort, note_share_user, create_by, create_time, " +
            "update_by, update_time, del_flag, is_top, is_star FROM fe_note_total WHERE user_id = #{userId} AND del_flag = 0 ORDER BY create_time DESC")
    List<NoteTotalPO> selectByUserId(@Param("userId") Long userId);

    @Select("SELECT id, user_id, note_content, note_directory, note_label, note_title, " +
            "note_label_type, note_parent_id, note_sort, note_share_user, create_by, create_time, " +
            "update_by, update_time, del_flag, is_top, is_star FROM fe_note_total WHERE user_id = #{userId} AND del_flag = #{delFlag} ORDER BY create_time DESC")
    List<NoteTotalPO> selectByUserIdAndDelFlag(@Param("userId") Long userId, @Param("delFlag") Integer delFlag);

    @Select("SELECT COUNT(*) FROM fe_note_total WHERE user_id = #{userId} AND del_flag = 0")
    long countByUserId(@Param("userId") Long userId);

    @Update("UPDATE fe_note_total SET del_flag = 1 WHERE id = #{id}")
    void logicalDeleteById(@Param("id") Long id);

    @Select("SELECT id, user_id, note_content, note_directory, note_label, note_title, " +
            "note_label_type, note_parent_id, note_sort, note_share_user, create_by, create_time, " +
            "update_by, update_time, del_flag, is_top, is_star FROM fe_note_total " +
            "WHERE user_id = #{userId} AND del_flag = 0 AND " +
            "(note_title ILIKE '%' || #{keyword} || '%' OR note_content ILIKE '%' || #{keyword} || '%') " +
            "ORDER BY create_time DESC")
    List<NoteTotalPO> searchByKeyword(@Param("userId") Long userId, @Param("keyword") String keyword);

    @Update("UPDATE fe_note_total SET is_top = CASE WHEN is_top = 1 THEN 0 ELSE 1 END, update_time = CURRENT_TIMESTAMP WHERE id = #{id} AND user_id = #{userId}")
    void toggleTop(@Param("id") Long id, @Param("userId") Long userId);

    @Update("UPDATE fe_note_total SET is_star = CASE WHEN is_star = 1 THEN 0 ELSE 1 END, update_time = CURRENT_TIMESTAMP WHERE id = #{id} AND user_id = #{userId}")
    void toggleStar(@Param("id") Long id, @Param("userId") Long userId);

    @Update("UPDATE fe_note_total SET del_flag = 0, update_time = CURRENT_TIMESTAMP WHERE id = #{id} AND user_id = #{userId}")
    void restoreById(@Param("id") Long id, @Param("userId") Long userId);

    @Delete("DELETE FROM fe_note_total WHERE id = #{id} AND user_id = #{userId}")
    void permanentDeleteById(@Param("id") Long id, @Param("userId") Long userId);
}
