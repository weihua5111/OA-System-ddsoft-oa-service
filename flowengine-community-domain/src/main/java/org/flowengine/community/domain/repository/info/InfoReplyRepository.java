package org.flowengine.community.domain.repository.info;

import org.flowengine.community.domain.model.info.aggregate.InfoArticleRef;
import org.flowengine.community.domain.model.info.aggregate.InfoReply;
import org.flowengine.community.domain.model.info.aggregate.InfoReplyContent;
import org.flowengine.community.domain.model.info.aggregate.InfoReplyLike;

import java.util.List;
import java.util.Map;

/**
 * 信息回复仓储端口（domain）。
 *
 * <p>覆盖回复、正文、点赞与文章计数四类持久化操作；SQL 与参数口径保持原样。</p>
 */
public interface InfoReplyRepository {

    List<Map<String, Object>> selectReplyPage(Map<String, Object> params);

    long selectReplyPageCount(Map<String, Object> params);

    Map<String, Object> selectReplyContent(Long id, String currentUserId);

    InfoArticleRef findArticleById(Long id);

    void insertReply(InfoReply reply);

    void insertReplyContent(InfoReplyContent content);

    InfoReply findReplyById(Long id);

    List<InfoReply> findChildrenByReplyId(String replyId);

    void deleteReplyBatchIds(List<Long> ids);

    void deleteReplyById(Long id);

    void deleteReplyContentById(Long id);

    void incrementCommentCount(Long articleId, int delta);

    void updateReply(InfoReply reply);

    InfoReplyLike findReplyLike(Long replyId, String userId);

    void deleteReplyLikeById(Long id);

    void insertReplyLike(InfoReplyLike like);
}
