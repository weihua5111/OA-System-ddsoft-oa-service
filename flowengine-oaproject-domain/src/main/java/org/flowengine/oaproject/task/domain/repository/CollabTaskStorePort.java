package org.flowengine.oaproject.task.domain.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import java.io.Serializable;
import java.util.Collection;
import java.util.List;
import org.flowengine.oaproject.task.domain.model.CollabTask;

/**
 * CollabTask 仓储端口。
 *
 * <p>方法签名与 Mapper 等价，application 只换依赖类型、不改查询逻辑。
 * 方法集为 application 实际调用到的子集，按需扩展。
 */
public interface CollabTaskStorePort {

    /** 创建持久化对象实例，使 application 不必直接构造 PO。 */
    CollabTask create();

    CollabTask selectById(Serializable id);

    List<CollabTask> selectBatchIds(Collection<? extends Serializable> idList);

    CollabTask selectOne(Wrapper<CollabTask> queryWrapper);

    List<CollabTask> selectList(Wrapper<CollabTask> queryWrapper);

    <E extends IPage<CollabTask>> E selectPage(E page, Wrapper<CollabTask> queryWrapper);

    int insert(CollabTask entity);

    int updateById(CollabTask entity);

    int update(CollabTask entity, Wrapper<CollabTask> updateWrapper);

    List<CollabTask> selectRecyclePage(String keyword, Long deptId, int offset, int size);

    long countRecycle(String keyword, Long deptId);

    int restoreById(Long id);

    /**
     * 递归收集后代任务 ID。tenantId 显式传入：递归 CTE 的 mapper 跳过了租户拦截器自动改写，
     * 租户过滤由 SQL 里的 {@code tenant_id = #{tenantId}} 承担，调用方必须传当前租户。
     */
    List<Long> selectSubtreeIds(Long id, String tenantId);

    int softDeleteSubtree(Long id, Long userId, String tenantId);

    int restoreSubtree(Long id, String tenantId);

    int deleteForeverById(Long id);

    int deleteForeverSubtree(Long id, String tenantId);
}
