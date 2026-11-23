package org.flowengine.market.application.wiki.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.common.MarketConstants;
import org.flowengine.market.config.MarketCacheService;
import org.flowengine.market.config.MarketLockService;
import org.flowengine.market.infrastructure.mapper.MarketWikiEntryMapper;
import org.flowengine.market.infrastructure.persistence.MarketWikiEntryPO;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 百科词条Service
 * <p>
 * 高性能优化：
 * - L1 Caffeine + L2 Redis 多级缓存
 * - 分布式锁防并发（更新/收藏）
 * - 缓存淘汰遵循 Cache-Aside 模式
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service("marketWikiService")
@RequiredArgsConstructor
public class MarketWikiService {

    private final MarketWikiEntryMapper wikiEntryMapper;
    private final MarketCacheService cacheService;
    private final MarketLockService lockService;

    // ==================== 查询（多级缓存） ====================

    /**
     * 分页查询词条列表
     */
    public IPage<MarketWikiEntryPO> findWikiPage(String keyword, String categoryId, int pageNo, int pageSize) {
        LambdaQueryWrapper<MarketWikiEntryPO> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(w -> w.like(MarketWikiEntryPO::getEntryTitle, keyword)
                    .or().like(MarketWikiEntryPO::getEntryContent, keyword));
        }
        if (categoryId != null && !categoryId.isBlank()) {
            wrapper.eq(MarketWikiEntryPO::getCategoryId, categoryId);
        }
        // status 列是 varchar，常量是 int，必须转字符串，否则 PG 报 varchar = integer
        wrapper.eq(MarketWikiEntryPO::getStatus, String.valueOf(MarketConstants.WIKI_STATUS_PUBLISHED));
        wrapper.orderByDesc(MarketWikiEntryPO::getCreateTime);
        Page<MarketWikiEntryPO> page = new Page<>(pageNo, pageSize);
        return wikiEntryMapper.selectPage(page, wrapper);
    }

    /**
     * 获取词条详情（多级缓存）
     */
    public MarketWikiEntryPO findWikiDetail(String id) {
        // 1. L1 查询
        MarketWikiEntryPO cachedL1 = cacheService.getWikiDetailFromL1(id);
        if (cachedL1 != null) {
            return cachedL1;
        }

        // 2. L2 查询
        MarketWikiEntryPO cachedL2 = cacheService.getWikiDetailFromL2(id);
        if (cachedL2 != null) {
            cacheService.setWikiDetailToL1(id, cachedL2);
            return cachedL2;
        }

        // 3. 数据库查询
        MarketWikiEntryPO wiki = wikiEntryMapper.selectById(id);
        if (wiki != null) {
            cacheService.setWikiDetailToL1(id, wiki);
            cacheService.setWikiDetailToL2(id, wiki);
        }
        return wiki;
    }

    // ==================== CRUD（分布式锁） ====================

    /**
     * 创建词条
     */
    public String createWikiEntry(MarketWikiEntryPO wikiEntry, String userId) {
        wikiEntry.setUserId(userId);
        wikiEntry.setStatus(String.valueOf(MarketConstants.WIKI_STATUS_DRAFT));
        wikiEntry.setReadCount(0);
        wikiEntry.setFavoriteCount(0);
        wikiEntry.setLikeCount(0);
        wikiEntry.setVersion(1);
        wikiEntryMapper.insert(wikiEntry);
        log.info("[Market] Create wiki entry, id={}, userId={}", wikiEntry.getId(), userId);
        cacheService.evictWikiListCache();
        return wikiEntry.getId();
    }

    /**
     * 更新词条（分布式锁 + 缓存淘汰）
     */
    public void updateWikiEntry(String id, MarketWikiEntryPO wikiEntry) {
        MarketWikiEntryPO existing = wikiEntryMapper.selectById(id);
        if (existing == null) {
            throw new ServiceException("词条不存在");
        }
        checkOwner(existing.getUserId());
        String lockKey = MarketConstants.LOCK_WIKI_UPDATE + id;
        if (!lockService.tryExecute(lockKey, () -> {
            wikiEntry.setId(id);
            wikiEntry.setVersion(wikiEntry.getVersion() + 1);
            wikiEntryMapper.updateById(wikiEntry);
            log.info("[Market] Update wiki entry, id={}", id);
        })) {
            throw new ServiceException("系统繁忙，请稍后重试");
        }
        cacheService.evictWikiDetail(id);
        cacheService.evictWikiListCache();
    }

    /**
     * 删除词条（缓存淘汰）
     */
    public void deleteWikiEntry(String id) {
        MarketWikiEntryPO existing = wikiEntryMapper.selectById(id);
        if (existing == null) {
            throw new ServiceException("词条不存在");
        }
        checkOwner(existing.getUserId());
        wikiEntryMapper.deleteById(id);
        log.info("[Market] Delete wiki entry, id={}", id);
        cacheService.evictWikiDetail(id);
        cacheService.evictWikiListCache();
    }

    /**
     * 归属校验：超级管理员放行；否则仅创建本人可改/删
     */
    private void checkOwner(String userId) {
        if (LoginHelper.isSuperAdmin()) {
            return;
        }
        String currentLoginId = StpUtil.getLoginIdAsString();
        if (currentLoginId.equals(userId)) {
            return;
        }
        throw new ServiceException("无权操作他人发布的词条");
    }

    /**
     * 收藏词条（分布式锁 + 缓存淘汰）
     */
    public void favoriteWiki(String id) {
        if (!lockService.tryExecute(MarketConstants.LOCK_WIKI_UPDATE + id, () -> {
            wikiEntryMapper.incrementFavoriteCount(id);
            log.info("[Market] Favorite wiki entry, id={}", id);
        })) {
            throw new ServiceException("系统繁忙，请稍后重试");
        }
        cacheService.evictWikiDetail(id);
    }

    /**
     * 取消收藏词条（分布式锁）
     */
    public void unfavoriteWiki(String id) {
        if (!lockService.tryExecute(MarketConstants.LOCK_WIKI_UPDATE + id, () -> {
            wikiEntryMapper.decrementFavoriteCount(id);
            log.info("[Market] Unfavorite wiki entry, id={}", id);
        })) {
            throw new ServiceException("系统繁忙，请稍后重试");
        }
        cacheService.evictWikiDetail(id);
    }

    // ==================== 查询方法（TODO 完善） ====================

    /**
     * 获取百科分类
     */
    public List<MarketWikiEntryPO> findCategoryList() {
        // TODO: 需要独立的百科分类表（market_wiki_category）
        return List.of();
    }
}
