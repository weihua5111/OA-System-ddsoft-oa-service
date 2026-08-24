package org.flowengine.note.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Delete;
import org.flowengine.note.infrastructure.persistence.NoteLabelPO;

import java.util.List;

/**
 * NoteLabel mapper interface
 */
@Mapper
public interface NoteLabelMapper extends BaseMapper<NoteLabelPO> {

    @Select("SELECT id, user_id, note_label, note_label_type, create_time FROM fe_note_label WHERE user_id = #{userId}")
    List<NoteLabelPO> selectByUserId(@Param("userId") Long userId);

    @Select("SELECT id, user_id, note_label, note_label_type, create_time FROM fe_note_label WHERE user_id = #{userId} AND note_label_type = #{labelType}")
    List<NoteLabelPO> selectByUserIdAndLabelType(@Param("userId") Long userId, @Param("labelType") String labelType);

    @Select("SELECT COUNT(*) FROM fe_note_label WHERE user_id = #{userId}")
    long countByUserId(@Param("userId") Long userId);

    @Delete("DELETE FROM fe_note_label WHERE id = #{id}")
    void deleteById(@Param("id") Long id);
}
