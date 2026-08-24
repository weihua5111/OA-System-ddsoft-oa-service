package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImAttention;

import java.util.List;
import java.util.Optional;

/**
 * IM 关注仓储接口（flowengine-im-domain）
 * 定义关注关系持久化操作，供领域服务使用
 *
 * @author 陈伟华
 */
public interface ImAttentionRepository {

    /**
     * 保存关注关系
     */
    ImAttention save(ImAttention attention);

    /**
     * 根据ID查询
     */
    Optional<ImAttention> findById(String id);

    /**
     * 查询用户的关注列表
     */
    List<ImAttention> findByFromId(String fromId);

    /**
     * 查询用户的粉丝列表
     */
    List<ImAttention> findByToUserId(String toUserId);

    /**
     * 查询双向关注关系
     */
    Optional<ImAttention> findByFromIdAndToUserId(String fromId, String toUserId);

    /**
     * 删除关注关系
     */
    void delete(String id);

    /**
     * 获取可建群的好友列表（互相关注的用户）
     */
    List<String> findMutualAttentionUserIds(String userId);

    /**
     * 检查是否已关注
     */
    boolean isAttention(String fromId, String toUserId);
}
