package org.flowengine.note.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Delete;
import org.flowengine.note.infrastructure.persistence.NoteAuthPO;

import java.util.List;

/**
 * NoteAuth mapper interface
 */
@Mapper
public interface NoteAuthMapper extends BaseMapper<NoteAuthPO> {

    @Select("SELECT id, note_id, acc_user_id, acc_type, auth_user_id, auth_type, create_time " +
            "FROM fe_note_auth WHERE note_id = #{noteId}")
    List<NoteAuthPO> selectByNoteId(@Param("noteId") Long noteId);

    @Select("SELECT id, note_id, acc_user_id, acc_type, auth_user_id, auth_type, create_time " +
            "FROM fe_note_auth WHERE acc_user_id = #{accUserId}")
    List<NoteAuthPO> selectByAccUserId(@Param("accUserId") Long accUserId);

    @Select("SELECT id, note_id, acc_user_id, acc_type, auth_user_id, auth_type, create_time " +
            "FROM fe_note_auth WHERE note_id = #{noteId} AND acc_user_id = #{accUserId}")
    List<NoteAuthPO> selectByNoteIdAndAccUserId(@Param("noteId") Long noteId, @Param("accUserId") Long accUserId);

    @Delete("DELETE FROM fe_note_auth WHERE id = #{id}")
    void deleteById(@Param("id") Long id);

    @Delete("DELETE FROM fe_note_auth WHERE note_id = #{noteId} AND acc_user_id = #{accUserId}")
    void deleteByNoteIdAndAccUserId(@Param("noteId") Long noteId, @Param("accUserId") Long accUserId);
}
