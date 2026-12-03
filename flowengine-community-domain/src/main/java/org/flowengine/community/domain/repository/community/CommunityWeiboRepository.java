package org.flowengine.community.domain.repository.community;

import org.flowengine.community.domain.model.community.aggregate.CommunityWeibo;
import org.flowengine.community.domain.model.community.aggregate.WeiboUsersFollow;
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
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** CommunityWeiboRepository（domain 端口）。 */
public interface CommunityWeiboRepository {

    PageResult<CommunityWeibo> selectWeiboPublicPage(PageRequest page, String keyword, String topicId, String userId, String status);
    PageResult<CommunityWeibo> selectWeiboMyPage(PageRequest page, String userId, String keyword, String status);
    CommunityWeibo selectWeiboDetailById(Long id);
    int countByUserId(String userId);
    int incrementLikeCount(Long id);
    int decrementLikeCount(Long id);
    int incrementCommentCount(Long id);
    int incrementForwardCount(Long id);
    int incrementReadCount(Long id);
    int deleteWeibo(Long id, String userId);
    PageResult<CommunityWeibo> selectCommentPage(PageRequest page, Long weiboId, String userId);
    int countByWeiboId(Long weiboId);
    WeiboUsersFollow selectByUserIdAndFollowUserId(String userId, String followUserId);
    List<WeiboUsersFollow> selectFollowListByUserId(String userId);
    List<WeiboUsersFollow> selectFansListByUserId(String userId);
    int countFollowByUserId(String userId);
    int countFansByUserId(String userId);

    // ===== 实体级通用持久化能力（由 infrastructure 适配器实现） =====
    int insertFollow(WeiboUsersFollow entity);
    int deleteFollowById(Long id);
    int insertWeibo(CommunityWeibo entity);
}
