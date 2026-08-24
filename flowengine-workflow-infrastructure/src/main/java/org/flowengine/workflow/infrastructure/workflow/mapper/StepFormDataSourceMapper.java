package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepFormDataSourcePO;
import java.util.List;

/**
 * 步骤表单数据源Mapper
 */
@Mapper
public interface StepFormDataSourceMapper extends BaseMapper<StepFormDataSourcePO> {

    @Select("SELECT id, data_source_id, step_id, proc_id, name, source_type, source_value, " +
            "source_config, multiple, required, create_time, del_flag " +
            "FROM fe_wf_step_form_datasource WHERE data_source_id = #{dataSourceId}")
    List<StepFormDataSourcePO> selectByDataSourceId(@Param("dataSourceId") String dataSourceId);

    List<StepFormDataSourcePO> selectByStepId(@Param("stepId") String stepId);

    List<StepFormDataSourcePO> selectByProcId(@Param("procId") String procId);

    int insertDataSource(StepFormDataSourcePO dataSource);

    int updateDataSource(StepFormDataSourcePO dataSource);

    int deleteByDataSourceId(@Param("dataSourceId") String dataSourceId);
}
