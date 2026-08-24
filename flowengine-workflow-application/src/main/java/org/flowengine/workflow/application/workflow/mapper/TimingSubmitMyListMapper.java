package org.flowengine.workflow.application.workflow.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.workflow.application.workflow.vo.TimingSubmitMyListVO;

import java.util.List;

/**
 * 定时提交列表 Mapper
 *
 * @author 陈伟华 Developer
 * @since JDK 25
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
            ORDER BY ts.create_time DESC
            LIMIT #{limit} OFFSET #{offset}
            """)
    List<TimingSubmitMyListVO> selectMyTimingSubmitList(
            @Param("userId") String userId,
            @Param("limit") int limit,
            @Param("offset") int offset
    );

    /**
     * 统计当前用户的定时提交数量
     */
    @Select("""
            SELECT COUNT(*) FROM fe_wf_timing_submit ts
            WHERE ts.submit_user = #{userId}
              AND (ts.del_flag = 0 OR ts.del_flag IS NULL)
            """)
    long countMyTimingSubmitList(@Param("userId") String userId);
}
