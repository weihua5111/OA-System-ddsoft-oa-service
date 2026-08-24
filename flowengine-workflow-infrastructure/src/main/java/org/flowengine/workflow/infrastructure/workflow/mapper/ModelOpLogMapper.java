package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.ModelOpLogPO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 流程模型操作日志Mapper
 */
@Mapper
public interface ModelOpLogMapper extends BaseMapper<ModelOpLogPO> {

    /**
     * 分页查询日志
     */
    @Select("<script>" +
            "SELECT * FROM fe_wf_model_op_log WHERE 1=1 " +
            "<if test='keyword != null and keyword.toString().trim() != \"\"'>" +
            " AND (model_name ILIKE '%' || #{keyword} || '%' OR model_key ILIKE '%' || #{keyword} || '%' OR operator_name ILIKE '%' || #{keyword} || '%')" +
            "</if>" +
            "<if test='operation != null and operation != \"\"'>" +
            " AND operation = #{operation}" +
            "</if>" +
            "<if test='startTime != null'>" +
            " AND operate_time &gt;= #{startTime}" +
            "</if>" +
            "<if test='endTime != null'>" +
            " AND operate_time &lt;= #{endTime}" +
            "</if>" +
            " ORDER BY operate_time DESC" +
            " LIMIT #{pageSize} OFFSET #{offset}" +
            "</script>")
    List<ModelOpLogPO> selectPage(
            @Param("keyword") String keyword,
            @Param("operation") String operation,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("offset") int offset,
            @Param("pageSize") int pageSize);

    /**
     * 统计总数
     */
    @Select("<script>" +
            "SELECT COUNT(*) FROM fe_wf_model_op_log WHERE 1=1 " +
            "<if test='keyword != null and keyword.toString().trim() != \"\"'>" +
            " AND (model_name ILIKE '%' || #{keyword} || '%' OR model_key ILIKE '%' || #{keyword} || '%' OR operator_name ILIKE '%' || #{keyword} || '%')" +
            "</if>" +
            "<if test='operation != null and operation != \"\"'>" +
            " AND operation = #{operation}" +
            "</if>" +
            "<if test='startTime != null'>" +
            " AND operate_time &gt;= #{startTime}" +
            "</if>" +
            "<if test='endTime != null'>" +
            " AND operate_time &lt;= #{endTime}" +
            "</if>" +
            "</script>")
    long countPage(
            @Param("keyword") String keyword,
            @Param("operation") String operation,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);

    /**
     * 查询所有（用于导出）
     */
    @Select("<script>" +
            "SELECT * FROM fe_wf_model_op_log WHERE 1=1 " +
            "<if test='keyword != null and keyword.toString().trim() != \"\"'>" +
            " AND (model_name ILIKE '%' || #{keyword} || '%' OR model_key ILIKE '%' || #{keyword} || '%' OR operator_name ILIKE '%' || #{keyword} || '%')" +
            "</if>" +
            "<if test='operation != null and operation != \"\"'>" +
            " AND operation = #{operation}" +
            "</if>" +
            "<if test='startTime != null'>" +
            " AND operate_time &gt;= #{startTime}" +
            "</if>" +
            "<if test='endTime != null'>" +
            " AND operate_time &lt;= #{endTime}" +
            "</if>" +
            " ORDER BY operate_time DESC" +
            "</script>")
    List<ModelOpLogPO> selectAllForExport(
            @Param("keyword") String keyword,
            @Param("operation") String operation,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);

    /**
     * 物理删除：根据 modelKey 删除该流程所有操作日志（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_model_op_log WHERE model_key = #{modelKey}")
    int deleteByModelKey(@Param("modelKey") String modelKey);
}
