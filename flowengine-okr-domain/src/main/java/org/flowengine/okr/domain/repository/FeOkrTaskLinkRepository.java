package org.flowengine.okr.domain.repository;

import org.flowengine.okr.domain.entity.FeOkrTaskLink;

import java.util.Collection;
import java.util.List;

/**
 * 任务关联仓储。
 * 20261010-chenweihua：领域层端口。双向高频查询，索引按两个方向分别建。
 */
public interface FeOkrTaskLinkRepository {

    /** 按主键查 */
    FeOkrTaskLink selectById(Long id);

    /** KR → 任务：查某 KR 挂载的任务 */
    List<FeOkrTaskLink> selectByKeyResultId(Long keyResultId);

    /** 批量：查多个 KR 挂载的任务 */
    List<FeOkrTaskLink> selectByKeyResultIds(Collection<Long> keyResultIds);

    /** 任务 → KR：查某任务所属的 OKR（任务页回显） */
    List<FeOkrTaskLink> selectByTaskId(Long taskId);

    /** 查某周期全部关联关系（M12 链路视图） */
    List<FeOkrTaskLink> selectByCycleId(Long cycleId);

    /** 查某 KR + 任务的关联（唯一性判定，用于防重复挂载） */
    FeOkrTaskLink selectByKrAndTask(Long keyResultId, Long taskId);

    /** 新增，返回主键 */
    Long insert(FeOkrTaskLink link);

    /** 整行更新 */
    int update(FeOkrTaskLink link);

    /** 逻辑删除（解绑） */
    int deleteById(Long id);

    /** 按 KR + 任务解绑（方案 §5.2 unlink 签名） */
    int deleteByKrAndTask(Long keyResultId, Long taskId);
}
