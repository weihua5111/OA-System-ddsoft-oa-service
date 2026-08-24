package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.FlowLedgerConfigPO;
import java.util.List;

/**
 * 台账配置Mapper
 */
@Mapper
public interface FlowLedgerConfigMapper extends BaseMapper<FlowLedgerConfigPO> {

    FlowLedgerConfigPO selectByConfigId(@Param("configId") String configId);

    FlowLedgerConfigPO selectByFlowId(@Param("flowId") String flowId);

    FlowLedgerConfigPO selectByUrl(@Param("url") String url);

    List<FlowLedgerConfigPO> selectByFlowIdList(@Param("flowId") String flowId);

    int insertConfig(FlowLedgerConfigPO config);

    int updateConfig(FlowLedgerConfigPO config);

    int deleteByConfigId(@Param("configId") String configId);

    /**
     * 物理删除：根据 flowId（= modelKey）删除台账配置（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_ledger_config WHERE flow_id = #{flowId}")
    int deleteByFlowId(@Param("flowId") String flowId);
}
