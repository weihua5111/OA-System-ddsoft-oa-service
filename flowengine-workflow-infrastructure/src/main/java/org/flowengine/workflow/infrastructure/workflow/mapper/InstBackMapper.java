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

    List<InstBackPO> selectByInstId(@Param("instId") String instId);

    InstBackPO selectLatestByInstId(@Param("instId") String instId);

    List<InstBackPO> selectByToUserId(@Param("toUserId") String toUserId);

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
