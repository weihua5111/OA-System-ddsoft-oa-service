package org.flowengine.market.application.library.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.common.MarketConstants;
import org.flowengine.market.config.MarketCacheService;
import org.flowengine.market.config.MarketLockService;
import org.flowengine.market.infrastructure.mapper.MarketBookMapper;
import org.flowengine.market.infrastructure.persistence.MarketBookPO;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

/**
 * 图书信息Service
 * <p>
 * 高性能优化：
 * - L1 Caffeine + L2 Redis 多级缓存
 * - 分布式锁防并发（收藏/下载）
 * - 独立线程池异步递增阅读数
 * - 缓存淘汰遵循 Cache-Aside 模式
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service("marketBookService")
@RequiredArgsConstructor
public class MarketBookService {

    private final MarketBookMapper bookMapper;
    private final MarketCacheService cacheService;
    private final MarketLockService lockService;
    private final ThreadPoolTaskExecutor marketAsyncExecutor;

    // ==================== 查询（多级缓存） ====================

    /**
     * 分页查询图书列表
     */
    public IPage<MarketBookPO> findBookPage(String keyword, String categoryId, String sortBy, int pageNo, int pageSize) {
        LambdaQueryWrapper<MarketBookPO> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(w -> w.like(MarketBookPO::getBookName, keyword)
                    .or().like(MarketBookPO::getAuthor, keyword));
        }
        if (categoryId != null && !categoryId.isBlank()) {
            wrapper.eq(MarketBookPO::getCategoryId, categoryId);
        }
        // 排序方式: hot-热门, new-新品, favorite-收藏最多
        if ("hot".equals(sortBy)) {
            wrapper.orderByDesc(MarketBookPO::getReadCount);
        } else if ("new".equals(sortBy)) {
            wrapper.orderByDesc(MarketBookPO::getCreateTime);
        } else if ("favorite".equals(sortBy)) {
            wrapper.orderByDesc(MarketBookPO::getFavoriteCount);
        } else {
            wrapper.orderByDesc(MarketBookPO::getRating);
        }
        Page<MarketBookPO> page = new Page<>(pageNo, pageSize);
        return bookMapper.selectPage(page, wrapper);
    }

    /**
     * 获取图书详情（多级缓存：L1 Caffeine → L2 Redis → DB）
     */
    public MarketBookPO findBookDetail(String id) {
        // 1. L1 Caffeine 查询
        MarketBookPO cachedL1 = cacheService.getBookDetailFromL1(id);
        if (cachedL1 != null) {
            increaseReadCountAsync(id);
            return cachedL1;
        }

        // 2. L2 Redis 查询
        MarketBookPO cachedL2 = cacheService.getBookDetailFromL2(id);
        if (cachedL2 != null) {
            cacheService.setBookDetailToL1(id, cachedL2);
            increaseReadCountAsync(id);
            return cachedL2;
        }

        // 3. 数据库查询
        MarketBookPO book = bookMapper.selectById(id);
        if (book != null) {
            cacheService.setBookDetailToL1(id, book);
            cacheService.setBookDetailToL2(id, book);
            increaseReadCountAsync(id);
        }
        return book;
    }

    // ==================== CRUD（分布式锁） ====================

    /**
     * 创建图书
     */
    public String createBook(MarketBookPO book, String userId) {
        book.setCreateUser(userId);
        book.setReadCount(0);
        book.setFavoriteCount(0);
        book.setRating(BigDecimal.ZERO);
        bookMapper.insert(book);
        log.info("[Market] Create book, id={}, userId={}", book.getId(), userId);
        cacheService.evictBookListCache();
        return book.getId();
    }

    /**
     * 更新图书（分布式锁 + 缓存淘汰）
     */
    public void updateBook(String id, MarketBookPO book) {
        MarketBookPO existing = bookMapper.selectById(id);
        if (existing == null) {
            throw new ServiceException("图书不存在");
        }
        checkOwner(existing.getCreateUser());
        if (!lockService.tryExecute(MarketConstants.LOCK_BOOK_FAVORITE + id, () -> {
            book.setId(id);
            bookMapper.updateById(book);
            log.info("[Market] Update book, id={}", id);
        })) {
            throw new ServiceException("系统繁忙，请稍后重试");
        }
        cacheService.evictBookDetail(id);
        cacheService.evictBookListCache();
    }

    /**
     * 删除图书（缓存淘汰）
     */
    public void deleteBook(String id) {
        MarketBookPO existing = bookMapper.selectById(id);
        if (existing == null) {
            throw new ServiceException("图书不存在");
        }
        checkOwner(existing.getCreateUser());
        bookMapper.deleteById(id);
        log.info("[Market] Delete book, id={}", id);
        cacheService.evictBookDetail(id);
        cacheService.evictBookListCache();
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
        throw new ServiceException("无权操作他人发布的图书");
    }

    // ==================== 收藏/下载（分布式锁） ====================

    /**
     * 收藏图书（分布式锁 + 缓存淘汰）
     */
    public void favoriteBook(String id) {
        if (!lockService.tryExecute(MarketConstants.LOCK_BOOK_FAVORITE + id, () -> {
            bookMapper.incrementFavoriteCount(id);
            log.info("[Market] Favorite book, id={}", id);
        })) {
            throw new ServiceException("系统繁忙，请稍后重试");
        }
        cacheService.evictBookDetail(id);
    }

    /**
     * 取消收藏图书（分布式锁）
     */
    public void unfavoriteBook(String id) {
        if (!lockService.tryExecute(MarketConstants.LOCK_BOOK_FAVORITE + id, () -> {
            bookMapper.decrementFavoriteCount(id);
            log.info("[Market] Unfavorite book, id={}", id);
        })) {
            throw new ServiceException("系统繁忙，请稍后重试");
        }
        cacheService.evictBookDetail(id);
    }

    /**
     * 下载图书（分布式锁 + 原子递增下载数）
     */
    public void downloadBook(String id) {
        if (!lockService.tryExecute(MarketConstants.LOCK_BOOK_DOWNLOAD + id, () -> {
            bookMapper.incrementDownloadCount(id);
            log.info("[Market] Download book, id={}", id);
        })) {
            throw new ServiceException("系统繁忙，请稍后重试");
        }
        cacheService.evictBookDetail(id);
    }

    // ==================== 查询方法（TODO 完善） ====================

    /**
     * 获取图书分类
     */
    public List<MarketBookPO> findCategoryList() {
        // TODO: 需要独立的图书分类表（market_book_category）
        // 暂时返回空列表，后续需创建分类表
        return List.of();
    }

    /**
     * 获取热门搜索词
     */
    public List<String> findHotSearchWords() {
        // TODO: 从 Redis Sorted Set 获取热搜词
        // 示例返回，实际应从 Redis ZINCRBY 统计
        return List.of("Java", "Spring", "Vue", "分布式", "微服务");
    }

    /**
     * 获取主编推荐
     */
    public List<MarketBookPO> findEditorRecommend() {
        // TODO: 主编推荐列表（需要 editor_recommend 表或字段标记）
        LambdaQueryWrapper<MarketBookPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByDesc(MarketBookPO::getRating);
        wrapper.last("LIMIT 5");
        return bookMapper.selectList(wrapper);
    }

    /**
     * 获取图书排行榜
     */
    public List<MarketBookPO> findBookRanking(String type) {
        LambdaQueryWrapper<MarketBookPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.last("LIMIT 10");
        if ("hot".equals(type)) {
            wrapper.orderByDesc(MarketBookPO::getReadCount);
        } else if ("new".equals(type)) {
            wrapper.orderByDesc(MarketBookPO::getCreateTime);
        } else if ("favorite".equals(type)) {
            wrapper.orderByDesc(MarketBookPO::getFavoriteCount);
        } else {
            wrapper.orderByDesc(MarketBookPO::getRating);
        }
        return bookMapper.selectList(wrapper);
    }

    // ==================== 异步操作（线程池） ====================

    /**
     * 异步递增阅读数（使用独立线程池，禁用 new Thread）
     */
    private void increaseReadCountAsync(String id) {
        marketAsyncExecutor.execute(() -> {
            try {
                bookMapper.incrementReadCount(id);
                log.debug("[Market] 阅读数递增成功, bookId={}", id);
            } catch (Exception e) {
                log.warn("[Market] 阅读数递增失败, bookId={}", id, e);
            }
        });
    }
}
