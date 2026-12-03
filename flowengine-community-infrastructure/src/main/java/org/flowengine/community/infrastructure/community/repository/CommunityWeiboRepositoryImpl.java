package org.flowengine.community.infrastructure.community.repository;

import cn.hutool.core.bean.BeanUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.community.CommunityWeiboRepository;
import org.flowengine.community.domain.model.community.aggregate.CommunityWeibo;
import org.flowengine.community.domain.model.community.aggregate.WeiboUsersFollow;
import org.flowengine.community.infrastructure.community.mapper.CommunityWeiboCommentMapper;
import org.flowengine.community.infrastructure.community.mapper.CommunityWeiboMapper;
import org.flowengine.community.infrastructure.community.mapper.WeiboUsersFollowMapper;
import org.flowengine.community.domain.model.community.aggregate.PageRequest;
import org.flowengine.community.domain.model.community.aggregate.PageResult;
import org.flowengine.community.domain.model.community.aggregate.PageRequest;
import org.flowengine.community.domain.model.community.aggregate.PageResult;
import org.flowengine.community.domain.model.community.aggregate.PageRequest;
import org.flowengine.community.domain.model.community.aggregate.PageResult;
import org.flowengine.community.domain.model.community.aggregate.PageRequest;
import org.flowengine.community.domain.model.community.aggregate.PageResult;
import org.flowengine.community.domain.model.community.aggregate.PageRequest;
import org.flowengine.community.domain.model.community.aggregate.PageResult;
import org.flowengine.community.domain.model.community.aggregate.PageRequest;
import org.flowengine.community.domain.model.community.aggregate.PageResult;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** CommunityWeiboRepository 的 infrastructure 实现。 */
@Repository
@RequiredArgsConstructor
public class CommunityWeiboRepositoryImpl implements CommunityWeiboRepository {

    private final org.flowengine.community.infrastructure.community.mapper.CommunityWeiboMapper weiboMapper;
    private final org.flowengine.community.infrastructure.community.mapper.CommunityWeiboCommentMapper weiboCommentMapper;
    private final org.flowengine.community.infrastructure.community.mapper.WeiboUsersFollowMapper followMapper;

    @Override
    public PageResult<CommunityWeibo> selectWeiboPublicPage(PageRequest page, String keyword, String topicId, String userId, String status) {
        return CommunityPageConverter.toPageResult(
                weiboMapper.selectWeiboPublicPage(CommunityPageConverter.toPage(page), keyword, topicId, userId, status),
                CommunityWeibo.class);
    }

    @Override
    public PageResult<CommunityWeibo> selectWeiboMyPage(PageRequest page, String userId, String keyword, String status) {
        return CommunityPageConverter.toPageResult(
                weiboMapper.selectWeiboMyPage(CommunityPageConverter.toPage(page), userId, keyword, status),
                CommunityWeibo.class);
    }

    @Override
    public CommunityWeibo selectWeiboDetailById(Long id) {
        return BeanUtil.copyProperties(weiboMapper.selectWeiboDetailById(id), CommunityWeibo.class);
    }

    @Override
    public int countByUserId(String userId) {
        return weiboMapper.countByUserId(userId);
    }

    @Override
    public int incrementLikeCount(Long id) {
        return weiboMapper.incrementLikeCount(id);
    }

    @Override
    public int decrementLikeCount(Long id) {
        return weiboMapper.decrementLikeCount(id);
    }

    @Override
    public int incrementCommentCount(Long id) {
        return weiboMapper.incrementCommentCount(id);
    }

    @Override
    public int incrementForwardCount(Long id) {
        return weiboMapper.incrementForwardCount(id);
    }

    @Override
    public int incrementReadCount(Long id) {
        return weiboMapper.incrementReadCount(id);
    }

    @Override
    public int deleteWeibo(Long id, String userId) {
        return weiboMapper.deleteWeibo(id, userId);
    }

    @Override
    public PageResult<CommunityWeibo> selectCommentPage(PageRequest page, Long weiboId, String userId) {
        return CommunityPageConverter.toPageResult(
                weiboCommentMapper.selectCommentPage(CommunityPageConverter.toPage(page), weiboId, userId),
                CommunityWeibo.class);
    }

    @Override
    public int countByWeiboId(Long weiboId) {
        return weiboCommentMapper.countByWeiboId(weiboId);
    }

    @Override
    public WeiboUsersFollow selectByUserIdAndFollowUserId(String userId, String followUserId) {
        return BeanUtil.copyProperties(followMapper.selectByUserIdAndFollowUserId(userId, followUserId), WeiboUsersFollow.class);
    }

    @Override
    public List<WeiboUsersFollow> selectFollowListByUserId(String userId) {
        return followMapper.selectFollowListByUserId(userId).stream().map(x -> BeanUtil.copyProperties(x, WeiboUsersFollow.class)).toList();
    }

    @Override
    public List<WeiboUsersFollow> selectFansListByUserId(String userId) {
        return followMapper.selectFansListByUserId(userId).stream().map(x -> BeanUtil.copyProperties(x, WeiboUsersFollow.class)).toList();
    }

    @Override
    public int countFollowByUserId(String userId) {
        return followMapper.countFollowByUserId(userId);
    }

    @Override
    public int countFansByUserId(String userId) {
        return followMapper.countFansByUserId(userId);
    }

    // ===== 实体级通用持久化能力实现 =====
    @Override
    public int insertFollow(WeiboUsersFollow entity) {
        return followMapper.insert(BeanUtil.copyProperties(entity, org.flowengine.community.infrastructure.community.persistence.WeiboUsersFollowPO.class));
    }

    @Override
    public int deleteFollowById(Long id) {
        return followMapper.deleteById(id);
    }

    @Override
    public int insertWeibo(CommunityWeibo entity) {
        return weiboMapper.insert(BeanUtil.copyProperties(entity, org.flowengine.community.infrastructure.community.persistence.CommunityWeiboPO.class));
    }

}
