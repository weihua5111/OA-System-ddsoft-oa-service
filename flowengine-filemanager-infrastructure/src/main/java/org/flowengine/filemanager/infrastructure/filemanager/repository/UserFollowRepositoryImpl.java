package org.flowengine.filemanager.infrastructure.filemanager.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.filemanager.domain.model.filemanager.repository.UserFollowRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeUserFollowMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeUserFollowPO;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 用户关注仓储实现。
 *
 * <p>从 application 层迁入的 Mapper/PO 访问逻辑，行为与原 {@code FeUserFollowService} 保持一致。</p>
 */
@Repository
@RequiredArgsConstructor
public class UserFollowRepositoryImpl implements UserFollowRepository {

    private final FeUserFollowMapper followMapper;

    @Override
    public boolean exists(String userId, String followType, String followId) {
        return followMapper.selectByUserAndTarget(userId, followType, followId) != null;
    }

    @Override
    public boolean isFollowing(String userId, String followType, String followId) {
        Integer count = followMapper.checkIsFollowing(userId, followType, followId);
        return count != null && count > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean add(String userId, String followType, String followId, String userName) {
        FeUserFollowPO po = new FeUserFollowPO();
        po.setUserId(userId);
        po.setFollowType(followType);
        po.setFollowId(followId);
        po.setFollowCount(0);
        po.setCreateBy(userName);
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateBy(userName);
        po.setUpdateTime(LocalDateTime.now());
        po.setDelFlag("0");
        return followMapper.insert(po) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean remove(String userId, String followType, String followId) {
        return followMapper.deleteByUserAndTarget(userId, followType, followId) > 0;
    }

    @Override
    public int countFollowing(String userId) {
        Integer count = followMapper.selectFollowingCount(userId);
        return count != null ? count : 0;
    }

    @Override
    public int countFollowers(String followId, String followType) {
        Integer count = followMapper.selectFollowersCount(followId, followType);
        return count != null ? count : 0;
    }

    @Override
    public List<Map<String, Object>> followingList(String userId, String followType, int offset, int limit) {
        return followMapper.selectFollowingList(userId, followType, offset, limit);
    }

    @Override
    public int followingListCount(String userId, String followType) {
        Integer count = followMapper.selectFollowingListCount(userId, followType);
        return count != null ? count : 0;
    }

    @Override
    public List<Map<String, Object>> followersList(String followId, String followType, int offset, int limit) {
        return followMapper.selectFollowersList(followId, followType, offset, limit);
    }

    @Override
    public int followersListCount(String followId, String followType) {
        Integer count = followMapper.selectFollowersListCount(followId, followType);
        return count != null ? count : 0;
    }
}
