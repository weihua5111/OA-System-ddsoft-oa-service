package org.flowengine.community.domain.repository.community;

import org.flowengine.community.domain.model.community.aggregate.ArticleInfo;
import org.flowengine.community.domain.model.community.aggregate.ArticleReplyInfo;
import org.flowengine.community.domain.model.community.aggregate.CommunityUserInfo;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** CommunityArticleRepository（domain 端口）。 */
public interface CommunityArticleRepository {

    List<Map<String, Object>> selectArticleList(String keyword, String columnId, String classId, String userId, String auditStatus, String topFlag, String eliteFlag, int offset, int limit);
    int selectArticleListCount(String keyword, String columnId, String classId, String userId, String auditStatus, String topFlag, String eliteFlag);
    List<Map<String, Object>> selectByUserId(String userId, int offset, int limit);
    int selectCountByUserId(String userId);
    int incrementReadCount(Long id);
    int incrementLikeCount(Long id);
    int decrementLikeCount(Long id);
    int incrementCommentCount(Long id, int delta);
    int incrementShareCount(Long id);
    int batchDeleteArticles(List<Long> ids, String userId, LocalDateTime updateTime);
    int batchUpdateAuditStatus(List<Long> ids, String auditStatus, String auditUserId, LocalDateTime auditDate);
    List<Map<String, Object>> selectCommentListByArticle(String articleId, String auditStatus, int offset, int limit);
    int selectCommentListCountByArticle(String articleId, String auditStatus);
    List<Map<String, Object>> selectReplyListByReplyId(String replyId, int offset, int limit);
    int selectReplyListCountByReplyId(String replyId);
    int batchUpdateAuditStatus(List<Long> ids, String auditStatus, String auditUserId);
    List<Map<String, Object>> selectNoticeListByUser(String userId, String isRead, int offset, int limit);
    int selectNoticeListCountByUser(String userId, String isRead);
    int selectUnreadCountByUser(String userId);
    int batchMarkAsRead(List<Long> ids);
    CommunityUserInfo selectByUserId(String userId);
    int incrementFollowCount(String userId);
    int decrementFollowCount(String userId);
    int incrementFansCount(String userId);
    int decrementFansCount(String userId);
    int incrementArticleCount(String userId);
    int incrementLikeCount(String userId);
    int incrementCommentCount(String userId);

    // ===== 实体级通用持久化能力（由 infrastructure 适配器实现） =====
    ArticleInfo selectArticleById(Long id);
    int insertArticle(ArticleInfo entity);
    int updateArticleById(ArticleInfo entity);
    List<Long> findOwnedArticleIds(List<Long> ids, String userId);
    int insertComment(ArticleReplyInfo entity);
    int insertUserInfo(CommunityUserInfo entity);
    ArticleReplyInfo selectCommentById(Long id);
    int updateCommentById(ArticleReplyInfo entity);
}
