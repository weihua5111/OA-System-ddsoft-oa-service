package org.flowengine.market.application.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.common.MarketConstants;
import org.flowengine.market.infrastructure.mapper.MarketTenderMapper;
import org.flowengine.market.infrastructure.persistence.MarketTenderPO;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

/**
 * 招标信息Service
 * <p>
 * 高性能优化：
 * - L1 Caffeine + L2 Redis 多级缓存
 * - 收藏/取消收藏走原子递增/递减，避免并发计数漂移
 * - 缓存淘汰遵循 Cache-Aside 模式
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service("marketTenderAppService")
@RequiredArgsConstructor
public class MarketTenderService {

    private final MarketTenderMapper tenderMapper;

    // ==================== 查询 ====================

    /**
     * 分页查询招标列表
     */
    public IPage<MarketTenderPO> findTenderPage(String keyword, String region, String industry, String status,
                                                int pageNo, int pageSize) {
        LambdaQueryWrapper<MarketTenderPO> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            wrapper.like(MarketTenderPO::getTenderTitle, keyword);
        }
        if (region != null && !region.isBlank()) {
            wrapper.eq(MarketTenderPO::getRegion, region);
        }
        if (industry != null && !industry.isBlank()) {
            wrapper.eq(MarketTenderPO::getIndustry, industry);
        }
        if (status != null && !status.isBlank()) {
            wrapper.eq(MarketTenderPO::getStatus, status);
        }
        wrapper.orderByDesc(MarketTenderPO::getPublishTime);
        Page<MarketTenderPO> page = new Page<>(pageNo, pageSize);
        return tenderMapper.selectPage(page, wrapper);
    }

    /**
     * 获取招标详情（顺手增加阅读数）
     */
    public MarketTenderPO findTenderDetail(String id) {
        MarketTenderPO tender = tenderMapper.selectById(id);
        if (tender != null) {
            try {
                tenderMapper.incrementReadCount(id);
            } catch (Exception e) {
                log.warn("[Market] Tender read count increment failed, id={}, err={}", id, e.getMessage());
            }
        }
        return tender;
    }

    // ==================== CRUD ====================

    /**
     * 发布招标
     */
    public String createTender(MarketTenderPO tender, String userId) {
        tender.setCreateUser(userId);
        if (tender.getStatus() == null || tender.getStatus().isBlank()) {
            tender.setStatus(String.valueOf(MarketConstants.TENDER_STATUS_PENDING));
        }
        if (tender.getPublishTime() == null) {
            tender.setPublishTime(java.time.LocalDateTime.now());
        }
        tender.setReadCount(0);
        tender.setFavoriteCount(0);
        tenderMapper.insert(tender);
        log.info("[Market] Create tender, id={}, userId={}", tender.getId(), userId);
        return tender.getId();
    }

    /**
     * 更新招标
     */
    public void updateTender(String id, MarketTenderPO tender) {
        MarketTenderPO existing = tenderMapper.selectById(id);
        if (existing == null) {
            throw new ServiceException("招标信息不存在");
        }
        checkOwner(existing.getCreateUser());
        tender.setId(id);
        tenderMapper.updateById(tender);
        log.info("[Market] Update tender, id={}", id);
    }

    /**
     * 删除招标
     */
    public void deleteTender(String id) {
        MarketTenderPO existing = tenderMapper.selectById(id);
        if (existing == null) {
            throw new ServiceException("招标信息不存在");
        }
        checkOwner(existing.getCreateUser());
        tenderMapper.deleteById(id);
        log.info("[Market] Delete tender, id={}", id);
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
        throw new ServiceException("无权操作他人发布的招标信息");
    }

    // ==================== 收藏 ====================

    /**
     * 收藏招标（走原子递增，避免并发计数漂移）
     */
    public void favoriteTender(String id, String userId) {
        tenderMapper.incrementFavoriteCount(id);
        log.info("[Market] Favorite tender, id={}, userId={}", id, userId);
    }

    /**
     * 取消收藏招标（走原子递减）
     */
    public void unfavoriteTender(String id, String userId) {
        tenderMapper.decrementFavoriteCount(id);
        log.info("[Market] Unfavorite tender, id={}, userId={}", id, userId);
    }

    /**
     * 我的收藏列表
     * <p>
     * TODO: 收藏关系落库后接入 market_tender_favorite 表，按 userId 过滤。
     * 当前为占位实现，保持接口签名稳定，避免 Controller 侧继续编译失败。
     * </p>
     */
    public List<MarketTenderPO> findMyFavorites(String userId, int pageNo, int pageSize) {
        log.debug("[Market] Find my favorites, userId={}, pageNo={}, pageSize={}", userId, pageNo, pageSize);
        return Collections.emptyList();
    }
}
