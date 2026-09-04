package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.definition.ProcInfo;

/**
 * 流程定义信息仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_proc_info 表的持久化操作，
 * 应用层通过此接口完成部署、级联删除和恢复，不直接依赖 Mapper/PO。
 *
 * @author Devin
 * @date 2026-09-04
 */
public interface ProcInfoRepository {

    /**
     * 插入一条流程定义记录
     *
     * @param procInfo 流程定义领域模型
     * @return 受影响行数
     */
    int insert(ProcInfo procInfo);

    /**
     * 清除指定 modelKey 下所有版本的 latest 标志（置 0）
     *
     * @param modelKey 流程模型键
     * @return 受影响行数
     */
    int clearLatest(String modelKey);

    /**
     * 按模型键软删除所有版本（del_flag = 1）
     *
     * @param modelKey 流程模型键
     * @return 受影响行数
     */
    int logicDeleteByModelKey(String modelKey);

    /**
     * 按模型键恢复软删除的记录（del_flag = 0）
     *
     * @param modelKey 流程模型键
     * @return 受影响行数
     */
    int restoreByModelKey(String modelKey);

    /**
     * 按模型键物理删除所有版本的记录
     *
     * @param modelKey 流程模型键
     * @return 受影响行数
     */
    int deleteByModelKey(String modelKey);
}
