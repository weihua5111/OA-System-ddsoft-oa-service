package org.flowengine.community.infrastructure.community.repository;

import cn.hutool.core.bean.BeanUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.community.CommunityArticleRepository;
import org.flowengine.community.domain.model.community.aggregate.ArticleInfo;
import org.flowengine.community.domain.model.community.aggregate.ArticleReplyInfo;
import org.flowengine.community.domain.model.community.aggregate.CommunityUserInfo;
import org.flowengine.community.infrastructure.community.persistence.ArticleInfoPO;
import org.flowengine.community.infrastructure.community.mapper.ArticleInfoMapper;
import org.flowengine.community.infrastructure.community.mapper.ArticleReplyInfoMapper;
import org.flowengine.community.infrastructure.community.mapper.CommunityNoticeMapper;
import org.flowengine.community.infrastructure.community.mapper.CommunityUserInfoMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** CommunityArticleRepository 的 infrastructure 实现。 */
@Repository
@RequiredArgsConstructor
public class CommunityArticleRepositoryImpl implements CommunityArticleRepository {

    private final org.flowengine.community.infrastructure.community.mapper.ArticleInfoMapper articleMapper;
    private final org.flowengine.community.infrastructure.community.mapper.ArticleReplyInfoMapper commentMapper;
    private final org.flowengine.community.infrastructure.community.mapper.CommunityNoticeMapper noticeMapper;
    private final org.flowengine.community.infrastructure.community.mapper.CommunityUserInfoMapper userInfoMapper;

    @Override
    public List<Map<String, Object>> selectArticleList(String keyword, String columnId, String classId, String userId, String auditStatus, String topFlag, String eliteFlag, int offset, int limit) {
        return articleMapper.selectArticleList(keyword, columnId, classId, userId, auditStatus, topFlag, eliteFlag, offset, limit);
    }

    @Override
    public int selectArticleListCount(String keyword, String columnId, String classId, String userId, String auditStatus, String topFlag, String eliteFlag) {
        return articleMapper.selectArticleListCount(keyword, columnId, classId, userId, auditStatus, topFlag, eliteFlag);
    }

    @Override
    public List<Map<String, Object>> selectByUserId(String userId, int offset, int limit) {
        return articleMapper.selectByUserId(userId, offset, limit);
    }

    @Override
    public int selectCountByUserId(String userId) {
        return articleMapper.selectCountByUserId(userId);
    }

    @Override
    public int incrementReadCount(Long id) {
        return articleMapper.incrementReadCount(id);
    }

    @Override
    public int incrementLikeCount(Long id) {
        return articleMapper.incrementLikeCount(id);
    }

    @Override
    public int decrementLikeCount(Long id) {
        return articleMapper.decrementLikeCount(id);
    }

    @Override
    public int incrementCommentCount(Long id, int delta) {
        return articleMapper.incrementCommentCount(id, delta);
    }

    @Override
    public int incrementShareCount(Long id) {
        return articleMapper.incrementShareCount(id);
    }

    @Override
    public int batchDeleteArticles(List<Long> ids, String userId, LocalDateTime updateTime) {
        return articleMapper.batchDeleteArticles(ids, userId, updateTime);
    }

    @Override
    public int batchUpdateAuditStatus(List<Long> ids, String auditStatus, String auditUserId, LocalDateTime auditDate) {
        return articleMapper.batchUpdateAuditStatus(ids, auditStatus, auditUserId, auditDate);
    }

    @Override
    public List<Map<String, Object>> selectCommentListByArticle(String articleId, String auditStatus, int offset, int limit) {
        return commentMapper.selectCommentListByArticle(articleId, auditStatus, offset, limit);
    }

    @Override
    public int selectCommentListCountByArticle(String articleId, String auditStatus) {
        return commentMapper.selectCommentListCountByArticle(articleId, auditStatus);
    }

    @Override
    public List<Map<String, Object>> selectReplyListByReplyId(String replyId, int offset, int limit) {
        return commentMapper.selectReplyListByReplyId(replyId, offset, limit);
    }

