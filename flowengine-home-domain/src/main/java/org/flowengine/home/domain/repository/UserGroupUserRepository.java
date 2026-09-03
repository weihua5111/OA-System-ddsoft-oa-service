package org.flowengine.home.domain.repository;

import org.flowengine.home.domain.model.home.view.UserGroupMemberView;

import java.util.List;

/**
 * 分组-用户关联仓储接口（领域层端口）。
 *
 * <p>{@code selectByGroupId} 返回 {@link UserGroupMemberView}，与 {@link UserFavoriteRepository} 共享 read-model 设计意图。
 */
public interface UserGroupUserRepository {

    /** 分页查询分组内的成员视图 */
    List<UserGroupMemberView> selectByGroupId(Long groupId, int offset, int limit);

    /** 统计分组有效成员数 */
    int countByGroupId(Long groupId);

    /** 幂等加入分组（已存在则 del_flag 重置） */
    boolean add(Long groupId, String userId, String createBy);

    /** 逻辑移除成员；返回是否成功 */
    boolean remove(Long groupId, String userId);
}
