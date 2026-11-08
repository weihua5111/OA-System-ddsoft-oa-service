package org.flowengine.superform.domain.repository;

import org.flowengine.superform.domain.model.entity.SuperFormInstanceRecord;

import java.util.Collection;
import java.util.List;

/**
 * 超级表单实例记录关联仓储接口（DDD Domain 层）
 * <p>
 * 20261108-chenweihua：新增超级表单实例记录关联仓储接口。
 */
public interface SuperFormInstanceRecordRepository {

    /** 按实例ID与业务类型查询关联记录 */
    List<SuperFormInstanceRecord> selectByInstanceAndType(Long instanceId, String bizType);

    /** 按实例ID查询全部关联记录 */
    List<SuperFormInstanceRecord> selectByInstanceId(Long instanceId);

    /** 按业务类型与业务ID集合反查实例ID（用于判断某业务记录归属哪些实例） */
    List<Long> selectInstanceIdsByBizTypeAndIds(String bizType, Collection<String> bizIds);

    /** 新增 */
    int insert(SuperFormInstanceRecord entity);

    /** 批量新增 */
    int insertBatch(List<SuperFormInstanceRecord> entities);

    /** 批量逻辑删除（按实例ID） */
    int deleteByInstanceIds(List<Long> instanceIds);

    /**
     * 解除单条关联（按实例 + 业务类型 + 业务ID）。
     * <p>
     * 只删关联，不动业务记录本身——业务记录是各域的真实数据。
     */
    int deleteByInstanceAndBiz(Long instanceId, String bizType, String bizId);
}
