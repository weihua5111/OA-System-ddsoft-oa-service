package org.flowengine.market.application.hhy.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.common.MarketConstants;
import org.flowengine.market.config.MarketCacheService;
import org.flowengine.market.config.MarketLockService;
import org.flowengine.market.infrastructure.mapper.MarketAppMapper;
import org.flowengine.market.infrastructure.mapper.MarketCategoryMapper;
import org.flowengine.market.infrastructure.persistence.MarketAppPO;
import org.flowengine.market.infrastructure.persistence.MarketCategoryPO;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 应用市场Service
 * <p>
 * 高性能优化：
 * - L1 Caffeine + L2 Redis 多级缓存
 * - 分布式锁防并发（下载）
 * - 缓存淘汰遵循 Cache-Aside 模式
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service("marketAppService")
@RequiredArgsConstructor
public class MarketAppService {

    private final MarketAppMapper appMapper;
    private final MarketCategoryMapper categoryMapper;
    private final MarketCacheService cacheService;
    private final MarketLockService lockService;

    // ==================== 查询（多级缓存） ====================

    /**
     * 分页查询应用列表
     */
    public IPage<MarketAppPO> findAppPage(String keyword, String categoryId, String appType, int pageNo, int pageSize) {
        LambdaQueryWrapper<MarketAppPO> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(w -> w.like(MarketAppPO::getAppName, keyword)
                    .or().like(MarketAppPO::getAppDesc, keyword));
        }
        if (categoryId != null && !categoryId.isBlank()) {
            wrapper.eq(MarketAppPO::getCategoryId, categoryId);
        }
        if (appType != null && !appType.isBlank()) {
            wrapper.eq(MarketAppPO::getAppType, appType);
        }
        // status 列是 varchar，常量是 int，必须转字符串，否则 PG 报 varchar = integer
        wrapper.eq(MarketAppPO::getStatus, String.valueOf(MarketConstants.APP_STATUS_PUBLISHED));
        wrapper.orderByDesc(MarketAppPO::getDownloadCount);
        Page<MarketAppPO> page = new Page<>(pageNo, pageSize);
        return appMapper.selectPage(page, wrapper);
    }

    /**
     * 获取应用详情（多级缓存）
     */
    public MarketAppPO findAppDetail(String id) {
        // 1. L1 查询
        MarketAppPO cachedL1 = cacheService.getAppDetailFromL1(id);
        if (cachedL1 != null) {
            return cachedL1;
        }

        // 2. L2 查询
        MarketAppPO cachedL2 = cacheService.getAppDetailFromL2(id);
        if (cachedL2 != null) {
            cacheService.setAppDetailToL1(id, cachedL2);
            return cachedL2;
        }

        // 3. 数据库查询
        MarketAppPO app = appMapper.selectById(id);
        if (app != null) {
            cacheService.setAppDetailToL1(id, app);
            cacheService.setAppDetailToL2(id, app);
        }
        return app;
    }

    // ==================== CRUD（分布式锁） ====================

    /**
     * 创建应用
     */
    public String createApp(MarketAppPO app, String userId) {
        app.setCreateUser(userId);
        app.setStatus(String.valueOf(MarketConstants.APP_STATUS_PENDING));
        app.setDownloadCount(0);
        app.setRating(0);
        appMapper.insert(app);
        log.info("[Market] Create app, id={}, userId={}", app.getId(), userId);
        return app.getId();
    }

    /**
     * 更新应用（缓存淘汰）
     */
    public void updateApp(String id, MarketAppPO app) {
        MarketAppPO existing = appMapper.selectById(id);
        if (existing == null) {
            throw new ServiceException("应用不存在");
        }
        checkOwner(existing.getCreateUser());
        app.setId(id);
        appMapper.updateById(app);
        log.info("[Market] Update app, id={}", id);
        cacheService.evictAppDetail(id);
    }

    /**
     * 删除应用（缓存淘汰）
     */
    public void deleteApp(String id) {
        MarketAppPO existing = appMapper.selectById(id);
        if (existing == null) {
            throw new ServiceException("应用不存在");
        }
        checkOwner(existing.getCreateUser());
        appMapper.deleteById(id);
        log.info("[Market] Delete app, id={}", id);
        cacheService.evictAppDetail(id);
    }

    /**
     * 归属校验：超级管理员放行；否则仅创建本人可改/删
     */
    private void checkOwner(String createUser) {
        if (LoginHelper.isSuperAdmin()) {
            return;
        }
        String currentLoginId = StpUtil.getLoginIdAsString();
        if (currentLoginId.equals(createUser)) {
            return;
        }
        throw new ServiceException("无权操作他人发布的应用");
    }

    /**
     * 下载应用（分布式锁 + 原子递增）
     */
    public void downloadApp(String id) {
        if (!lockService.tryExecute(MarketConstants.LOCK_APP_DOWNLOAD + id, () -> {
            appMapper.incrementDownloadCount(id);
            log.info("[Market] Download app, id={}", id);
        })) {
            throw new ServiceException("系统繁忙，请稍后重试");
        }
        cacheService.evictAppDetail(id);
    }

    // ==================== 查询方法（TODO 完善） ====================

    /**
     * 获取应用分类（读 market_category 中 module = 'app' 的分类）
     */
    public List<MarketCategoryPO> findCategoryList() {
        LambdaQueryWrapper<MarketCategoryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MarketCategoryPO::getModule, "app");
        wrapper.orderByAsc(MarketCategoryPO::getSortOrder);
        return categoryMapper.selectList(wrapper);
    }

    /**
     * 应用排行榜（type = download / rating）
     */
    public List<MarketAppPO> findRanking(String type, int pageSize) {
        int limit = pageSize <= 0 ? 10 : Math.min(pageSize, 50);
        LambdaQueryWrapper<MarketAppPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MarketAppPO::getStatus, String.valueOf(MarketConstants.APP_STATUS_PUBLISHED));
        if ("rating".equals(type)) {
            wrapper.orderByDesc(MarketAppPO::getRating);
        } else {
            wrapper.orderByDesc(MarketAppPO::getDownloadCount);
        }
        wrapper.orderByDesc(MarketAppPO::getCreateTime);
        return appMapper.selectPage(new Page<>(1, limit), wrapper).getRecords();
    }
}
