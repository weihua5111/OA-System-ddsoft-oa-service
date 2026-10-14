package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.instance.InstTimingSubmit;

import java.util.List;

/**
 * 流程实例定时提交仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_timing_submit 表的读写操作，应用层通过此接口访问定时提交记录，不直接依赖 Mapper/PO。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface InstTimingSubmitRepository {

    /**
     * 根据实例ID查询定时提交记录。
     * <p>
     * 等价替换原 {@code InstTimingSubmitMapper.selectByInstId} 自定义 SQL 原样转发。
     *
     * @param instId 流程实例ID
     * @return 命中的记录列表，未命中时返回空列表
     */
    List<InstTimingSubmit> findByInstId(String instId);

    /**
     * 根据实例ID删除定时提交记录（逻辑删除）。
     * <p>
     * 等价替换原 {@code InstTimingSubmitMapper.deleteByInstId} 自定义 SQL 原样转发。
     *
     * @param instId 流程实例ID
     * @return 删除数量
     */
    int deleteByInstId(String instId);

    /**
     * 根据实例ID取消定时提交（将状态改为已取消）。
     * <p>
     * 等价替换原 {@code InstTimingSubmitMapper.cancelByInstId} 自定义 SQL 原样转发。
     *
     * @param instId 流程实例ID
     * @return 更新数量
     */
    int cancelByInstId(String instId);

    /**
     * 查询待执行的定时提交记录。
     * <p>
     * 等价替换原 {@code InstTimingSubmitMapper.selectPendingSubmit} 自定义 SQL 原样转发。
     *
     * @return 待执行记录列表，未命中时返回空列表
     */
    List<InstTimingSubmit> findPendingSubmit();
}
