package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstBackPO;
import java.util.List;

/**
 * 流程退回Mapper
 */
@Mapper
public interface InstBackMapper extends BaseMapper<InstBackPO> {

    /**
     * 列清单与 InstBackPO 字段一一对应（camelCase→snake_case）。
     * 表 fe_wf_inst_back 无 del_flag 列，故不加软删过滤；tenant_id 在 PO 无映射字段，不取。
     */
    String COLS = "id, inst_id, from_step_id, from_step_name, from_user_id, to_step_id, to_step_name, "
            + "to_user_id, back_time, to_task_id, opinion, back_type, from_user_name, to_user_name, create_time";

    /**
     * 按实例ID查退回记录（退回历史面板）。back_time NOT NULL，按其自然倒序（最新在前），
     * 与 selectLatestByInstId 的「最新」口径一致。原方法无 SQL 绑定，运行期必抛 BindingException。
     */
    @Select("SELECT " + COLS + " FROM fe_wf_inst_back WHERE inst_id = #{instId} ORDER BY back_time DESC")
    List<InstBackPO> selectByInstId(@Param("instId") String instId);

    /**
     * 取实例最新一条退回记录：按 back_time 倒序 LIMIT 1（back_time 为退回业务时间，NOT NULL）。
     */
    @Select("SELECT " + COLS + " FROM fe_wf_inst_back WHERE inst_id = #{instId} ORDER BY back_time DESC LIMIT 1")
    InstBackPO selectLatestByInstId(@Param("instId") String instId);

    /**
     * 按被退回人ID查退回记录，back_time 倒序。
     */
    @Select("SELECT " + COLS + " FROM fe_wf_inst_back WHERE to_user_id = #{toUserId} ORDER BY back_time DESC")
    List<InstBackPO> selectByToUserId(@Param("toUserId") String toUserId);

    /**
     * 统计实例退回记录数。
     */
    @Select("SELECT COUNT(*) FROM fe_wf_inst_back WHERE inst_id = #{instId}")
    int countByInstId(@Param("instId") String instId);

    /**
     * 物理删除：根据 instId 删除该实例所有退回记录（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_inst_back WHERE inst_id = #{instId}")
    int deleteByInstId(@Param("instId") String instId);

    /**
     * 物理删除：根据 proc_key 删除该流程所有退回记录（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_inst_back WHERE inst_id IN (SELECT inst_id FROM fe_wf_inst_info WHERE proc_key = #{procKey})")
    int deleteByProcKey(@Param("procKey") String procKey);
}
