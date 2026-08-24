package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImGroupMember;

import java.util.List;
import java.util.Optional;

/**
 * IM 群组成员仓储接口（flowengine-im-domain）
 * 定义群组成员持久化操作，供领域服务使用
 *
 * @author 陈伟华
 */
public interface ImGroupMemberRepository {

    /**
     * 根据ID查询成员
     */
    Optional<ImGroupMember> findById(String id);

    /**
     * 根据群组ID查询成员列表
     */
    List<ImGroupMember> findByGroupId(String groupId);

    /**
     * 根据群组ID查询成员ID列表
     */
    List<String> findMemberIdsByGroupId(String groupId);

    /**
     * 根据群组ID和用户ID查询成员
     */
    Optional<ImGroupMember> findByGroupIdAndUserId(String groupId, String userId);

    /**
     * 根据用户ID查询加入的群组列表
     */
    List<ImGroupMember> findByUserId(String userId);

    /**
     * 检查用户是否在群组中
     */
    boolean existsInGroup(String groupId, String userId);

    /**
     * 获取群组成员数量
     */
    int countByGroupId(String groupId);

    /**
     * 保存成员
     */
    ImGroupMember save(ImGroupMember member);

    /**
     * 更新成员
     */
    ImGroupMember update(ImGroupMember member);

    /**
     * 删除成员
     */
    void deleteById(String id);

    /**
     * 退出群组（软删除）
     */
    void quitGroup(String groupId, String userId);

    /**
     * 更新禁言状态
     */
    void updateMuteStatus(String groupId, String userId, java.time.LocalDateTime muteEndTime);
}