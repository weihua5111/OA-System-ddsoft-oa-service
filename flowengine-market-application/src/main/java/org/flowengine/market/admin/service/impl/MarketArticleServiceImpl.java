package org.flowengine.market.admin.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.admin.domain.bo.MarketArticleBo;
import org.flowengine.market.admin.domain.entity.MarketArticle;
import org.flowengine.market.admin.mapper.MarketArticleMapper;
import org.flowengine.market.admin.service.IMarketArticleService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 营销文章 Service实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MarketArticleServiceImpl implements IMarketArticleService {

    private final MarketArticleMapper mapper;

    @Override
    public IPage<MarketArticle> queryPageList(MarketArticleBo bo) {
        LambdaQueryWrapper<MarketArticle> wrapper = new LambdaQueryWrapper<>();
        if (bo.getTitle() != null && !bo.getTitle().isBlank()) {
            wrapper.like(MarketArticle::getTitle, bo.getTitle());
        }
        if (bo.getArticleType() != null && !bo.getArticleType().isBlank()) {
            wrapper.eq(MarketArticle::getArticleType, bo.getArticleType());
        }
        if (bo.getAuthorName() != null && !bo.getAuthorName().isBlank()) {
            wrapper.like(MarketArticle::getAuthorName, bo.getAuthorName());
        }
        if (bo.getStatus() != null) {
            wrapper.eq(MarketArticle::getStatus, bo.getStatus());
        }
        if (bo.getIsTop() != null) {
            wrapper.eq(MarketArticle::getIsTop, bo.getIsTop());
        }
        if (bo.getIsFine() != null) {
            wrapper.eq(MarketArticle::getIsFine, bo.getIsFine());
        }
        wrapper.orderByDesc(MarketArticle::getIsTop)
                .orderByDesc(MarketArticle::getIsFine)
                .orderByDesc(MarketArticle::getCreateTime);
        Page<MarketArticle> page = new Page<>(bo.getPageNum(), bo.getPageSize());
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public MarketArticle getById(String id) {
        return mapper.selectById(id);
    }

    @Override
    public Boolean insert(MarketArticleBo bo) {
        MarketArticle entity = new MarketArticle();
        entity.setTitle(bo.getTitle());
        entity.setContent(bo.getContent());
        entity.setCoverImage(bo.getCoverImage());
        entity.setAuthorId(bo.getAuthorId());
        entity.setAuthorName(bo.getAuthorName());
        entity.setArticleType(bo.getArticleType());
        entity.setModuleId(bo.getModuleId());
        entity.setColumnId(bo.getColumnId());
        entity.setClassId(bo.getClassId());
        entity.setTags(bo.getTags());
        entity.setIsTop(bo.getIsTop());
        entity.setIsFine(bo.getIsFine());
        entity.setStatus(bo.getStatus());
        if (bo.getStatus() != null && bo.getStatus() == 1) {
            entity.setPublishTime(LocalDateTime.now());
        }
        entity.setViews(0);
        entity.setLikes(0);
        entity.setReplies(0);
        entity.setCreateBy(getUsername());
        return mapper.insert(entity) > 0;
    }

    @Override
    public Boolean update(MarketArticleBo bo) {
        MarketArticle entity = mapper.selectById(bo.getId());
        if (entity == null) {
            return false;
        }
        entity.setTitle(bo.getTitle());
        entity.setContent(bo.getContent());
        entity.setCoverImage(bo.getCoverImage());
        entity.setArticleType(bo.getArticleType());
        entity.setModuleId(bo.getModuleId());
        entity.setColumnId(bo.getColumnId());
        entity.setClassId(bo.getClassId());
        entity.setTags(bo.getTags());
        entity.setIsTop(bo.getIsTop());
        entity.setIsFine(bo.getIsFine());
        entity.setStatus(bo.getStatus());
        if (bo.getStatus() != null && bo.getStatus() == 1 && entity.getPublishTime() == null) {
            entity.setPublishTime(LocalDateTime.now());
        }
        entity.setUpdateBy(getUsername());
        return mapper.updateById(entity) > 0;
    }

    @Override
    public Boolean deleteById(String id) {
        return mapper.deleteById(id) > 0;
    }

    @Override
    public Boolean like(String id) {
        MarketArticle entity = mapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setLikes(entity.getLikes() + 1);
        return mapper.updateById(entity) > 0;
    }

    @Override
    public Boolean top(String id) {
        MarketArticle entity = mapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setIsTop(entity.getIsTop() == 1 ? 0 : 1);
        entity.setUpdateBy(getUsername());
        return mapper.updateById(entity) > 0;
    }

    @Override
    public Boolean fine(String id) {
        MarketArticle entity = mapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setIsFine(entity.getIsFine() == 1 ? 0 : 1);
        entity.setUpdateBy(getUsername());
        return mapper.updateById(entity) > 0;
    }

    private String getUsername() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "system";
        }
    }
}
