package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.FlowLedgerColumnPO;
import java.util.List;

/**
 * 台账列配置Mapper
 */
@Mapper
public interface FlowLedgerColumnMapper extends BaseMapper<FlowLedgerColumnPO> {

    List<FlowLedgerColumnPO> selectByConfigId(@Param("configId") String configId);

    int batchInsert(@Param("list") List<FlowLedgerColumnPO> columns);

    int deleteByConfigId(@Param("configId") String configId);

    /**
     * 根据表单ID查询列配置
     * 用于 FormDataApplicationService
     */
    @Select("SELECT id, column_id, config_id, field_name, column_title, column_name, column_type, " +
            "column_width, align, is_required, sortable, searchable, formatter, sort_no, del_flag " +
            "FROM fe_wf_ledger_column WHERE config_id = #{formId} AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY sort_no ASC")
    List<FlowLedgerColumnPO> selectByFormId(@Param("formId") String formId);

    /**
     * 根据表单ID和版本查询列配置
     * 用于 FormDataApplicationService
     */
    @Select("SELECT id, column_id, config_id, field_name, column_title, column_name, column_type, " +
            "column_width, align, is_required, sortable, searchable, formatter, sort_no, del_flag " +
            "FROM fe_wf_ledger_column WHERE config_id = #{formId} AND (del_flag = 0 OR del_flag IS NULL) " +
            "ORDER BY sort_no ASC")
    List<FlowLedgerColumnPO> selectByFormIdAndVersion(@Param("formId") String formId, @Param("version") String version);

    /**
     * 物理删除：根据 flowId 删除所有台账列配置（通过 config_id 关联 fe_wf_ledger_config.flow_id）
     * 用于彻底删除级联清理
     */
    @Delete("DELETE FROM fe_wf_ledger_column WHERE config_id IN " +
            "(SELECT config_id FROM fe_wf_ledger_config WHERE flow_id = #{flowId})")
    int deleteByFlowId(@Param("flowId") String flowId);
}
