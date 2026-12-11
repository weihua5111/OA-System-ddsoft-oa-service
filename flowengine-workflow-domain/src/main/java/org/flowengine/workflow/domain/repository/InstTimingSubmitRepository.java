package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.instance.InstTimingSubmit;

import java.util.List;

/**
 * 流程实例定时提交仓储接口（DDD 端口）
 * <p>
 * 封装 fe_wf_timing_submit 表的读写操作，应用层通过此接口访问定时提交记录，不直接依赖 Mapper/PO。
 *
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

    // ==================== AD-002 第七批新增（TimingSubmitApiService 注入端口化） ====================

    /**
     * 根据任务ID查询定时提交记录（最新一条）。
     * <p>
     * 口径逐字沿用 {@code InstTimingSubmitMapper.selectByTaskId} 自定义 SQL：
     * task_id 等值 + del_flag 正常，ORDER BY create_time DESC LIMIT 1。
     * 与 {@link #findByInstId(String)}（按实例查全量列表）不是同一口径，不可互换。
     *
     * @param taskId 任务ID（调用方传参口径由调用方承载，本方法不做折算）
     * @return 命中的记录；未命中返回 null
     */
    InstTimingSubmit findByTaskId(String taskId);

    /**
     * 插入一条定时提交记录（MyBatis-Plus BaseMapper.insert 语义）。
     * <p>
     * 口径逐字沿用迁移前 {@code TimingSubmitApiService} 的 {@code instTimingSubmitMapper.insert}：
     * 全字段转 PO 后原样转交，id 由 ASSIGN_ID 生成并<b>回写入参领域对象</b>
     * （迁移前调用方 insert 后读 {@code submit.getId()} 组装响应，回写语义必须保留），
     * 仅插入非 null 列。冲突异常不吞，原样上抛。
     *
     * @param row 待插入记录
     * @return 影响行数
     */
    int insert(InstTimingSubmit row);

    /**
     * 按主键更新定时提交状态。
     * <p>
     * 口径逐字沿用 {@code InstTimingSubmitMapper.updateStatus} 自定义 SQL：
     * SET status + update_time=CURRENT_TIMESTAMP，WHERE id（不带 del_flag/status 前置条件，
     * 守卫由调用方承载）。
     *
     * @param id     记录ID
     * @param status 新状态
     * @return 更新数量
     */
    int updateStatus(Long id, Integer status);
}
