package org.flowengine.note.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.note.infrastructure.persistence.NoteSharePO;

import java.util.List;

/**
 * NoteShare mapper interface
 */
@Mapper
public interface NoteShareMapper extends BaseMapper<NoteSharePO> {

    @Select("SELECT id, note_id, note_share_people, note_share_obj_type, note_share_auth, " +
            "note_acc_app_url, note_acc_pc_url, share_token, expire_time, view_count, create_time " +
            "FROM fe_note_share WHERE share_token = #{shareToken}")
    NoteSharePO selectByShareToken(@Param("shareToken") String shareToken);

    @Select("SELECT id, note_id, note_share_people, note_share_obj_type, note_share_auth, " +
            "note_acc_app_url, note_acc_pc_url, share_token, expire_time, view_count, create_time " +
            "FROM fe_note_share WHERE note_id = #{noteId}")
    List<NoteSharePO> selectByNoteId(@Param("noteId") Long noteId);

    @Select("SELECT id, note_id, note_share_people, note_share_obj_type, note_share_auth, " +
            "note_acc_app_url, note_acc_pc_url, share_token, expire_time, view_count, create_time " +
            "FROM fe_note_share WHERE note_share_people = #{userId}")
    List<NoteSharePO> selectBySharePeople(@Param("userId") String userId);

    @Update("UPDATE fe_note_share SET view_count = view_count + 1 WHERE share_token = #{shareToken}")
    void incrementViewCount(@Param("shareToken") String shareToken);

    @Update("DELETE FROM fe_note_share WHERE id = #{id}")
    void deleteById(@Param("id") Long id);
}
