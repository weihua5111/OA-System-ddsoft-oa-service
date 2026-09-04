package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.ModelOpLog;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 模型操作日志仓储接口
 *
 * 开发时间：2026-09-04
 * 职责：模型操作日志的持久化操作，不包含业务逻辑
 */
public interface ModelOpLogRepository {

    /**
     * 保存操作日志
     * @param modelOpLog 操作日志领域对象
     * @return 保存后的操作日志
     */
    ModelOpLog save(ModelOpLog modelOpLog);

    /**
     * 根据模型ID查询操作日志
     * @param modelId 模型ID
     * @return 操作日志列表
     */
    List<ModelOpLog> findByModelId(Long modelId);

    /**
     * 分页查询操作日志
     * @param keyword 关键字（模型名称/Key/操作人，模糊匹配）
     * @param operation 操作类型
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @param offset 偏移量
     * @param pageSize 每页大小
     * @return 操作日志列表
     */
    List<ModelOpLog> findPage(String keyword, String operation,
                              LocalDateTime startTime, LocalDateTime endTime,
                              int offset, int pageSize);

    /**
     * 统计操作日志总数
     * @param keyword 关键字
     * @param operation 操作类型
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 总数
     */
    long countPage(String keyword, String operation,
                   LocalDateTime startTime, LocalDateTime endTime);

    /**
     * 查询全部操作日志（用于导出）
     * @param keyword 关键字
     * @param operation 操作类型
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @return 操作日志列表
     */
    List<ModelOpLog> findAllForExport(String keyword, String operation,
                                     LocalDateTime startTime, LocalDateTime endTime);

    /**
     * 根据模型Key物理删除所有操作日志
     * @param modelKey 模型Key
     * @return 影响行数
     */
    int deleteByModelKey(String modelKey);
}
