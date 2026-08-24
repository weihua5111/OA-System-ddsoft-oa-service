package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.workflow.infrastructure.workflow.persistence.StartEventCcPO;

import java.util.List;

/**
 * 流程开始事件抄送 Mapper - 对应 fe_wf_start_event_cc 表
 *
 * <p>20260723-新增：流程定义里"开始事件"配置的抄送人列表。
 * 流程启动成功后按此表抄送。</p>
 */
@Mapper
public interface StartEventCcMapper extends BaseMapper<StartEventCcPO> {

    /**
     * 根据流程定义ID查询开始事件抄送人列表
     */
    @Select("SELECT * FROM fe_wf_start_event_cc " +
            "WHERE proc_id = #{procId} AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY id ASC")
    List<StartEventCcPO> selectByProcId(@Param("procId") String procId);

    /**
     * 物理删除：根据 proc_id 删除该流程所有开始事件抄送配置
     */
    @Delete("DELETE FROM fe_wf_start_event_cc WHERE proc_id = #{procId}")
    int deleteByProcId(@Param("procId") String procId);
}