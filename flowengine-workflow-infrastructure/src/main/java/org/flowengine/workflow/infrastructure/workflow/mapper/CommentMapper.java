package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.workflow.infrastructure.workflow.persistence.CommentPO;
import java.util.List;

/**
 * 评论Mapper
 * 
 * 开发时间：2026-09-05
 * 作者：chenweihua
 * 职责：评论数据访问接口
 */
@Mapper
public interface CommentMapper extends BaseMapper<CommentPO> {

    @Select("SELECT * FROM fe_wf_comment WHERE inst_id = #{instId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY post_time DESC")
    List<CommentPO> selectByInstId(@Param("instId") String instId);

    @Select("SELECT * FROM fe_wf_comment WHERE pid = #{pid} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY post_time ASC")
    List<CommentPO> selectByPid(@Param("pid") String pid);

    @Select("SELECT * FROM fe_wf_comment WHERE inst_id = #{instId} AND (pid IS NULL OR pid = '') AND (del_flag = 0 OR del_flag IS NULL) ORDER BY post_time DESC")
    List<CommentPO> selectMainCommentsByInstId(@Param("instId") String instId);

    /**
     * 根据实例ID删除评论（逻辑删除）
     */
    @Delete("UPDATE fe_wf_comment SET del_flag = 1 WHERE inst_id = #{instId}")
    void deleteByInstId(@Param("instId") String instId);
}
