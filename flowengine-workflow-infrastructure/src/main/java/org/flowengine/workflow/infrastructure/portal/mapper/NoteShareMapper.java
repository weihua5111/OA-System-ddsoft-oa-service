package org.flowengine.workflow.infrastructure.portal.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Update;
import org.flowengine.workflow.infrastructure.portal.persistence.NoteSharePO;

import java.util.List;

/**
 * 笔记分享Mapper接口
 */
@Mapper
public interface NoteShareMapper extends BaseMapper<NoteSharePO> {

    /**
     * 查询笔记的所有分享记录
     */
    @Select("SELECT * FROM fe_note_share WHERE note_id = #{noteId} ORDER BY create_time DESC")
    List<NoteSharePO> selectByNoteId(@Param("noteId") Long noteId);

    /**
     * 根据分享码查询分享记录
     */
    @Select("SELECT * FROM fe_note_share WHERE share_code = #{shareCode} AND enabled = 1")
    NoteSharePO selectByShareCode(@Param("shareCode") String shareCode);

    /**
     * 增量访问次数
     */
    @Update("UPDATE fe_note_share SET access_times = access_times + 1 WHERE id = #{id}")
    int incrementAccessTimes(@Param("id") Long id);

    /**
     * 禁用分享
     */
    @Update("UPDATE fe_note_share SET enabled = 0 WHERE id = #{id}")
    int disable(@Param("id") Long id);

    /**
     * 删除分享记录
     */
    @Delete("DELETE FROM fe_note_share WHERE id = #{id}")
    int deleteById(@Param("id") Long id);
}
