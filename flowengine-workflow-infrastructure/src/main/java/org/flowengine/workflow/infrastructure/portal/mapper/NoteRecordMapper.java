package org.flowengine.workflow.infrastructure.portal.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.workflow.infrastructure.portal.persistence.NoteRecordPO;

import java.util.List;

/**
 * 笔记操作记录Mapper接口
 */
@Mapper
public interface NoteRecordMapper extends BaseMapper<NoteRecordPO> {

    /**
     * 查询笔记的操作记录（按时间倒序）
     */
    @Select("SELECT * FROM fe_note_record WHERE note_id = #{noteId} ORDER BY create_time DESC LIMIT #{limit}")
    List<NoteRecordPO> selectByNoteId(@Param("noteId") Long noteId, @Param("limit") int limit);

    /**
     * 查询用户的操作记录
     */
    @Select("SELECT * FROM fe_note_record WHERE operate_by = #{userId} ORDER BY create_time DESC LIMIT #{limit}")
    List<NoteRecordPO> selectByOperateBy(@Param("userId") String userId, @Param("limit") int limit);
}