    @Override
    public int selectReplyListCountByReplyId(String replyId) {
        return commentMapper.selectReplyListCountByReplyId(replyId);
    }

    @Override
    public int batchUpdateAuditStatus(List<Long> ids, String auditStatus, String auditUserId) {
        return commentMapper.batchUpdateAuditStatus(ids, auditStatus, auditUserId);
    }

    @Override
    public List<Map<String, Object>> selectNoticeListByUser(String userId, String isRead, int offset, int limit) {
        return noticeMapper.selectNoticeListByUser(userId, isRead, offset, limit);
    }

    @Override
    public int selectNoticeListCountByUser(String userId, String isRead) {
        return noticeMapper.selectNoticeListCountByUser(userId, isRead);
    }

    @Override
    public int selectUnreadCountByUser(String userId) {
        return noticeMapper.selectUnreadCountByUser(userId);
    }

    @Override
    public int batchMarkAsRead(List<Long> ids) {
        return noticeMapper.batchMarkAsRead(ids);
    }

    @Override
    public CommunityUserInfo selectByUserId(String userId) {
        return BeanUtil.copyProperties(userInfoMapper.selectByUserId(userId), CommunityUserInfo.class);
    }

    @Override
    public int incrementFollowCount(String userId) {
        return userInfoMapper.incrementFollowCount(userId);
    }

    @Override
    public int decrementFollowCount(String userId) {
        return userInfoMapper.decrementFollowCount(userId);
    }

    @Override
    public int incrementFansCount(String userId) {
        return userInfoMapper.incrementFansCount(userId);
    }

    @Override
    public int decrementFansCount(String userId) {
        return userInfoMapper.decrementFansCount(userId);
    }

    @Override
    public int incrementArticleCount(String userId) {
        return userInfoMapper.incrementArticleCount(userId);
    }

    @Override
    public int incrementLikeCount(String userId) {
        return userInfoMapper.incrementLikeCount(userId);
    }

    @Override
    public int incrementCommentCount(String userId) {
        return userInfoMapper.incrementCommentCount(userId);
    }

    // ===== 实体级通用持久化能力实现 =====
    @Override
    public ArticleInfo selectArticleById(Long id) {
        return BeanUtil.copyProperties(articleMapper.selectById(id), ArticleInfo.class);
    }

    @Override
    public int insertArticle(ArticleInfo entity) {
        ArticleInfoPO po = BeanUtil.copyProperties(entity,
                org.flowengine.community.infrastructure.community.persistence.ArticleInfoPO.class);
        int rows = articleMapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateArticleById(ArticleInfo entity) {
        return articleMapper.updateById(BeanUtil.copyProperties(entity, org.flowengine.community.infrastructure.community.persistence.ArticleInfoPO.class));
    }

    @Override
    public List<Long> findOwnedArticleIds(List<Long> ids, String userId) {
        return articleMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ArticleInfoPO>()
                        .select(ArticleInfoPO::getId)
                        .in(ArticleInfoPO::getId, ids)
                        .eq(ArticleInfoPO::getUserId, userId))
        .stream().map(ArticleInfoPO::getId).toList();
    }

    @Override
    public int insertComment(ArticleReplyInfo entity) {
        return commentMapper.insert(BeanUtil.copyProperties(entity, org.flowengine.community.infrastructure.community.persistence.ArticleReplyInfoPO.class));
    }

    @Override
    public int insertUserInfo(CommunityUserInfo entity) {
        return userInfoMapper.insert(BeanUtil.copyProperties(entity, org.flowengine.community.infrastructure.community.persistence.CommunityUserInfoPO.class));
    }

    @Override
    public ArticleReplyInfo selectCommentById(Long id) {
        return BeanUtil.copyProperties(commentMapper.selectById(id), ArticleReplyInfo.class);
    }

    @Override
    public int updateCommentById(ArticleReplyInfo entity) {
        return commentMapper.updateById(BeanUtil.copyProperties(entity, org.flowengine.community.infrastructure.community.persistence.ArticleReplyInfoPO.class));
    }

}
