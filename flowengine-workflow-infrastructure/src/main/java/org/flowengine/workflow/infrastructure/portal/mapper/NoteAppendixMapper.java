package org.flowengine.workflow.infrastructure.portal.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Update;
import org.flowengine.workflow.infrastructure.portal.persistence.NoteAppendixPO;

import java.util.List;

/**
 * 笔记附件Mapper接口
 */
@Mapper
public interface NoteAppendixMapper extends BaseMapper<NoteAppendixPO> {

    /**
     * 查询笔记的所有附件（按排序号）
     */
    @Select("""
        SELECT id, note_id, file_id, file_name, file_size, file_type, file_url, file_ext, 
               sort_order, remark, create_by, create_time, update_by, update_time 
        FROM fe_note_appendix 
        WHERE note_id = #{noteId} 
        ORDER BY sort_order ASC, id ASC
        """)
    List<NoteAppendixPO> selectByNoteId(@Param("noteId") Long noteId);

    /**
     * 查询单个附件详情
     */
    @Select("""
        SELECT id, note_id, file_id, file_name, file_size, file_type, file_url, file_ext, 
               sort_order, remark, create_by, create_time, update_by, update_time 
        FROM fe_note_appendix 
        WHERE id = #{id} AND note_id = #{noteId}
        """)
    NoteAppendixPO selectByIdAndNoteId(@Param("id") Long id, @Param("noteId") Long noteId);

    /**
     * 查询附件数量
     */
    @Select("SELECT COUNT(*) FROM fe_note_appendix WHERE note_id = #{noteId}")
    int countByNoteId(@Param("noteId") Long noteId);

    /**
     * 检查附件是否已存在
     */
    @Select("""
        SELECT COUNT(*) FROM fe_note_appendix 
        WHERE note_id = #{noteId} AND file_id = #{fileId}
        """)
    int existsByNoteIdAndFileId(@Param("noteId") Long noteId, @Param("fileId") Long fileId);

    /**
     * 删除指定附件
     */
    @Delete("DELETE FROM fe_note_appendix WHERE id = #{id} AND note_id = #{noteId}")
    int deleteByIdAndNoteId(@Param("id") Long id, @Param("noteId") Long noteId);

    /**
     * 删除笔记的所有附件
     */
    @Delete("DELETE FROM fe_note_appendix WHERE note_id = #{noteId}")
    int deleteByNoteId(@Param("noteId") Long noteId);

    /**
     * 更新排序号
     */
    @Update("UPDATE fe_note_appendix SET sort_order = #{sortOrder}, update_by = #{operator}, update_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int updateSortOrder(@Param("id") Long id, @Param("sortOrder") Integer sortOrder, @Param("operator") String operator);
}
