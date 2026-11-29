package org.flowengine.wiki.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.wiki.domain.common.PageResult;
import org.flowengine.wiki.domain.entity.WikiArticle;
import org.flowengine.wiki.domain.enums.WikiArticleStatus;
import org.flowengine.wiki.domain.repository.ArticleRepository;
import org.flowengine.wiki.infrastructure.mapper.WikiArticleMapper;
import org.flowengine.wiki.infrastructure.persistence.WikiArticlePO;
import org.flowengine.wiki.infrastructure.persistence.WikiCountRow;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 文档仓储实现。
 * 20261127-chenweihua：
 * · 关键词走 ILIKE（PG 的 LIKE 对中文/英文都区分大小写，用户全小写搜不到大写标题）；
 * · incr* 用 setSql 原子自增，避免「读-改-写」丢更新；
 * · 计数聚合走 Mapper 的两条 GROUP BY 注解 SQL，一页目录/空间只打一次库。
 */
@RequiredArgsConstructor
@Repository("wikiArticleRepositoryImpl")
public class ArticleRepositoryImpl implements ArticleRepository {

    private final WikiArticleMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";
    private static final String PUBLISHED = WikiArticleStatus.PUBLISHED.getCode();
    private static final String ORDER_HOT = "hot";
    /** 分页上限：防止前端传 pageSize=100000 拖垮库 */
    private static final int PAGE_SIZE_MAX = 100;

