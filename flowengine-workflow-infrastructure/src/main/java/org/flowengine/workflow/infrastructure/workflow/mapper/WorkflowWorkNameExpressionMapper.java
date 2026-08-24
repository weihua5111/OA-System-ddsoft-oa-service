package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowWorkNameExpressionPO;
import java.util.List;

/**
 * 表达式配置Mapper接口
 */
@Mapper
public interface WorkflowWorkNameExpressionMapper extends BaseMapper<WorkflowWorkNameExpressionPO> {

    /**
     * 根据流程定义ID查询表达式列表
     */
    List<WorkflowWorkNameExpressionPO> selectByProcId(@Param("procId") String procId);

    /**
     * 插入表达式配置
     */
    int insertExpression(@Param("procId") String procId,
                          @Param("expressionText") String expressionText,
                          @Param("expressionName") String expressionName,
                          @Param("isDefault") Boolean isDefault,
                          @Param("createUser") Long createUser);

    /**
     * 更新表达式配置
     */
    int updateExpression(@Param("id") Long id,
                         @Param("expressionText") String expressionText,
                         @Param("expressionName") String expressionName,
                         @Param("isDefault") Boolean isDefault);

    /**
     * 根据ID删除表达式（软删除）
     */
    int deleteById(@Param("id") Long id);

    /**
     * 根据流程定义ID删除表达式配置
     */
    int deleteByProcId(@Param("procId") String procId);

    /**
     * 清除流程默认表达式配置
     */
    int clearDefaultByProcId(@Param("procId") String procId);
}
