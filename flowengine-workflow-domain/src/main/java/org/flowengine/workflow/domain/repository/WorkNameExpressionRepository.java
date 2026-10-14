package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.WorkNameExpression;

import java.util.List;
import java.util.Optional;

/**
 * 工作名称表达式仓储接口（DDD 端口）
 * <p>
 * 封装 fe_workflow_work_name_expression 表的 CRUD 操作，
 * 应用层通过此接口管理表达式配置，不直接依赖 Mapper/PO。
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
public interface WorkNameExpressionRepository {

    /**
     * 根据流程定义 ID 查询表达式列表
     *
     * @param procId 流程定义 ID
     * @return 表达式列表
     */
    List<WorkNameExpression> findByProcId(String procId);

    /**
     * 插入表达式配置
     *
     * @param procId         流程定义 ID
     * @param expressionText 表达式文本
     * @param expressionName 表达式名称
     * @param isDefault      是否默认
     * @param createUser     创建人
     * @return 受影响行数
     */
    int insertExpression(String procId, String expressionText,
                         String expressionName, Boolean isDefault, Long createUser);

    /**
     * 更新表达式配置
     *
     * @param id             主键
     * @param expressionText 表达式文本
     * @param expressionName 表达式名称
     * @param isDefault      是否默认
     * @return 受影响行数
     */
    int updateExpression(Long id, String expressionText,
                         String expressionName, Boolean isDefault);

    /**
     * 根据 ID 软删除表达式
     *
     * @param id 主键
     * @return 受影响行数
     */
    int deleteById(Long id);

    /**
     * 清除指定流程定义的默认表达式标志
     *
     * @param procId 流程定义 ID
     * @return 受影响行数
     */
    int clearDefaultByProcId(String procId);

    /**
     * 根据主键查询表达式配置
     *
     * @param id 主键
     * @return 表达式配置，不存在时返回空
     */
    Optional<WorkNameExpression> findById(Long id);

    /**
     * 根据流程定义 ID 删除表达式配置
     *
     * @param procId 流程定义 ID
     * @return 受影响行数
     */
    int deleteByProcId(String procId);
}
