package org.flowengine.note.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.note.infrastructure.persistence.NoteRecordPO;

import java.util.List;

/**
 * NoteRecord mapper interface
 */
@Mapper
public interface NoteRecordMapper extends BaseMapper<NoteRecordPO> {

    @Select("SELECT id, note_id, acc_driver, acc_ip, record_type, record_info, user_id, create_time " +
            "FROM fe_note_record WHERE note_id = #{noteId} ORDER BY create_time DESC")
    List<NoteRecordPO> selectByNoteId(@Param("noteId") Long noteId);

    @Select("SELECT id, note_id, acc_driver, acc_ip, record_type, record_info, user_id, create_time " +
            "FROM fe_note_record WHERE user_id = #{userId} ORDER BY create_time DESC")
    List<NoteRecordPO> selectByUserId(@Param("userId") Long userId);

    @Select("SELECT id, note_id, acc_driver, acc_ip, record_type, record_info, user_id, create_time " +
            "FROM fe_note_record WHERE note_id = #{noteId} ORDER BY create_time DESC")
    List<NoteRecordPO> selectByNoteIdOrderByCreateTimeDesc(@Param("noteId") Long noteId);

    @Select("SELECT COUNT(*) FROM fe_note_record WHERE note_id = #{noteId}")
    long countByNoteId(@Param("noteId") Long noteId);
}
