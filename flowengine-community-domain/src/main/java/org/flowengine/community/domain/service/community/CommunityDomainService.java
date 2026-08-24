package org.flowengine.community.domain.service.community;

import org.flowengine.community.domain.model.community.aggregate.Article;
import org.flowengine.community.domain.model.community.aggregate.Comment;
import org.flowengine.community.domain.repository.community.ArticleRepository;
import org.flowengine.community.domain.repository.community.CommentRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 社区领域服务
 * <p>
 * 处理跨多个聚合根的业务逻辑，协调文章和评论之间的交互。
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
public class CommunityDomainService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(CommunityDomainService.class);

    private final ArticleRepository articleRepository;
    private final CommentRepository commentRepository;

    @org.springframework.beans.factory.annotation.Autowired
    public CommunityDomainService(ArticleRepository articleRepository, CommentRepository commentRepository) {
        this.articleRepository = articleRepository;
        this.commentRepository = commentRepository;
    }

    // ==================== 文章业务 ====================

    /**
     * 发布文章
     * <p>
     * 创建新文章并进行初始状态设置。
     * </p>
     *
     * @param title 文章标题
     * @param content 文章内容
     * @param moduleId 模块ID
     * @param columnId 栏目ID
     * @param classId 分类ID
     * @param userId 用户ID
     * @param userName 用户名
     * @param userPhoto 用户头像
     * @return 发布后的文章ID
     */
    public Long publishArticle(String title, String content, String moduleId,
                              String columnId, String classId,
                              String userId, String userName, String userPhoto) {
        log.info("[CommunityDomainService] 发布文章, title={}, userId={}", title, userId);

        Article article = Article.create(title, content, moduleId, columnId, classId,
                userId, userName, userPhoto);

        Article saved = articleRepository.save(article);
        log.info("[CommunityDomainService] 文章发布成功, id={}", saved.getId());

        return saved.getId();
    }

    /**
     * 获取文章详情
     *
     * @param id 文章ID
     * @return 文章聚合根
     */
    public Optional<Article> getArticleDetail(Long id) {
        log.debug("[CommunityDomainService] 获取文章详情, id={}", id);
        return articleRepository.findById(id);
    }

    /**
     * 审核文章
     *
     * @param articleId 文章ID
     * @param auditStatus 审核状态
     * @param auditorId 审核人ID
     * @return 是否成功
     */
    public boolean auditArticle(Long articleId, String auditStatus, String auditorId) {
        log.info("[CommunityDomainService] 审核文章, articleId={}, auditStatus={}, auditorId={}",
                articleId, auditStatus, auditorId);

        Optional<Article> optionalArticle = articleRepository.findById(articleId);
        if (optionalArticle.isEmpty()) {
            log.warn("[CommunityDomainService] 文章不存在, articleId={}", articleId);
            return false;
        }

        Article article = optionalArticle.get();
        if ("1".equals(auditStatus)) {
            article.approve(auditorId);
        } else if ("2".equals(auditStatus)) {
            article.reject(auditorId);
        } else {
            log.warn("[CommunityDomainService] 无效的审核状态, auditStatus={}", auditStatus);
            return false;
        }

        articleRepository.save(article);
        log.info("[CommunityDomainService] 文章审核成功, articleId={}", articleId);
        return true;
    }

    /**
     * 置顶/取消置顶文章
     *
     * @param articleId 文章ID
     * @param pinned 是否置顶
     * @param operatorId 操作人ID
     * @return 是否成功
     */
    public boolean togglePinArticle(Long articleId, boolean pinned, String operatorId) {
        log.info("[CommunityDomainService] 设置文章置顶状态, articleId={}, pinned={}, operatorId={}",
                articleId, pinned, operatorId);

        Optional<Article> optionalArticle = articleRepository.findById(articleId);
        if (optionalArticle.isEmpty()) {
            return false;
        }

        Article article = optionalArticle.get();
        if (pinned) {
            article.pin(operatorId);
        } else {
            article.unpin(operatorId);
        }

        articleRepository.save(article);
        return true;
    }

    /**
     * 加精/取消加精文章
     *
     * @param articleId 文章ID
     * @param elite 是否加精
     * @param operatorId 操作人ID
     * @return 是否成功
     */
    public boolean toggleEliteArticle(Long articleId, boolean elite, String operatorId) {
        log.info("[CommunityDomainService] 设置文章加精状态, articleId={}, elite={}, operatorId={}",
                articleId, elite, operatorId);

        Optional<Article> optionalArticle = articleRepository.findById(articleId);
        if (optionalArticle.isEmpty()) {
            return false;
        }

        Article article = optionalArticle.get();
        if (elite) {
            article.markElite(operatorId);
        } else {
            article.unmarkElite(operatorId);
        }

        articleRepository.save(article);
        return true;
    }

    /**
     * 点赞文章
     *
     * @param articleId 文章ID
     * @param operatorId 操作人ID
     * @return 是否成功
     */
    public boolean likeArticle(Long articleId, String operatorId) {
        log.debug("[CommunityDomainService] 点赞文章, articleId={}, operatorId={}", articleId, operatorId);

        Optional<Article> optionalArticle = articleRepository.findById(articleId);
        if (optionalArticle.isEmpty()) {
            log.warn("[CommunityDomainService] 文章不存在, articleId={}", articleId);
            return false;
        }

        Article article = optionalArticle.get();
        article.like(operatorId);
        articleRepository.save(article);

        articleRepository.incrementLikeCount(articleId);
        return true;
    }

    /**
     * 取消点赞文章
     *
     * @param articleId 文章ID
     * @param operatorId 操作人ID
     * @return 是否成功
     */
    public boolean unlikeArticle(Long articleId, String operatorId) {
        log.debug("[CommunityDomainService] 取消点赞, articleId={}, operatorId={}", articleId, operatorId);

        Optional<Article> optionalArticle = articleRepository.findById(articleId);
        if (optionalArticle.isEmpty()) {
            return false;
        }

        Article article = optionalArticle.get();
        article.unlike(operatorId);
        articleRepository.save(article);

        articleRepository.decrementLikeCount(articleId);
        return true;
    }

    /**
     * 增加阅读数
     *
     * @param articleId 文章ID
     * @param count 增加数量
     */
    public void increaseReadCount(Long articleId, int count) {
        articleRepository.incrementReadCount(articleId);
    }

    /**
     * 分享文章
     *
     * @param articleId 文章ID
     * @param operatorId 操作人ID
     * @return 是否成功
     */
    public boolean shareArticle(Long articleId, String operatorId) {
        log.debug("[CommunityDomainService] 分享文章, articleId={}, operatorId={}", articleId, operatorId);

        Optional<Article> optionalArticle = articleRepository.findById(articleId);
        if (optionalArticle.isEmpty()) {
            return false;
        }

        Article article = optionalArticle.get();
        article.share(operatorId);
        articleRepository.save(article);

        articleRepository.incrementShareCount(articleId);
        return true;
    }

    /**
     * 删除文章
     *
     * @param articleId 文章ID
     * @param operatorId 操作人ID
     * @return 是否成功
     */
    public boolean deleteArticle(Long articleId, String operatorId) {
        log.info("[CommunityDomainService] 删除文章, articleId={}, operatorId={}", articleId, operatorId);

        Optional<Article> optionalArticle = articleRepository.findById(articleId);
        if (optionalArticle.isEmpty()) {
            return false;
        }

        Article article = optionalArticle.get();
        if (!article.canDelete(operatorId)) {
            log.warn("[CommunityDomainService] 无权删除文章, articleId={}, operatorId={}", articleId, operatorId);
            return false;
        }

        articleRepository.deleteById(articleId);
        log.info("[CommunityDomainService] 文章删除成功, articleId={}", articleId);
        return true;
    }

    /**
     * 批量删除文章
     *
     * @param articleIds 文章ID列表
     * @param operatorId 操作人ID
     * @return 删除数量
     */
    public int batchDeleteArticles(List<Long> articleIds, String operatorId) {
        log.info("[CommunityDomainService] 批量删除文章, count={}, operatorId={}", articleIds.size(), operatorId);
        return articleRepository.batchDelete(articleIds, operatorId, LocalDateTime.now());
    }

    // ==================== 评论业务 ====================

    /**
     * 发布评论
     *
     * @param articleId 文章ID
     * @param replyId 回复ID（顶级评论为空）
     * @param userId 用户ID
     * @param userName 用户名
     * @param userPhoto 用户头像
     * @return 评论ID
     */
    public Long publishComment(Long articleId, Long replyId, String userId,
                              String userName, String userPhoto) {
        log.info("[CommunityDomainService] 发布评论, articleId={}, replyId={}, userId={}",
                articleId, replyId, userId);

        Optional<Article> optionalArticle = articleRepository.findById(articleId);
        if (optionalArticle.isEmpty()) {
            log.warn("[CommunityDomainService] 文章不存在, articleId={}", articleId);
            throw new IllegalArgumentException("文章不存在");
        }

        Comment comment;
        if (replyId != null) {
            Optional<Comment> optionalReply = commentRepository.findById(replyId);
            if (optionalReply.isEmpty()) {
                throw new IllegalArgumentException("被回复的评论不存在");
            }
            comment = Comment.createReply(articleId, replyId, userId, userName, userPhoto);
        } else {
            comment = Comment.createTopLevel(articleId, userId, userName, userPhoto);
        }

        Comment saved = commentRepository.save(comment);

        articleRepository.incrementCommentCount(articleId, 1);

        log.info("[CommunityDomainService] 评论发布成功, id={}", saved.getId());
        return saved.getId();
    }

    /**
     * 获取评论列表
     *
     * @param articleId 文章ID
     * @param pageNo 页码
     * @param pageSize 每页大小
     * @return 评论列表
     */
    public List<Comment> getCommentList(Long articleId, int pageNo, int pageSize) {
        log.debug("[CommunityDomainService] 获取评论列表, articleId={}, pageNo={}, pageSize={}",
                articleId, pageNo, pageSize);
        return commentRepository.findTopLevelByArticleId(articleId, pageNo, pageSize);
    }

    /**
     * 审核评论
     *
     * @param commentId 评论ID
     * @param auditStatus 审核状态
     * @param auditorId 审核人ID
     * @return 是否成功
     */
    public boolean auditComment(Long commentId, String auditStatus, String auditorId) {
        log.info("[CommunityDomainService] 审核评论, commentId={}, auditStatus={}, auditorId={}",
                commentId, auditStatus, auditorId);

        Optional<Comment> optionalComment = commentRepository.findById(commentId);
        if (optionalComment.isEmpty()) {
            return false;
        }

        Comment comment = optionalComment.get();
        if ("1".equals(auditStatus)) {
            comment.approve(auditorId);
        } else if ("2".equals(auditStatus)) {
            comment.reject(auditorId);
        } else {
            return false;
        }

        commentRepository.save(comment);
        return true;
    }

    /**
     * 批量审核评论
     *
     * @param commentIds 评论ID列表
     * @param auditStatus 审核状态
     * @param auditorId 审核人ID
     * @return 审核数量
     */
    public int batchAuditComments(List<Long> commentIds, String auditStatus, String auditorId) {
        log.info("[CommunityDomainService] 批量审核评论, count={}, auditStatus={}, auditorId={}",
                commentIds.size(), auditStatus, auditorId);
        return commentRepository.batchAudit(commentIds, auditStatus, auditorId);
    }

    // ==================== 辅助方法 ====================

    /**
     * 校验文章是否可以发布
     *
     * @param title 标题
     * @param content 内容
     * @return 校验结果
     */
    public boolean validateArticleForPublish(String title, String content) {
        if (title == null || title.trim().isEmpty()) {
            log.warn("[CommunityDomainService] 文章标题为空");
            return false;
        }
        if (title.length() > 200) {
            log.warn("[CommunityDomainService] 文章标题过长: {}", title.length());
            return false;
        }
        if (content == null || content.trim().isEmpty()) {
            log.warn("[CommunityDomainService] 文章内容为空");
            return false;
        }
        return true;
    }

    /**
     * 校验评论是否可以发布
     *
     * @param articleId 文章ID
     * @param content 内容
     * @return 校验结果
     */
    public boolean validateCommentForPublish(Long articleId, String content) {
        if (articleId == null) {
            log.warn("[CommunityDomainService] 文章ID为空");
            return false;
        }
        if (content == null || content.trim().isEmpty()) {
            log.warn("[CommunityDomainService] 评论内容为空");
            return false;
        }
        if (content.length() > 2000) {
            log.warn("[CommunityDomainService] 评论内容过长: {}", content.length());
            return false;
        }
        return true;
    }
}
