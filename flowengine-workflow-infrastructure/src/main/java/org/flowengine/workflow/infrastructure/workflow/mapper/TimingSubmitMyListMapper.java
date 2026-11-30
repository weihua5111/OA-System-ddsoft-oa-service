package org.flowengine.workflow.infrastructure.workflow.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.workflow.infrastructure.workflow.persistence.TimingSubmitMyListPO;

import java.util.List;

/**
 * 定时提交列表 Mapper
 *
 * <p>：本类原位于 application 层（application.workflow.mapper），
 * 因 Mapper 属于数据访问设施，按 DDD 分层应归属 infrastructure。
 * 同时把返回类型从 application 层 VO 换成 infrastructure 层 PO
 * （{@link TimingSubmitMyListPO}），避免 infrastructure → application 的反向依赖。
 * SQL 与分页语义保持原样，零行为变更。
 *
 */
@Mapper
public interface TimingSubmitMyListMapper {

    /**
     * 查询当前用户的定时提交列表
     */
    @Select("""
            SELECT ts.id AS timing_id, ts.inst_id, ts.task_id, 
                   i.process_name AS proc_name, i.name AS title,
                   ts.step_id AS step_name, ts.submit_time AS timing_submit_time,
                   ts.status, ts.remark AS opinion, ts.create_time
            FROM fe_wf_timing_submit ts
            LEFT JOIN fe_wf_inst_info i ON ts.inst_id = i.inst_id
            WHERE ts.submit_user = #{userId}
              AND (ts.del_flag = 0 OR ts.del_flag IS NULL)
              AND (i.inst_id IS NULL OR (i.delete_status = 0 OR i.delete_status IS NULL))
            ORDER BY ts.create_time DESC
            LIMIT #{limit} OFFSET #{offset}
            """)
    List<TimingSubmitMyListPO> selectMyTimingSubmitList(
            @Param("userId") String userId,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    /**
     * 统计当前用户的定时提交数量
     */
    @Select("""
            SELECT COUNT(*) FROM fe_wf_timing_submit ts
            LEFT JOIN fe_wf_inst_info i ON ts.inst_id = i.inst_id
            WHERE ts.submit_user = #{userId}
              AND (ts.del_flag = 0 OR ts.del_flag IS NULL)
              AND (i.inst_id IS NULL OR (i.delete_status = 0 OR i.delete_status IS NULL))
            """)
    long countMyTimingSubmitList(@Param("userId") String userId);
}
