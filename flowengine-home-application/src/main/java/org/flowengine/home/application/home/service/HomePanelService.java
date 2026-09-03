package org.flowengine.home.application.home.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.home.domain.model.home.aggregate.HomePanel;
import org.flowengine.home.domain.repository.HomePanelRepository;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 首页面板服务（应用层）。
 *
 * <p>通过 {@link HomePanelRepository} 端口操作聚合根，
 * 不再持有 MyBatis-Plus Mapper 引用，符合 DDD 应用层规范。
 *
 * @author 陈伟华
 * @since 2026-09-03
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HomePanelService {

    /** Redis 面板缓存 key 前缀 */
    private static final String PANEL_CACHE_KEY = "fe:panel:";
    /** 缓存有效时间（分钟） */
    private static final int CACHE_MINUTES = 30;

    private final HomePanelRepository panelRepository;
    private final RedisTemplate<String, Object> redisTemplate;

    /** 取该用户全部面板（含全局默认） */
    public List<HomePanel> getPanels(String userId) {
        return panelRepository.findByUserId(userId);
    }

    /** 取系统默认面板 */
    public HomePanel getDefaultPanel() {
        return panelRepository.findDefaultPanel();
    }

    /**
     * 取特定面板：先查 Redis，miss 则走仓储并回填缓存。
     * 用户级不存在时回退到全局默认。
     */
    public HomePanel getPanelByCode(String panelCode, String userId) {
        String cacheKey = PANEL_CACHE_KEY + panelCode + ":" + userId;
        try {
            Object cached = redisTemplate.opsForValue().get(cacheKey);
            if (cached instanceof HomePanel hit) {
                return hit;
            }
        } catch (Exception e) {
            log.warn("[Panel] Redis 读取失败", e);
        }

        HomePanel panel = panelRepository.findByPanelCode(panelCode, userId);
        if (panel == null) {
            panel = panelRepository.findDefaultPanel();
        }
        if (panel != null) {
            try {
                redisTemplate.opsForValue().set(cacheKey, panel, CACHE_MINUTES, TimeUnit.MINUTES);
            } catch (Exception e) {
                log.warn("[Panel] Redis 缓存回写失败", e);
            }
        }
        return panel;
    }

    /**
     * 保存或更新面板；isDefault=true 时同步把同用户其他面板置为非默认。
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean savePanel(String userId, String panelCode, String panelName, String panelConfig, boolean isDefault) {
        HomePanel panel = panelRepository.findByPanelCode(panelCode, userId);
        LocalDateTime now = LocalDateTime.now();
        if (panel == null) {
            panel = HomePanel.builder()
                .panelCode(panelCode)
                .panelName(panelName)
                .panelConfig(panelConfig)
                .isDefault(isDefault ? "1" : "0")
                .userId(userId)
                .delFlag("0")
                .createBy(userId)
                .createTime(now)
                .updateBy(userId)
                .updateTime(now)
                .tenantCode("")
                .build();
        } else {
            panel.setPanelName(panelName);
            panel.setPanelConfig(panelConfig);
            if (isDefault) {
                panel.setIsDefault("1");
            }
            panel.setUpdateBy(userId);
            panel.setUpdateTime(now);
        }
        HomePanel saved = panelRepository.save(panel);

        if (isDefault) {
            panelRepository.setDefault(saved.getId(), userId);
        }

        try {
            redisTemplate.delete(PANEL_CACHE_KEY + panelCode + ":" + userId);
        } catch (Exception e) {
            log.warn("[Panel] 缓存失效失败", e);
        }
        return true;
    }

    /** 逻辑删除面板（限定 userId 防误删） */
    @Transactional(rollbackFor = Exception.class)
    public boolean deletePanel(Long panelId, String userId) {
        boolean result = panelRepository.delete(panelId, userId) > 0;
        if (result) {
            log.debug("[Panel] 删除面板成功 panelId={}, userId={}", panelId, userId);
        }
        return result;
    }

    /** 面板统计：总数与默认面板 */
    public Map<String, Object> getPanelStats(String userId) {
        List<HomePanel> panels = panelRepository.findByUserId(userId);
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalPanels", panels.size());
        stats.put("defaultPanel", panels.stream().filter(HomePanel::isDefaultPanel).findFirst().orElse(null));
        return stats;
    }
}
