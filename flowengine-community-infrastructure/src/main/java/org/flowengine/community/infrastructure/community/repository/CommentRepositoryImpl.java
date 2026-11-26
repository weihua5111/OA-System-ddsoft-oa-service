package org.flowengine.community.infrastructure.community.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.model.community.value.CommentType;
import org.flowengine.community.domain.repository.community.CommentRepository;
import org.flowengine.community.domain.model.community.aggregate.Comment;
import org.flowengine.community.infrastructure.community.mapper.ArticleReplyInfoMapper;
import org.flowengine.community.infrastructure.community.persistence.ArticleReplyInfoPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 评论仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository("communityCommentRepositoryImpl")
@RequiredArgsConstructor
public class CommentRepositoryImpl implements CommentRepository {

    private final ArticleReplyInfoMapper articleReplyInfoMapper;

    @Override
    public Optional<Comment> findById(Long id) {
        ArticleReplyInfoPO po = articleReplyInfoMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<Map<String, Object>> findByArticleId(String articleId, String auditStatus, int offset, int limit) {
        return articleReplyInfoMapper.selectCommentListByArticle(articleId, auditStatus, offset, limit);
    }

    @Override
    public int countByArticleId(String articleId, String auditStatus) {
        return articleReplyInfoMapper.selectCommentListCountByArticle(articleId, auditStatus);
    }

    @Override
    public List<Map<String, Object>> findReplyList(String replyId, int offset, int limit) {
        return articleReplyInfoMapper.selectReplyListByReplyId(replyId, offset, limit);
    }

    @Override
    public int countReply(String replyId) {
        return articleReplyInfoMapper.selectReplyListCountByReplyId(replyId);
    }

    @Override
    public List<Comment> findTopLevelByArticleId(Long articleId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> list = articleReplyInfoMapper.selectCommentListByArticle(
                String.valueOf(articleId), "1", offset, pageSize);
        return list.stream().map(this::mapToDomain).toList();
    }

    @Override
    public Comment save(Comment comment) {
        ArticleReplyInfoPO po = toPO(comment);
        if (comment.getId() == null) {
            articleReplyInfoMapper.insert(po);
        } else {
            articleReplyInfoMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public void deleteById(Long id) {
        articleReplyInfoMapper.deleteById(id);
    }

    @Override
    public int batchAudit(List<Long> ids, String auditStatus, String auditorId) {
        return articleReplyInfoMapper.batchUpdateAuditStatus(ids, auditStatus, auditorId);
    }

    private Comment toDomain(ArticleReplyInfoPO po) {
        if (po == null) return null;
        Comment comment = new Comment();
        comment.setId(po.getId());
        comment.setArticleId(po.getArticleId() != null ? Long.valueOf(po.getArticleId()) : null);
        comment.setReplyId(po.getReplyId() != null ? Long.valueOf(po.getReplyId()) : null);
        comment.setUserId(po.getUserId());
        comment.setUserName(po.getUserName());
        comment.setUserPhoto(po.getUserPhoto());
        comment.setAuditStatus(po.getAuditStatus());
        comment.setAuditorId(po.getAuditUserId());
        comment.setAuditTime(po.getAuditDate());
        comment.setCreateBy(po.getCreateBy());
        comment.setCreateTime(po.getCreateTime());
        comment.setUpdateBy(po.getUpdateBy());
        comment.setUpdateTime(po.getUpdateTime());
        comment.setDelFlag(po.getDelFlag());
        comment.setType(po.getReplyId() == null ? CommentType.TOP_LEVEL : CommentType.REPLY);
        return comment;
    }

    private ArticleReplyInfoPO toPO(Comment comment) {
        if (comment == null) return null;
        ArticleReplyInfoPO po = new ArticleReplyInfoPO();
        po.setId(comment.getId());
        po.setArticleId(comment.getArticleId() != null ? String.valueOf(comment.getArticleId()) : null);
        po.setReplyId(comment.getReplyId() != null ? String.valueOf(comment.getReplyId()) : null);
        po.setUserId(comment.getUserId());
        po.setUserName(comment.getUserName());
        po.setUserPhoto(comment.getUserPhoto());
        po.setAuditStatus(comment.getAuditStatus());
        po.setAuditUserId(comment.getAuditorId());
        po.setAuditDate(comment.getAuditTime());
        po.setCreateBy(comment.getCreateBy());
        po.setCreateTime(comment.getCreateTime());
        po.setUpdateBy(comment.getUpdateBy());
        po.setUpdateTime(comment.getUpdateTime());
        po.setDelFlag(comment.getDelFlag());
        return po;
    }

    private Comment mapToDomain(Map<String, Object> map) {
        if (map == null) return null;
        Comment comment = new Comment();
        Object idVal = map.get("id");
        comment.setId(idVal != null ? Long.valueOf(String.valueOf(idVal)) : null);
        Object articleIdVal = map.get("articleId");
        comment.setArticleId(articleIdVal != null ? Long.valueOf(String.valueOf(articleIdVal)) : null);
        Object replyIdVal = map.get("replyId");
        if (replyIdVal != null && !"null".equals(String.valueOf(replyIdVal))) {
            comment.setReplyId(Long.valueOf(String.valueOf(replyIdVal)));
        }
        comment.setUserId(String.valueOf(map.get("userId")));
        comment.setUserName(String.valueOf(map.getOrDefault("userName", "")));
        comment.setUserPhoto(String.valueOf(map.getOrDefault("userPhoto", "")));
        comment.setAuditStatus(String.valueOf(map.getOrDefault("auditStatus", "0")));
        comment.setType(map.get("replyId") == null ? CommentType.TOP_LEVEL : CommentType.REPLY);
        Object contentVal = map.get("content");
        if (contentVal != null) {
            comment.setContent(String.valueOf(contentVal));
        }
        return comment;
    }
}