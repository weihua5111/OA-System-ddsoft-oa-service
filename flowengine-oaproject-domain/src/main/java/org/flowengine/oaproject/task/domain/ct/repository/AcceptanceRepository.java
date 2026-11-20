package org.flowengine.oaproject.task.domain.ct.repository;

import org.flowengine.oaproject.task.domain.ct.model.Acceptance;

import java.util.List;

/**
 * 20261116-chenweihua：验收仓储接口（ct 重构 T0-04 守卫依赖；完整验收流程 M1）
 */
public interface AcceptanceRepository {

    Long save(Acceptance entity);

    Acceptance findById(Long id);

    List<Acceptance> findByTaskId(Long taskId);

    /** 是否存在已通过的验收（result=1），供 AUDITING→DONE 守卫使用 */
    boolean existsPassed(Long taskId);
}