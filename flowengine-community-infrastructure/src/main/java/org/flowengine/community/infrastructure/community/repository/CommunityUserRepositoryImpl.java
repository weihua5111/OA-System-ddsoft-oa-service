package org.flowengine.community.infrastructure.community.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.community.CommunityUserRepository;
import org.flowengine.community.domain.model.community.aggregate.CommunityUser;
import org.flowengine.community.infrastructure.community.mapper.CommunityUserInfoMapper;
import org.flowengine.community.infrastructure.community.persistence.CommunityUserInfoPO;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * 社区用户仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class CommunityUserRepositoryImpl implements CommunityUserRepository {

    private final CommunityUserInfoMapper communityUserInfoMapper;

    @Override
    public Optional<CommunityUser> findById(Long id) {
        CommunityUserInfoPO po = communityUserInfoMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public Optional<CommunityUser> findByUserId(String userId) {
        CommunityUserInfoPO po = communityUserInfoMapper.selectByUserId(userId);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public CommunityUser save(CommunityUser userInfo) {
        CommunityUserInfoPO po = toPO(userInfo);
        if (userInfo.getId() == null) {
            communityUserInfoMapper.insert(po);
        } else {
            communityUserInfoMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public int deleteById(Long id) {
        return communityUserInfoMapper.deleteById(id);
    }

    @Override
    public int incrementFollowCount(String userId) {
        return communityUserInfoMapper.incrementFollowCount(userId);
    }

    @Override
    public int decrementFollowCount(String userId) {
        return communityUserInfoMapper.decrementFollowCount(userId);
    }

    @Override
    public int incrementFansCount(String userId) {
        return communityUserInfoMapper.incrementFansCount(userId);
    }

    @Override
    public int decrementFansCount(String userId) {
        return communityUserInfoMapper.decrementFansCount(userId);
    }

    @Override
    public int incrementArticleCount(String userId) {
        return communityUserInfoMapper.incrementArticleCount(userId);
    }

    @Override
    public int incrementLikeCount(String userId) {
        return communityUserInfoMapper.incrementLikeCount(userId);
    }

    @Override
    public int incrementCommentCount(String userId) {
        return communityUserInfoMapper.incrementCommentCount(userId);
    }

    private CommunityUser toDomain(CommunityUserInfoPO po) {
        if (po == null) return null;
        CommunityUser user = new CommunityUser();
        user.setId(po.getId());
        user.setUserId(po.getUserId());
        user.setUserName(po.getUserName());
        user.setUserPhoto(po.getUserPhoto());
        user.setFollowCount(po.getFollowCount());
        user.setFansCount(po.getFansCount());
        user.setArticleCount(po.getArticleCount());
        user.setLikeCount(po.getLikeCount());
        user.setCommentCount(po.getCommentCount());
        user.setCreateTime(po.getCreateTime());
        user.setTenantCode(po.getTenantCode());
        return user;
    }

    private CommunityUserInfoPO toPO(CommunityUser user) {
        if (user == null) return null;
        CommunityUserInfoPO po = new CommunityUserInfoPO();
        po.setId(user.getId());
        po.setUserId(user.getUserId());
        po.setUserName(user.getUserName());
        po.setUserPhoto(user.getUserPhoto());
        po.setFollowCount(user.getFollowCount());
        po.setFansCount(user.getFansCount());
        po.setArticleCount(user.getArticleCount());
        po.setLikeCount(user.getLikeCount());
        po.setCommentCount(user.getCommentCount());
        po.setCreateTime(user.getCreateTime());
        po.setTenantCode(user.getTenantCode());
        return po;
    }
}