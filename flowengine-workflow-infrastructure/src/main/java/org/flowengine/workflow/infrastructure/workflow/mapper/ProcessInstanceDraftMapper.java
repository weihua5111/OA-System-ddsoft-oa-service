package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessInstanceDraftPO;

/**
 * 流程草稿Mapper接口
 */
@Mapper
public interface ProcessInstanceDraftMapper extends BaseMapper<ProcessInstanceDraftPO> {

    /**
     * 根据定义Key和业务Key查询草稿
     */
    ProcessInstanceDraftPO selectByDefinitionKeyAndBusinessKey(
            @Param("definitionKey") String definitionKey,
            @Param("businessKey") String businessKey);

    /**
     * 根据创建人查询草稿
     */
    java.util.List<ProcessInstanceDraftPO> selectByCreateUser(@Param("createUser") String createUser);

    /**
     * 删除草稿
     */
    int deleteByDefinitionKeyAndBusinessKey(
            @Param("definitionKey") String definitionKey,
            @Param("businessKey") String businessKey);
}
