package org.flowengine.community.infrastructure.community.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.model.community.value.ArticleStatus;
import org.flowengine.community.domain.repository.community.ArticleRepository;
import org.flowengine.community.domain.model.community.aggregate.Article;
import org.flowengine.community.infrastructure.community.mapper.ArticleInfoMapper;
import org.flowengine.community.infrastructure.community.persistence.ArticleInfoPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 文章仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class ArticleRepositoryImpl implements ArticleRepository {

    private final ArticleInfoMapper articleInfoMapper;

    @Override
    public Optional<Article> findById(Long id) {
        ArticleInfoPO po = articleInfoMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<Map<String, Object>> findList(String keyword, String columnId, String classId, String userId,
                                               String auditStatus, String topFlag, String eliteFlag,
                                               int offset, int limit) {
        return articleInfoMapper.selectArticleList(keyword, columnId, classId, userId,
                auditStatus, topFlag, eliteFlag, offset, limit);
    }

    @Override
    public int count(String keyword, String columnId, String classId, String userId,
                     String auditStatus, String topFlag, String eliteFlag) {
        return articleInfoMapper.selectArticleListCount(keyword, columnId, classId, userId,
                auditStatus, topFlag, eliteFlag);
    }

    @Override
    public List<Map<String, Object>> findByUserId(String userId, int offset, int limit) {
        return articleInfoMapper.selectByUserId(userId, offset, limit);
    }

    @Override
    public int countByUserId(String userId) {
        return articleInfoMapper.selectCountByUserId(userId);
    }

    @Override
    public Article save(Article article) {
        ArticleInfoPO po = toPO(article);
        if (article.getId() == null) {
            articleInfoMapper.insert(po);
        } else {
            articleInfoMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public void deleteById(Long id) {
        articleInfoMapper.deleteById(id);
    }

    @Override
    public int batchDelete(List<Long> ids, String userId, LocalDateTime updateTime) {
        return articleInfoMapper.batchDeleteArticles(ids, userId, updateTime);
    }

    @Override
    public int batchAudit(List<Long> ids, String auditStatus, String auditUserId, LocalDateTime auditDate) {
        return articleInfoMapper.batchUpdateAuditStatus(ids, auditStatus, auditUserId, auditDate);
    }

    @Override
    public void incrementLikeCount(Long id) {
        articleInfoMapper.incrementLikeCount(id);
    }

    @Override
    public void decrementLikeCount(Long id) {
        articleInfoMapper.decrementLikeCount(id);
    }

    @Override
    public void incrementReadCount(Long id) {
        articleInfoMapper.incrementReadCount(id);
    }

    @Override
    public void incrementCommentCount(Long id, int count) {
        articleInfoMapper.incrementCommentCount(id, count);
    }

    @Override
    public void decrementCommentCount(Long id, int count) {
        articleInfoMapper.incrementCommentCount(id, -count);
    }

    @Override
    public void incrementShareCount(Long id) {
        articleInfoMapper.incrementShareCount(id);
    }

    private Article toDomain(ArticleInfoPO po) {
        if (po == null) return null;
        Article article = new Article();
        article.setId(po.getId());
        article.setTitle(po.getArticleTitle());
        article.setContent(po.getArticleContent());
        article.setModuleId(po.getModuleId());
        article.setColumnId(po.getColumnId());
        article.setClassId(po.getClassId());
        article.setUserId(po.getUserId());
        article.setUserName(po.getUserName());
        article.setUserPhoto(po.getUserPhoto());
        article.setViewCount(po.getReadCount());
        article.setLikeCount(po.getLikeCount());
        article.setCommentCount(po.getCommentCount());
        article.setShareCount(po.getShareCount());
        article.setPinned("1".equals(po.getTopFlag()));
        article.setElite("1".equals(po.getEliteFlag()));
        article.setStatus(mapToStatus(po.getAuditStatus()));
        article.setCreateBy(po.getCreateBy());
        article.setCreateTime(po.getCreateTime());
        article.setUpdateBy(po.getUpdateBy());
        article.setUpdateTime(po.getUpdateTime());
        article.setDelFlag(po.getDelFlag());
        return article;
    }

    private ArticleInfoPO toPO(Article article) {
        if (article == null) return null;
        ArticleInfoPO po = new ArticleInfoPO();
        po.setId(article.getId());
        po.setArticleTitle(article.getTitle());
        po.setArticleContent(article.getContent());
        po.setModuleId(article.getModuleId());
        po.setColumnId(article.getColumnId());
        po.setClassId(article.getClassId());
        po.setUserId(article.getUserId());
        po.setUserName(article.getUserName());
        po.setUserPhoto(article.getUserPhoto());
        po.setReadCount(article.getViewCount());
        po.setLikeCount(article.getLikeCount());
        po.setCommentCount(article.getCommentCount());
        po.setShareCount(article.getShareCount());
        po.setTopFlag(Boolean.TRUE.equals(article.getPinned()) ? "1" : "0");
        po.setEliteFlag(Boolean.TRUE.equals(article.getElite()) ? "1" : "0");
        po.setAuditStatus(mapToAuditStatus(article.getStatus()));
        po.setCreateBy(article.getCreateBy());
        po.setCreateTime(article.getCreateTime());
        po.setUpdateBy(article.getUpdateBy());
        po.setUpdateTime(article.getUpdateTime());
        po.setDelFlag(article.getDelFlag());
        return po;
    }

    private ArticleStatus mapToStatus(String auditStatus) {
        if (auditStatus == null) return ArticleStatus.PENDING;
        return switch (auditStatus) {
            case "1" -> ArticleStatus.APPROVED;
            case "2" -> ArticleStatus.REJECTED;
            default -> ArticleStatus.PENDING;
        };
    }

    private String mapToAuditStatus(ArticleStatus status) {
        if (status == null) return "0";
        return switch (status) {
            case APPROVED -> "1";
            case REJECTED -> "2";
            default -> "0";
        };
    }
}