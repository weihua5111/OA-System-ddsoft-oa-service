package org.flowengine.okr.domain.repository;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 20261107-chenweihua
 * 目标协作人仓储（领域层端口，不泄漏 MyBatis 类型）。
 */
public interface FeOkrObjectiveCollaboratorRepository {

    /** 某目标的协作人名单（按目标维度，展示/回填用） */
    List<Long> selectUserIdsByObjectiveId(Long objectiveId);

    /** 批量：多个目标的协作人名单（列表/树一次取全，避免 N+1） */
    Map<Long, List<Long>> selectUserIdsByObjectiveIds(Collection<Long> objectiveIds);

    /** 某用户参与协作的全部目标 id（数据权限收窄用） */
    List<Long> selectObjectiveIdsByUserId(Long userId);

    /** 判断某用户是否为目标协作人（详情可读性判定） */
    boolean exists(Long objectiveId, Long userId);

    /**
     * 全量覆盖目标的协作人：先软删旧关联，再批量插入新关联。
     * 20261107-chenweihua：空入参等价于清空协作人；null 视为「未传、不修改」由调用方前置判断。
     */
    void replace(Long objectiveId, List<Long> userIds);
}
