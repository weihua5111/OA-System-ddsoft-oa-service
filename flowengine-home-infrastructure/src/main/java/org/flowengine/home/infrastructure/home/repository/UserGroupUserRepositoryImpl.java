package org.flowengine.home.infrastructure.home.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.home.domain.model.home.view.UserGroupMemberView;
import org.flowengine.home.domain.repository.UserGroupUserRepository;
import org.flowengine.home.infrastructure.home.mapper.FeUserGroupUserMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 分组-用户关联仓储实现（基础设施层）。
 */
@Repository
@RequiredArgsConstructor
public class UserGroupUserRepositoryImpl implements UserGroupUserRepository {

    private final FeUserGroupUserMapper mapper;

    @Override
    public List<UserGroupMemberView> selectByGroupId(Long groupId, int offset, int limit) {
        return mapper.selectUsersByGroupId(groupId, offset, limit);
    }

    @Override
    public int countByGroupId(Long groupId) {
        return mapper.countByGroupId(groupId);
    }

    @Override
    public boolean add(Long groupId, String userId, String createBy) {
        return mapper.insertGroupUser(groupId, userId, createBy) >= 0;
    }

    @Override
    public boolean remove(Long groupId, String userId) {
        return mapper.deleteGroupUser(groupId, userId) > 0;
    }
}
