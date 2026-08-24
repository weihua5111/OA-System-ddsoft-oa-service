package org.flowengine.domain.repository.im;

import org.flowengine.domain.model.im.aggregate.Attention;

import java.util.List;
import java.util.Optional;

/**
 * 关注仓储接口
 *
 * @author ChenWeihua
 */
public interface AttentionRepository {

    /**
     * 保存关注关系
     */
    Attention save(Attention attention);

    /**
     * 根据ID查询
     */
    Optional<Attention> findById(String id);

    /**
     * 查询用户的关注列表
     */
    List<Attention> findByFromId(String fromId);

    /**
     * 查询用户的粉丝列表
     */
    List<Attention> findByToUserId(String toUserId);

    /**
     * 查询双向关注关系
     */
    Optional<Attention> findByFromIdAndToUserId(String fromId, String toUserId);

    /**
     * 删除关注关系
     */
    void delete(String id);

    /**
     * 根据用户ID删除所有关注
     */
    void deleteByFromId(String fromId);

    /**
     * 获取可建群的好友列表（互相关注的用户）
     */
    List<String> findMutualAttentionUserIds(String userId);

    /**
     * 检查是否已关注
     */
    boolean isAttention(String fromId, String toUserId);
}
