package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.workflow.infrastructure.workflow.persistence.WfUrgencyChangeLogPO;

import java.util.List;

/**
 * 紧急程度变更日志Mapper
 *
 */
@Mapper
public interface WfUrgencyChangeLogMapper extends BaseMapper<WfUrgencyChangeLogPO> {

    /**
     * 列清单与 WfUrgencyChangeLogPO 的 @TableField 一一对应（表 fe_wf_urgency_change_log）。
     * change_time NOT NULL 且有索引，作为「最近」排序列；del_flag 软删过滤沿用兄弟 Mapper 口径。
     */
    String COLS = "id, log_id, inst_id, proc_id, proc_key, old_urgency, old_urgency_name, "
            + "new_urgency, new_urgency_name, change_user_id, change_user_name, change_reason, "
            + "change_time, create_time, tenant_id, del_flag";

    /**
     * 根据实例ID查询变更日志（change_time 倒序，最新在前）。
     * 原方法无 SQL 绑定，运行期首次调用即抛 Invalid bound statement (not found)。
     */
    @Select("SELECT " + COLS + " FROM fe_wf_urgency_change_log "
            + "WHERE inst_id = #{instId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY change_time DESC")
    List<WfUrgencyChangeLogPO> selectByInstId(@Param("instId") String instId);

    /**
     * 根据变更用户ID查询变更日志（列 change_user_id，change_time 倒序）。
     */
    @Select("SELECT " + COLS + " FROM fe_wf_urgency_change_log "
            + "WHERE change_user_id = #{userId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY change_time DESC")
    List<WfUrgencyChangeLogPO> selectByUserId(@Param("userId") String userId);

    /**
     * 查询实例最近的变更日志：change_time 倒序取前 limit 条。
     */
    @Select("SELECT " + COLS + " FROM fe_wf_urgency_change_log "
            + "WHERE inst_id = #{instId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY change_time DESC LIMIT #{limit}")
    List<WfUrgencyChangeLogPO> selectRecentByInstId(@Param("instId") String instId, @Param("limit") int limit);
}
