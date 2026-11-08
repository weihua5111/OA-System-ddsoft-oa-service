package org.flowengine.superform.domain.repository;

import org.flowengine.superform.domain.model.entity.SuperFormInstanceShare;

import java.util.List;

/**
 * 超级表单实例分享关系仓储接口（DDD Domain 层）
 * <p>
 * 20261108-chenweihua：新增分享关系仓储接口。
 */
public interface SuperFormInstanceShareRepository {

    /** 按实例ID查询分享关系 */
    List<SuperFormInstanceShare> selectByInstanceId(Long instanceId);

    /** 按被分享人查询实例ID集合（用于「分享给我的」范围） */
    List<Long> selectInstanceIdsByUserId(String userId);

    /** 查询单条分享关系 */
    SuperFormInstanceShare selectByInstanceAndUser(Long instanceId, String userId);

    /** 新增 */
    int insert(SuperFormInstanceShare entity);

    /** 取消分享（逻辑删除） */
    int deleteByInstanceAndUser(Long instanceId, String userId);
}
