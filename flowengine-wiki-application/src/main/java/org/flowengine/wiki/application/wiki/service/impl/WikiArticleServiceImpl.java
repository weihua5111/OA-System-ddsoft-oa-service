package org.flowengine.wiki.application.wiki.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.wiki.application.wiki.dto.WikiArticleCreateDTO;
import org.flowengine.wiki.application.wiki.dto.WikiArticleQueryDTO;
import org.flowengine.wiki.application.wiki.dto.WikiArticleUpdateDTO;
import org.flowengine.wiki.application.wiki.service.WikiArticleService;
import org.flowengine.wiki.application.wiki.service.WikiContributorService;
import org.flowengine.wiki.domain.model.wiki.entity.WikiArticle;
import org.flowengine.wiki.domain.model.wiki.entity.WikiCategory;
import org.flowengine.wiki.domain.model.wiki.entity.WikiFavorite;
import org.flowengine.wiki.domain.model.wiki.entity.WikiLike;
import org.flowengine.wiki.domain.model.wiki.entity.WikiVersion;
import org.flowengine.wiki.domain.model.wiki.repository.WikiArticleRepository;
import org.flowengine.wiki.domain.model.wiki.repository.WikiCategoryRepository;
import org.flowengine.wiki.domain.model.wiki.repository.WikiFavoriteRepository;
import org.flowengine.wiki.domain.model.wiki.repository.WikiLikeRepository;
import org.flowengine.wiki.domain.model.wiki.repository.WikiVersionRepository;
import org.flowengine.wiki.infrastructure.wiki.cache.WikiCacheService;
import org.flowengine.wiki.infrastructure.wiki.mapper.WikiArticleMapper;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 词条应用服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WikiArticleServiceImpl implements WikiArticleService {

    private final WikiArticleRepository articleRepository;
    private final WikiCategoryRepository categoryRepository;
    private final WikiVersionRepository versionRepository;
    private final WikiFavoriteRepository favoriteRepository;
    private final WikiLikeRepository likeRepository;
    private final WikiCacheService cacheService;
    private final WikiArticleMapper articleMapper;
    private final ThreadPoolTaskExecutor wikiTaskExecutor;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createArticle(WikiArticleCreateDTO dto, String userId) {
        WikiArticle article = new WikiArticle();
        article.setEntryTitle(dto.getEntryTitle());
        article.setEntryContent(dto.getEntryContent());
        article.setCategoryId(dto.getCategoryId());
        article.setUserId(Long.parseLong(userId));
        article.setVersion(1);
        article.setReadCount(0);
        article.setLikeCount(0);
        article.setFavoriteCount(0);
        article.setStatus(WikiArticle.STATUS_PUBLISHED);
        article.setAuditStatus(WikiArticle.AUDIT_APPROVED);
        article.setTopStatus("0");
        article.setEssenceStatus("0");
        article.setDelFlag("0");
        article.setCreateTime(LocalDateTime.now());
        article.setUpdateTime(LocalDateTime.now());

        if (dto.getTags() != null && !dto.getTags().isEmpty()) {
            article.setTagList(dto.getTags());
        }

        if (dto.getCategoryId() != null) {
            categoryRepository.findById(dto.getCategoryId()).ifPresent(category -> {
                article.setCategoryName(category.getCategoryName());
            });
            categoryRepository.incrementEntryCount(dto.getCategoryId());
        }

        WikiArticle saved = articleRepository.save(article);
        log.info("创建词条成功: id={}, title={}, userId={}", saved.getId(), dto.getEntryTitle(), userId);
        return saved.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateArticle(WikiArticleUpdateDTO dto, String userId) {
        Optional<WikiArticle> optional = articleRepository.findById(dto.getId());
        if (optional.isEmpty()) {
            log.warn("更新词条失败，词条不存在: id={}", dto.getId());
            return false;
        }

        WikiArticle article = optional.get();
        // R2-F-18：词条更新校验作者本人或管理员
        assertAuthorOrAdmin(article, userId);

        String beforeContent = article.getEntryContent();

        article.setEntryTitle(dto.getEntryTitle());
        article.setEntryContent(dto.getEntryContent());
        article.setCategoryId(dto.getCategoryId());
        article.setVersion(article.getVersion() + 1);
        article.setUpdateTime(LocalDateTime.now());

        if (dto.getTags() != null) {
            article.setTagList(dto.getTags());
        }

        if (dto.getCategoryId() != null) {
            categoryRepository.findById(dto.getCategoryId()).ifPresent(category -> {
                article.setCategoryName(category.getCategoryName());
            });
        }

        WikiVersion version = new WikiVersion();
        version.setArticleId(article.getId());
        version.setVersion(article.getVersion());
        version.setChangeContent(dto.getChangeContent());
        version.setBeforeContent(beforeContent);
        version.setAfterContent(dto.getEntryContent());
        version.setUserId(Long.parseLong(userId));
        version.setCreateTime(LocalDateTime.now());
        versionRepository.save(version);

        articleRepository.save(article);
        cacheService.evictArticle(dto.getId());
        log.info("更新词条成功: id={}, version={}", dto.getId(), article.getVersion());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteArticle(Long id, String userId) {
        Optional<WikiArticle> optional = articleRepository.findById(id);
        if (optional.isEmpty()) {
            return false;
        }

        WikiArticle article = optional.get();
        // R2-F-18：词条删除校验作者本人或管理员
        assertAuthorOrAdmin(article, userId);
        article.setStatus(WikiArticle.STATUS_DELETED);
        article.setDelFlag("1");
        article.setUpdateTime(LocalDateTime.now());
        articleRepository.save(article);

        if (article.getCategoryId() != null) {
            categoryRepository.decrementEntryCount(article.getCategoryId());
        }

        cacheService.evictArticle(id);
        log.info("删除词条成功: id={}", id);
        return true;
    }

    /**
     * R2-F-18：词条作者本人或管理员放行，否则拒绝（无已注册词条权限点，按规范用登录态比对 + isAdmin）
     */
    private void assertAuthorOrAdmin(WikiArticle article, String userId) {
        if (LoginHelper.isAdmin()) {
            return;
        }
        if (article.getUserId() != null && userId != null
                && article.getUserId().toString().equals(userId)) {
            return;
        }
        throw new ServiceException("无权操作他人词条");
    }

    @Override
    public Map<String, Object> getArticleDetail(Long id, Long userId) {
        Map<String, Object> cached = cacheService.getCachedArticle(id);
        if (cached != null) {
            return cached;
        }

        Optional<WikiArticle> optional = articleRepository.findById(id);
        if (optional.isEmpty()) {
            return Collections.emptyMap();
        }

        WikiArticle article = optional.get();
        Map<String, Object> result = convertToMap(article);

        if (userId != null) {
            result.put("liked", likeRepository.existsByUserIdAndArticleId(userId, id));
            result.put("favorited", favoriteRepository.existsByUserIdAndArticleId(userId, id));
        }

        cacheService.cacheArticle(id, result);
        return result;
    }

    @Override
    public Map<String, Object> findArticlePage(WikiArticleQueryDTO query) {
        int pageNo = query.getPageNo() != null ? query.getPageNo() : 1;
        int pageSize = query.getPageSize() != null ? query.getPageSize() : 12;

        Page<org.flowengine.wiki.infrastructure.wiki.persistence.WikiArticlePO> pageParam =
            new Page<>(pageNo, pageSize);

        IPage<org.flowengine.wiki.infrastructure.wiki.persistence.WikiArticlePO> pageResult =
            articleMapper.selectPageByCondition(
                pageParam,
                query.getKeyword(),
                query.getCategoryId(),
                WikiArticle.STATUS_PUBLISHED
            );

        List<Map<String, Object>> records = pageResult.getRecords().stream()
            .map(this::convertPOToMap)
            .collect(Collectors.toList());

        Map<String, Object> result = new HashMap<>();
        result.put("list", records);
        result.put("total", pageResult.getTotal());
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        result.put("totalPages", pageResult.getPages());

        return result;
    }

    @Override
    public List<Map<String, Object>> searchArticles(String keyword, int pageNo, int pageSize) {
        Page<org.flowengine.wiki.infrastructure.wiki.persistence.WikiArticlePO> pageParam =
            new Page<>(pageNo, pageSize);

        IPage<org.flowengine.wiki.infrastructure.wiki.persistence.WikiArticlePO> pageResult =
            articleMapper.searchByKeyword(pageParam, keyword);

        return pageResult.getRecords().stream()
            .map(this::convertPOToMap)
            .collect(Collectors.toList());
    }

    @Override
    public List<Map<String, Object>> getHotArticles(int limit) {
        List<Map<String, Object>> cached = cacheService.getHotArticles();
        if (cached != null) {
            return cached;
        }

        List<WikiArticle> articles = articleRepository.findHotArticles(limit);
        List<Map<String, Object>> result = articles.stream()
            .map(this::convertToMap)
            .collect(Collectors.toList());

        cacheService.cacheHotArticles(result);
        return result;
    }

    @Override
    public List<Map<String, Object>> getLatestArticles(int limit) {
        List<Map<String, Object>> cached = cacheService.getLatestArticles();
        if (cached != null) {
            return cached;
        }

        List<WikiArticle> articles = articleRepository.findLatestArticles(limit);
        List<Map<String, Object>> result = articles.stream()
            .map(this::convertToMap)
            .collect(Collectors.toList());

        cacheService.cacheLatestArticles(result);
        return result;
    }

    @Override
    public List<Map<String, Object>> getTopArticles() {
        List<WikiArticle> articles = articleRepository.findTopArticles();
        return articles.stream()
            .map(this::convertToMap)
            .collect(Collectors.toList());
    }

    @Override
    public List<Map<String, Object>> getEssenceArticles(int limit) {
        List<WikiArticle> articles = articleRepository.findEssenceArticles(limit);
        return articles.stream()
            .map(this::convertToMap)
            .collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean likeArticle(Long articleId, Long userId) {
        if (likeRepository.existsByUserIdAndArticleId(userId, articleId)) {
            log.info("用户已点赞: userId={}, articleId={}", userId, articleId);
            return false;
        }

        WikiLike like = new WikiLike();
        like.setArticleId(articleId);
        like.setUserId(userId);
        like.setCreateTime(LocalDateTime.now());
        likeRepository.save(like);

        articleRepository.incrementLikeCount(articleId);
        cacheService.setUserLiked(userId, articleId);
        cacheService.evictArticle(articleId);

        log.info("词条点赞成功: userId={}, articleId={}", userId, articleId);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean unlikeArticle(Long articleId, Long userId) {
        if (!likeRepository.existsByUserIdAndArticleId(userId, articleId)) {
            return false;
        }

        likeRepository.deleteByUserIdAndArticleId(userId, articleId);
        cacheService.removeUserLiked(userId, articleId);
        cacheService.evictArticle(articleId);

        log.info("取消词条点赞: userId={}, articleId={}", userId, articleId);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean favoriteArticle(Long articleId, Long userId) {
        if (favoriteRepository.existsByUserIdAndArticleId(userId, articleId)) {
            log.info("用户已收藏: userId={}, articleId={}", userId, articleId);
            return false;
        }

        Optional<WikiArticle> articleOpt = articleRepository.findById(articleId);
        if (articleOpt.isEmpty()) {
            return false;
        }

        WikiArticle article = articleOpt.get();

        WikiFavorite favorite = new WikiFavorite();
        favorite.setArticleId(articleId);
        favorite.setArticleTitle(article.getEntryTitle());
        favorite.setUserId(userId);
        favorite.setCreateTime(LocalDateTime.now());
        favoriteRepository.save(favorite);

        articleRepository.incrementFavoriteCount(articleId);
        cacheService.setUserFavorited(userId, articleId);
        cacheService.evictArticle(articleId);

        log.info("词条收藏成功: userId={}, articleId={}", userId, articleId);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean unfavoriteArticle(Long articleId, Long userId) {
        if (!favoriteRepository.existsByUserIdAndArticleId(userId, articleId)) {
            return false;
        }

        favoriteRepository.deleteByUserIdAndArticleId(userId, articleId);
        articleRepository.decrementFavoriteCount(articleId);
        cacheService.removeUserFavorited(userId, articleId);
        cacheService.evictArticle(articleId);

        log.info("取消词条收藏: userId={}, articleId={}", userId, articleId);
        return true;
    }

    @Override
    public void increaseViewCountAsync(Long articleId) {
        wikiTaskExecutor.execute(() -> {
            try {
                articleRepository.incrementReadCount(articleId);
                cacheService.evictArticle(articleId);
            } catch (Exception e) {
                log.error("增加阅读量失败: articleId={}", articleId, e);
            }
        });
    }

    @Override
    public Map<String, Object> getUserFavorites(Long userId, int pageNo, int pageSize) {
        List<WikiFavorite> favorites = favoriteRepository.findByUserId(userId, pageNo, pageSize);
        long total = favoriteRepository.countByUserId(userId);

        List<Map<String, Object>> records = favorites.stream()
            .map(fav -> {
                Map<String, Object> map = new HashMap<>();
                map.put("id", fav.getId());
                map.put("articleId", fav.getArticleId());
                map.put("articleTitle", fav.getArticleTitle());
                map.put("createTime", fav.getCreateTime());
                return map;
            })
            .collect(Collectors.toList());

        Map<String, Object> result = new HashMap<>();
        result.put("list", records);
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        return result;
    }

    @Override
    public Map<String, Object> getUserArticles(Long userId, int pageNo, int pageSize) {
        List<WikiArticle> articles = articleRepository.findByUserId(userId, pageNo, pageSize);
        long total = articleRepository.countByUserId(userId);

        List<Map<String, Object>> records = articles.stream()
            .map(this::convertToMap)
            .collect(Collectors.toList());

        Map<String, Object> result = new HashMap<>();
        result.put("list", records);
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        return result;
    }

    @Override
    public List<Map<String, Object>> getVersionHistory(Long articleId) {
        List<WikiVersion> versions = versionRepository.findByArticleId(articleId);
        return versions.stream()
            .map(ver -> {
                Map<String, Object> map = new HashMap<>();
                map.put("id", ver.getId());
                map.put("version", ver.getVersion());
                map.put("changeContent", ver.getChangeContent());
                map.put("userName", ver.getUserName());
                map.put("createTime", ver.getCreateTime());
                return map;
            })
            .collect(Collectors.toList());
    }

    @Override
    public Map<String, Object> getVersionDetail(Long articleId, Integer version) {
        WikiVersion versionEntity = versionRepository.findByArticleIdAndVersion(articleId, version);
        if (versionEntity == null) {
            return Collections.emptyMap();
        }

        Map<String, Object> result = new HashMap<>();
        result.put("id", versionEntity.getId());
        result.put("articleId", versionEntity.getArticleId());
        result.put("version", versionEntity.getVersion());
        result.put("changeContent", versionEntity.getChangeContent());
        result.put("beforeContent", versionEntity.getBeforeContent());
        result.put("afterContent", versionEntity.getAfterContent());
        result.put("userName", versionEntity.getUserName());
        result.put("createTime", versionEntity.getCreateTime());
        return result;
    }

    private Map<String, Object> convertToMap(WikiArticle article) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", article.getId());
        map.put("entryTitle", article.getEntryTitle());
        map.put("entryContent", article.getEntryContent());
        map.put("categoryId", article.getCategoryId());
        map.put("categoryName", article.getCategoryName());
        map.put("tags", article.getTagList());
        map.put("userId", article.getUserId());
        map.put("userName", article.getUserName());
        map.put("userPhoto", article.getUserPhoto());
        map.put("version", article.getVersion());
        map.put("readCount", article.getReadCount());
        map.put("likeCount", article.getLikeCount());
        map.put("favoriteCount", article.getFavoriteCount());
        map.put("status", article.getStatus());
        map.put("createTime", article.getCreateTime());
        map.put("updateTime", article.getUpdateTime());
        return map;
    }

    private Map<String, Object> convertPOToMap(org.flowengine.wiki.infrastructure.wiki.persistence.WikiArticlePO po) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", po.getId());
        map.put("entryTitle", po.getEntryTitle());
        map.put("entryContent", po.getEntryContent());
        map.put("categoryId", po.getCategoryId());
        map.put("categoryName", po.getCategoryName());
        map.put("tags", parseTags(po.getTags()));
        map.put("userId", po.getUserId());
        map.put("userName", po.getUserName());
        map.put("userPhoto", po.getUserPhoto());
        map.put("version", po.getVersion());
        map.put("readCount", po.getReadCount());
        map.put("likeCount", po.getLikeCount());
        map.put("favoriteCount", po.getFavoriteCount());
        map.put("status", po.getStatus());
        map.put("createTime", po.getCreateTime());
        map.put("updateTime", po.getUpdateTime());
        return map;
    }

    private List<String> parseTags(String tags) {
        if (tags == null || tags.isBlank()) {
            return Collections.emptyList();
        }
        return List.of(tags.replaceAll("[\\[\\]\"]", "").split(","));
    }
}
