package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.workflow.infrastructure.workflow.persistence.MonitorStatPO;

import java.util.List;

/**
 * 流程监控统计Mapper接口
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Mapper
public interface MonitorStatMapper extends BaseMapper<MonitorStatPO> {

    /**
     * 根据统计日期查询
     */
    @Select("SELECT id, stat_date, proc_def_key, proc_def_name, start_count, complete_count, " +
            "running_count, reject_count, cancel_count, avg_duration, total_duration, handle_count, " +
            "tenant_id, create_time, update_time " +
            "FROM fe_wf_monitor_stat WHERE stat_date = #{statDate}")
    List<MonitorStatPO> selectByStatDate(@Param("statDate") String statDate);

    /**
     * 根据流程定义Key查询
     */
    @Select("SELECT id, stat_date, proc_def_key, proc_def_name, start_count, complete_count, " +
            "running_count, reject_count, cancel_count, avg_duration, total_duration, handle_count, " +
            "tenant_id, create_time, update_time " +
            "FROM fe_wf_monitor_stat WHERE proc_def_key = #{procDefKey} ORDER BY stat_date DESC")
    List<MonitorStatPO> selectByProcDefKey(@Param("procDefKey") String procDefKey);

    /**
     * 根据日期范围查询
     */
    @Select("SELECT id, stat_date, proc_def_key, proc_def_name, start_count, complete_count, " +
            "running_count, reject_count, cancel_count, avg_duration, total_duration, handle_count, " +
            "tenant_id, create_time, update_time " +
            "FROM fe_wf_monitor_stat WHERE stat_date BETWEEN #{startDate} AND #{endDate} " +
            "ORDER BY stat_date DESC")
    List<MonitorStatPO> selectByDateRange(@Param("startDate") String startDate, @Param("endDate") String endDate);

    /**
     * 更新统计数据
     */
    @Update("UPDATE fe_wf_monitor_stat SET " +
            "start_count = #{startCount}, complete_count = #{completeCount}, " +
            "running_count = #{runningCount}, reject_count = #{rejectCount}, " +
            "cancel_count = #{cancelCount}, avg_duration = #{avgDuration}, " +
            "total_duration = #{totalDuration}, handle_count = #{handleCount}, " +
            "update_time = CURRENT_TIMESTAMP " +
            "WHERE stat_date = #{statDate} AND proc_def_key = #{procDefKey}")
    int updateStat(@Param("statDate") String statDate, @Param("procDefKey") String procDefKey,
                   @Param("startCount") Long startCount, @Param("completeCount") Long completeCount,
                   @Param("runningCount") Long runningCount, @Param("rejectCount") Long rejectCount,
                   @Param("cancelCount") Long cancelCount, @Param("avgDuration") Double avgDuration,
                   @Param("totalDuration") Long totalDuration, @Param("handleCount") Long handleCount);
}