    @Override
    public WikiArticle selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<WikiArticlePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WikiArticlePO::getId, id)
                .eq(WikiArticlePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<WikiArticle> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<WikiArticlePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(WikiArticlePO::getId, ids)
                .eq(WikiArticlePO::getDelFlag, NOT_DELETED);
        return mapper.selectList(wrapper).stream().map(this::toDomain).toList();
    }

    @Override
    public PageResult<WikiArticle> page(Long spaceId, List<Long> categoryIds, Long authorId, String keyword,
                                        String status, boolean onlyPublished, String order,
                                        int pageNum, int pageSize) {
        LambdaQueryWrapper<WikiArticlePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WikiArticlePO::getDelFlag, NOT_DELETED)
                .eq(spaceId != null, WikiArticlePO::getSpaceId, spaceId)
                .in(categoryIds != null && !categoryIds.isEmpty(), WikiArticlePO::getCategoryId, categoryIds)
                .eq(authorId != null, WikiArticlePO::getAuthorId, authorId);
        if (StringUtils.hasText(status)) {
            wrapper.eq(WikiArticlePO::getStatus, status);
        } else if (onlyPublished) {
            wrapper.eq(WikiArticlePO::getStatus, PUBLISHED);
        }
        if (StringUtils.hasText(keyword)) {
            // apply 的 {0} 由 MyBatis-Plus 参数化绑定，转义只针对 LIKE 通配符，不存在拼接注入
            String like = "%" + SqlLikeEscapes.escape(keyword.trim()) + "%";
            wrapper.apply("(title ILIKE {0} OR content_text ILIKE {0})", like);
        }
        wrapper.orderByDesc(WikiArticlePO::getTopFlag);
        if (ORDER_HOT.equals(order)) {
            wrapper.orderByDesc(WikiArticlePO::getReadCount);
        }
        wrapper.orderByDesc(WikiArticlePO::getPublishTime)
                .orderByDesc(WikiArticlePO::getCreateTime);
        Page<WikiArticlePO> p = mapper.selectPage(new Page<>(pageNum, Math.min(pageSize, PAGE_SIZE_MAX)), wrapper);
        return PageResult.of(p.getRecords().stream().map(this::toDomain).toList(),
                p.getTotal(), pageNum, pageSize);
    }

    @Override
    public int insert(WikiArticle article) {
        WikiArticlePO po = toPO(article);
        int rows = mapper.insert(po);
        article.setId(po.getId());
        return rows;
    }

    @Override
    public int updateContent(WikiArticle article) {
        LambdaUpdateWrapper<WikiArticlePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(WikiArticlePO::getId, article.getId())
                .eq(WikiArticlePO::getDelFlag, NOT_DELETED)
                .set(WikiArticlePO::getTitle, article.getTitle())
                .set(WikiArticlePO::getSummary, article.getSummary())
                .set(WikiArticlePO::getContent, article.getContent())
                .set(WikiArticlePO::getContentText, article.getContentText())
                .set(WikiArticlePO::getTags, article.getTags())
                .set(WikiArticlePO::getCategoryId, article.getCategoryId())
                .set(WikiArticlePO::getVersion, article.getVersion())
                .set(WikiArticlePO::getUpdateBy, article.getUpdateBy())
                .set(WikiArticlePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int updateStatus(WikiArticle article) {
        LambdaUpdateWrapper<WikiArticlePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(WikiArticlePO::getId, article.getId())
                .eq(WikiArticlePO::getDelFlag, NOT_DELETED)
                .set(WikiArticlePO::getStatus, article.getStatus())
                .set(WikiArticlePO::getPublishTime, article.getPublishTime())
                .set(WikiArticlePO::getVersion, article.getVersion())
                .set(WikiArticlePO::getUpdateBy, article.getUpdateBy())
                .set(WikiArticlePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int markTop(Long id, String flag) {
        return markFlag(id, "top_flag", flag);
    }

    @Override
    public int markEssence(Long id, String flag) {
        return markFlag(id, "essence_flag", flag);
    }

    @Override
    public int softDeleteById(Long id) {
        LambdaUpdateWrapper<WikiArticlePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(WikiArticlePO::getId, id)
                .eq(WikiArticlePO::getDelFlag, NOT_DELETED)
                .set(WikiArticlePO::getDelFlag, DELETED)
                .set(WikiArticlePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int incrReadCount(Long id) {
        return incr(id, "read_count", 1);
    }

    @Override
    public int incrLikeCount(Long id, int delta) {
        return incr(id, "like_count", delta);
    }

    @Override
    public int incrFavoriteCount(Long id, int delta) {
        return incr(id, "favorite_count", delta);
    }

    @Override
    public Map<Long, Long> countPublishedBySpaceIds(List<Long> spaceIds) {
        if (spaceIds == null || spaceIds.isEmpty()) {
            return Map.of();
        }
        return toCountMap(mapper.countPublishedBySpaceIds(spaceIds));
    }

    @Override
    public Map<Long, Long> countPublishedByCategoryIds(List<Long> categoryIds) {
        if (categoryIds == null || categoryIds.isEmpty()) {
            return Map.of();
        }
        return toCountMap(mapper.countPublishedByCategoryIds(categoryIds));
    }

    @Override
    public int countByCategoryId(Long categoryId) {
        if (categoryId == null) {
            return 0;
        }
        LambdaQueryWrapper<WikiArticlePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WikiArticlePO::getCategoryId, categoryId)
                .eq(WikiArticlePO::getDelFlag, NOT_DELETED);
        Long count = mapper.selectCount(wrapper);
        return count == null ? 0 : count.intValue();
    }

    @Override
    public int countBySpaceId(Long spaceId) {
        if (spaceId == null) {
            return 0;
        }
        LambdaQueryWrapper<WikiArticlePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(WikiArticlePO::getSpaceId, spaceId)
                .eq(WikiArticlePO::getDelFlag, NOT_DELETED);
        Long count = mapper.selectCount(wrapper);
        return count == null ? 0 : count.intValue();
    }

    /** 置顶/精华的列名是代码内常量（top_flag / essence_flag），不存在外部输入拼接 */
    private int markFlag(Long id, String column, String flag) {
        LambdaUpdateWrapper<WikiArticlePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(WikiArticlePO::getId, id)
                .eq(WikiArticlePO::getDelFlag, NOT_DELETED)
                .setSql(column + " = {0}", flag)
                .set(WikiArticlePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private int incr(Long id, String column, int delta) {
        LambdaUpdateWrapper<WikiArticlePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(WikiArticlePO::getId, id)
                .eq(WikiArticlePO::getDelFlag, NOT_DELETED)
                .setSql(column + " = " + column + " + {0}", delta);
        return mapper.update(null, wrapper);
    }

    private static Map<Long, Long> toCountMap(List<WikiCountRow> rows) {
        Map<Long, Long> map = new HashMap<>();
        for (WikiCountRow row : rows) {
            if (row.getTargetId() != null) {
                map.put(row.getTargetId(), row.getCnt() == null ? 0L : row.getCnt());
            }
        }
        return map;
    }

    private WikiArticle toDomain(WikiArticlePO po) {
        if (po == null) {
            return null;
        }
        WikiArticle a = new WikiArticle();
        a.setId(po.getId());
        a.setSpaceId(po.getSpaceId());
        a.setCategoryId(po.getCategoryId());
        a.setTitle(po.getTitle());
        a.setSummary(po.getSummary());
        a.setContent(po.getContent());
        a.setContentText(po.getContentText());
        a.setTags(po.getTags());
        a.setStatus(po.getStatus());
        a.setTopFlag(po.getTopFlag());
        a.setEssenceFlag(po.getEssenceFlag());
        a.setVersion(po.getVersion());
        a.setReadCount(po.getReadCount());
        a.setLikeCount(po.getLikeCount());
        a.setFavoriteCount(po.getFavoriteCount());
        a.setAuthorId(po.getAuthorId());
        a.setPublishTime(po.getPublishTime());
        a.setTenantId(po.getTenantId());
        a.setDelFlag(po.getDelFlag());
        a.setCreateBy(po.getCreateBy());
        a.setCreateTime(po.getCreateTime());
        a.setUpdateBy(po.getUpdateBy());
        a.setUpdateTime(po.getUpdateTime());
        return a;
    }

    private WikiArticlePO toPO(WikiArticle a) {
        WikiArticlePO po = new WikiArticlePO();
        po.setId(a.getId());
        po.setSpaceId(a.getSpaceId());
        po.setCategoryId(a.getCategoryId());
        po.setTitle(a.getTitle());
        po.setSummary(a.getSummary());
        po.setContent(a.getContent());
        po.setContentText(a.getContentText());
        po.setTags(a.getTags());
        po.setStatus(a.getStatus());
        po.setTopFlag(a.getTopFlag());
        po.setEssenceFlag(a.getEssenceFlag());
        po.setVersion(a.getVersion());
        po.setReadCount(a.getReadCount());
        po.setLikeCount(a.getLikeCount());
        po.setFavoriteCount(a.getFavoriteCount());
        po.setAuthorId(a.getAuthorId());
        po.setPublishTime(a.getPublishTime());
        po.setTenantId(a.getTenantId());
        po.setDelFlag(a.getDelFlag());
        po.setCreateBy(a.getCreateBy());
        po.setCreateTime(a.getCreateTime());
        po.setUpdateBy(a.getUpdateBy());
        po.setUpdateTime(a.getUpdateTime());
        return po;
    }
}

