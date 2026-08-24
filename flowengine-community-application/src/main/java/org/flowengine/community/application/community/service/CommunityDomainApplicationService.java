package org.flowengine.community.application.community.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.model.community.aggregate.Article;
import org.flowengine.community.domain.model.community.aggregate.Comment;
import org.flowengine.community.domain.service.community.CommunityDomainService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 社区应用服务
 * <p>
 * 封装社区相关的业务用例，负责事务管理和用例编排。
 * Domain Service处理业务逻辑，Application Service处理事务边界。
 * </p>
 *
 * @author 陈伟华 Team
 */
@Service
@RequiredArgsConstructor
public class CommunityDomainApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(CommunityDomainApplicationService.class);

    private final CommunityDomainService domainService;

    // ==================== 文章业务（需要事务） ====================

    /**
     * 发布文章
     */
    @Transactional(rollbackFor = Exception.class)
    public Long publishArticle(String title, String content, String moduleId,
                               String columnId, String classId,
                               String userId, String userName, String userPhoto) {
        log.info("[CommunityDomainApplicationService] 发布文章, title={}, userId={}", title, userId);
        return domainService.publishArticle(title, content, moduleId, columnId, classId,
            userId, userName, userPhoto);
    }

    /**
     * 审核文章
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean auditArticle(Long articleId, String auditStatus, String auditorId) {
        log.info("[CommunityDomainApplicationService] 审核文章, articleId={}, auditStatus={}", articleId, auditStatus);
        return domainService.auditArticle(articleId, auditStatus, auditorId);
    }

    /**
     * 置顶/取消置顶文章
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean togglePinArticle(Long articleId, boolean pinned, String operatorId) {
        log.info("[CommunityDomainApplicationService] 设置文章置顶状态, articleId={}, pinned={}", articleId, pinned);
        return domainService.togglePinArticle(articleId, pinned, operatorId);
    }

    /**
     * 加精/取消加精文章
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean toggleEliteArticle(Long articleId, boolean elite, String operatorId) {
        log.info("[CommunityDomainApplicationService] 设置文章加精状态, articleId={}, elite={}", articleId, elite);
        return domainService.toggleEliteArticle(articleId, elite, operatorId);
    }

    /**
     * 点赞文章
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean likeArticle(Long articleId, String operatorId) {
        log.debug("[CommunityDomainApplicationService] 点赞文章, articleId={}", articleId);
        return domainService.likeArticle(articleId, operatorId);
    }

    /**
     * 取消点赞文章
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean unlikeArticle(Long articleId, String operatorId) {
        log.debug("[CommunityDomainApplicationService] 取消点赞, articleId={}", articleId);
        return domainService.unlikeArticle(articleId, operatorId);
    }

    /**
     * 分享文章
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean shareArticle(Long articleId, String operatorId) {
        log.debug("[CommunityDomainApplicationService] 分享文章, articleId={}", articleId);
        return domainService.shareArticle(articleId, operatorId);
    }

    /**
     * 删除文章
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteArticle(Long articleId, String operatorId) {
        log.info("[CommunityDomainApplicationService] 删除文章, articleId={}", articleId);
        return domainService.deleteArticle(articleId, operatorId);
    }

    /**
     * 批量删除文章
     */
    @Transactional(rollbackFor = Exception.class)
    public int batchDeleteArticles(List<Long> articleIds, String operatorId) {
        log.info("[CommunityDomainApplicationService] 批量删除文章, count={}", articleIds.size());
        return domainService.batchDeleteArticles(articleIds, operatorId);
    }

    // ==================== 评论业务（需要事务） ====================

    /**
     * 发布评论
     */
    @Transactional(rollbackFor = Exception.class)
    public Long publishComment(Long articleId, Long replyId, String userId,
                                String userName, String userPhoto) {
        log.info("[CommunityDomainApplicationService] 发布评论, articleId={}, replyId={}", articleId, replyId);
        return domainService.publishComment(articleId, replyId, userId, userName, userPhoto);
    }

    /**
     * 审核评论
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean auditComment(Long commentId, String auditStatus, String auditorId) {
        log.info("[CommunityDomainApplicationService] 审核评论, commentId={}, auditStatus={}", commentId, auditStatus);
        return domainService.auditComment(commentId, auditStatus, auditorId);
    }

    /**
     * 批量审核评论
     */
    @Transactional(rollbackFor = Exception.class)
    public int batchAuditComments(List<Long> commentIds, String auditStatus, String auditorId) {
        log.info("[CommunityDomainApplicationService] 批量审核评论, count={}", commentIds.size());
        return domainService.batchAuditComments(commentIds, auditStatus, auditorId);
    }

    // ==================== 查询方法（无需事务） ====================

    /**
     * 获取文章详情
     */
    public Article getArticleDetail(Long id) {
        return domainService.getArticleDetail(id).orElse(null);
    }

    /**
     * 获取评论列表
     */
    public List<Comment> getCommentList(Long articleId, int pageNo, int pageSize) {
        return domainService.getCommentList(articleId, pageNo, pageSize);
    }

    /**
     * 增加阅读数
     */
    public void increaseReadCount(Long articleId, int count) {
        domainService.increaseReadCount(articleId, count);
    }

    // ==================== 辅助方法（无需事务） ====================

    /**
     * 校验文章是否可以发布
     */
    public boolean validateArticleForPublish(String title, String content) {
        return domainService.validateArticleForPublish(title, content);
    }

    /**
     * 校验评论是否可以发布
     */
    public boolean validateCommentForPublish(Long articleId, String content) {
        return domainService.validateCommentForPublish(articleId, content);
    }
}
