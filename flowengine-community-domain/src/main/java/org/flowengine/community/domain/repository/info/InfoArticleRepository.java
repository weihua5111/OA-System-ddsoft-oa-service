package org.flowengine.community.domain.repository.info;

import org.flowengine.community.domain.model.info.aggregate.InfoArticle;
import org.flowengine.community.domain.model.info.aggregate.InfoArticleLog;
import org.flowengine.community.domain.model.info.aggregate.InfoNameRef;
import org.flowengine.community.domain.model.info.aggregate.InfoNotice;
import org.flowengine.community.domain.model.info.aggregate.InfoReply;

import java.util.List;
import java.util.Map;

/**
 * 信息文章仓储端口（domain）。
 *
 * <p>覆盖文章、操作日志、公告、级联回复与名称回查；SQL、Wrapper 条件与计数口径保持原样。</p>
 */
public interface InfoArticleRepository {

    List<Map<String, Object>> selectArticlePage(Map<String, Object> params);

    long selectArticlePageCount(Map<String, Object> params);

    InfoArticle findById(Long id);

    void insertArticle(InfoArticle article);

    void updateArticle(InfoArticle article);

    void deleteById(Long id);

    List<InfoArticle> findHotArticles(String auditStatus, int limit);

    void incrementCommentCount(Long articleId, int delta);

    void incrementShareCount(Long articleId);

    List<Map<String, Object>> countByDate();

    List<Map<String, Object>> topByLikeCount(int limit);

    List<Map<String, Object>> topByCollectCount(int limit);

    List<Map<String, Object>> countGroupByColumnId();

    List<Map<String, Object>> countGroupByClassId();

    List<Map<String, Object>> selectArticleReaders(Long articleId);

    Map<String, Object> selectPublisherInfo(String userId);

    /** 应用分类名称批量回查 */
    List<Map<String, Object>> selectNamesByIds(List<Long> ids);

    List<InfoNameRef> findColumnNamesByIds(List<Long> ids);

    List<InfoNameRef> findClassNamesByIds(List<Long> ids);

    /** 文章下全部回复（级联软删用） */
    List<InfoReply> findRepliesByArticleId(String articleId);

    void deleteReplyBatchIds(List<Long> ids);

    void deleteReplyContentBatchIds(List<Long> ids);

    List<InfoArticleLog> findLogs(Long articleId);

    void insertLog(InfoArticleLog log);

    boolean hasLiked(String articleId, String userId);

    boolean hasCollected(String articleId, String userId);

    void insertNotice(InfoNotice notice);
}
