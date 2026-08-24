package org.flowengine.community.domain.repository.community;

import org.flowengine.community.domain.model.community.aggregate.Article;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 文章仓储接口
 */
public interface ArticleRepository {

    Optional<Article> findById(Long id);

    /**
     * 分页查询文章列表
     */
    List<Map<String, Object>> findList(String keyword, String columnId, String classId, String userId,
                                      String auditStatus, String topFlag, String eliteFlag,
                                      int offset, int limit);

    /**
     * 统计文章列表数量
     */
    int count(String keyword, String columnId, String classId, String userId,
              String auditStatus, String topFlag, String eliteFlag);

    /**
     * 根据用户ID查询文章列表
     */
    List<Map<String, Object>> findByUserId(String userId, int offset, int limit);

    /**
     * 根据用户ID统计文章数量
     */
    int countByUserId(String userId);

    Article save(Article article);

    void deleteById(Long id);

    /**
     * 批量删除文章（软删除）
     */
    int batchDelete(List<Long> ids, String userId, LocalDateTime updateTime);

    /**
     * 批量更新审核状态
     */
    int batchAudit(List<Long> ids, String auditStatus, String auditUserId, LocalDateTime auditDate);

    void incrementLikeCount(Long id);

    void decrementLikeCount(Long id);

    void incrementReadCount(Long id);

    void incrementCommentCount(Long id, int count);

    void decrementCommentCount(Long id, int count);

    void incrementShareCount(Long id);
}
