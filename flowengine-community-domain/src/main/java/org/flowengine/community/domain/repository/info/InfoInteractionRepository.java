package org.flowengine.community.domain.repository.info;

import org.flowengine.community.domain.model.info.aggregate.InfoArticle;
import org.flowengine.community.domain.model.info.aggregate.InfoArticleCollection;
import org.flowengine.community.domain.model.info.aggregate.InfoArticleLike;
import org.flowengine.community.domain.model.info.aggregate.InfoArticleRead;
import org.flowengine.community.domain.model.info.aggregate.InfoNotice;
import org.flowengine.community.domain.model.info.aggregate.InfoNoticeRead;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 信息互动仓储端口（domain）。
 *
 * <p>语义化封装点赞/收藏/阅读/公告的持久化，Wrapper 与 PO 留在 infrastructure。</p>
 */
public interface InfoInteractionRepository {

    // 点赞
    InfoArticleLike findLike(Long articleId, String userId);
    void insertLike(InfoArticleLike like);
    void deleteLike(Long id);
    void incrementLikeCount(Long articleId);
    void decrementLikeCount(Long articleId);

    // 收藏
    InfoArticleCollection findCollection(Long articleId, String userId);
    void insertCollection(InfoArticleCollection collection);
    void deleteCollection(Long id);
    List<InfoArticleCollection> findCollections(String userId, int offset, int limit);
    long countCollections(String userId);

    // 阅读
    void insertRead(InfoArticleRead read);
    void incrementReadCount(Long articleId);

    // 文章批量读取（收藏回填）
    List<InfoArticle> findArticlesByIds(List<Long> ids);

    // 公告
    List<InfoNotice> listNotice(String currentUserId, int limit);
    InfoNotice findNoticeById(Long id);
    void insertNotice(InfoNotice notice);
    void updateNotice(InfoNotice notice);
    void deleteNotice(Long id);
    long countNoticePage(Map<String, Object> params);
    List<Map<String, Object>> selectNoticePage(Map<String, Object> params);
    long countUnreadNotice(String targetUserId);
    long countBroadcastUnread(String targetUserId);
    Map<Long, LocalDateTime> findBroadcastReads(List<Long> noticeIds, String userId);
    void insertNoticeRead(InfoNoticeRead read);

    // 角标
    List<Map<String, Object>> getColumnCounts(List<String> columnIds, String currentUserId);
    List<Map<String, Object>> getClassCounts(List<String> classIds, String currentUserId);
}
