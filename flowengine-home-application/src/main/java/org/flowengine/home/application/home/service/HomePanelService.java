package org.flowengine.home.application.home.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.home.domain.model.home.entity.FeHomePanelPO;
import org.flowengine.home.domain.model.home.mapper.FeHomePanelMapper;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 首页面板服务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HomePanelService {

    private static final String PANEL_CACHE_KEY = "fe:panel:";
    private static final int CACHE_MINUTES = 30;

    private final FeHomePanelMapper panelMapper;
    private final RedisTemplate<String, Object> redisTemplate;

    public List<FeHomePanelPO> getPanels(String userId) {
        return panelMapper.selectByUserId(userId);
    }

    public FeHomePanelPO getDefaultPanel() {
        return panelMapper.selectDefaultPanel();
    }

    public FeHomePanelPO getPanelByCode(String panelCode, String userId) {
        String cacheKey = PANEL_CACHE_KEY + panelCode + ":" + userId;
        try {
            Object cached = redisTemplate.opsForValue().get(cacheKey);
            if (cached != null) {
                return (FeHomePanelPO) cached;
            }
        } catch (Exception e) {
            log.warn("[Panel] Redis获取失败", e);
        }

        FeHomePanelPO panel = panelMapper.selectByPanelCode(panelCode, userId);
        if (panel == null) {
            panel = panelMapper.selectDefaultPanel();
        }

        if (panel != null) {
            try {
                redisTemplate.opsForValue().set(cacheKey, panel, CACHE_MINUTES, TimeUnit.MINUTES);
            } catch (Exception e) {
                log.warn("[Panel] Redis缓存失败", e);
            }
        }
        return panel;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean savePanel(String userId, String panelCode, String panelName, String panelConfig, boolean isDefault) {
        FeHomePanelPO panel = panelMapper.selectByPanelCode(panelCode, userId);

        if (panel == null) {
            panel = new FeHomePanelPO();
            panel.setPanelCode(panelCode);
            panel.setPanelName(panelName);
            panel.setPanelConfig(panelConfig);
            panel.setIsDefault(isDefault ? "1" : "0");
            panel.setUserId(userId);
            panel.setDelFlag("0");
            panel.setCreateBy(userId);
            panel.setCreateTime(LocalDateTime.now());
            panel.setUpdateBy(userId);
            panel.setUpdateTime(LocalDateTime.now());
            panel.setTenantCode("");
            panelMapper.insertPanel(panel);
        } else {
            panel.setPanelName(panelName);
            panel.setPanelConfig(panelConfig);
            if (isDefault) {
                panel.setIsDefault("1");
            }
            panel.setUpdateBy(userId);
            panel.setUpdateTime(LocalDateTime.now());
            panelMapper.updatePanel(panel);
        }

        if (isDefault) {
            panelMapper.setDefaultPanel(panel.getId(), userId);
        }

        try {
            redisTemplate.delete(PANEL_CACHE_KEY + panelCode + ":" + userId);
        } catch (Exception e) {
            log.warn("[Panel] 清除缓存失败", e);
        }

        return true;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean deletePanel(Long panelId, String userId) {
        boolean result = panelMapper.deletePanel(panelId, userId) > 0;
        if (result) {
            log.debug("[Panel] 删除面板成功 panelId={}, userId={}", panelId, userId);
        }
        return result;
    }

    public Map<String, Object> getPanelStats(String userId) {
        List<FeHomePanelPO> panels = panelMapper.selectByUserId(userId);
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalPanels", panels.size());
        stats.put("defaultPanel", panels.stream().filter(p -> "1".equals(p.getIsDefault())).findFirst().orElse(null));
        return stats;
    }
}
