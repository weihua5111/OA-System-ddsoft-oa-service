package org.flowengine.panel.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import org.flowengine.common.json.utils.JsonUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.flowengine.common.result.PageResult;
import org.flowengine.panel.domain.bo.PanelConfigBo;
import org.flowengine.panel.domain.entity.PanelConfig;
import org.flowengine.panel.domain.entity.PanelItem;
import org.flowengine.panel.domain.vo.PanelConfigVo;
import org.flowengine.panel.domain.vo.PanelItemVo;
import org.flowengine.panel.mapper.PanelConfigMapper;
import org.flowengine.panel.mapper.PanelItemMapper;
import org.flowengine.panel.service.IPanelConfigService;
import org.flowengine.panel.service.PanelCacheService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * 面板配置Service实现
 *
 * @author 陈伟华
 */
@Service
public class PanelConfigServiceImpl implements IPanelConfigService {

    private final PanelConfigMapper baseMapper;
    private final PanelItemMapper panelItemMapper;
    private final PanelCacheService panelCacheService;

    public PanelConfigServiceImpl(PanelConfigMapper baseMapper,
                                  PanelItemMapper panelItemMapper,
                                  PanelCacheService panelCacheService) {
        this.baseMapper = baseMapper;
        this.panelItemMapper = panelItemMapper;
        this.panelCacheService = panelCacheService;
    }

    @Override
    public PageResult<PanelConfigVo> selectPagePanelConfigList(PanelConfigBo bo) {
        return baseMapper.selectPagePanelConfigList(bo);
    }

    @Override
    public PanelConfigVo selectPanelConfigById(String id) {
        return baseMapper.selectPanelConfigById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertPanelConfig(PanelConfig panelConfig) {
        if (panelConfig.getId() == null) {
            panelConfig.setId(IdUtil.fastSimpleUUID());
        }
        // 如果是默认面板，清除其他默认
        if (panelConfig.getDefaultFlag() != null && panelConfig.getDefaultFlag() == 1) {
            clearUserDefaultPanels(panelConfig.getUserId());
        }
        int result = baseMapper.insert(panelConfig);
        if (result > 0 && panelConfig.getUserId() != null) {
            panelCacheService.evictUserPanel(panelConfig.getUserId());
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updatePanelConfig(PanelConfig panelConfig) {
        // 如果是默认面板，清除其他默认
        if (panelConfig.getDefaultFlag() != null && panelConfig.getDefaultFlag() == 1) {
            clearUserDefaultPanels(panelConfig.getUserId());
        }
        int result = baseMapper.updateById(panelConfig);
        if (result > 0 && panelConfig.getUserId() != null) {
            panelCacheService.evictUserPanel(panelConfig.getUserId());
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deletePanelConfigById(String id) {
        PanelConfig config = baseMapper.selectById(id);
        int result = baseMapper.deleteById(id);
        if (result > 0 && config != null && config.getUserId() != null) {
            panelCacheService.evictUserPanel(config.getUserId());
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deletePanelConfigByIds(List<String> ids) {
        List<PanelConfig> configs = baseMapper.selectBatchIds(ids);
        int result = baseMapper.deleteBatchIds(ids);
        if (result > 0 && CollUtil.isNotEmpty(configs)) {
            configs.stream()
                    .map(PanelConfig::getUserId)
                    .filter(Objects::nonNull)
                    .distinct()
                    .forEach(panelCacheService::evictUserPanel);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String copyPanelConfig(String id, Long userId) {
        PanelConfig original = baseMapper.selectById(id);
        if (original == null) {
            throw new RuntimeException("面板配置不存在");
        }
        PanelConfig copy = BeanUtil.copyProperties(original, PanelConfig.class);
        copy.setId(IdUtil.fastSimpleUUID());
        copy.setConfigName(original.getConfigName() + "_副本");
        copy.setConfigCode(original.getConfigCode() + "_" + System.currentTimeMillis());
        copy.setUserId(userId);
        copy.setDefaultFlag(0);
        copy.setCreateBy(null);
        copy.setCreateTime(null);
        copy.setUpdateBy(null);
        copy.setUpdateTime(null);
        baseMapper.insert(copy);

        // 复制面板项
        List<PanelItem> originalItems = panelItemMapper.selectList(
                Wrappers.<PanelItem>lambdaQuery().eq(PanelItem::getConfigId, id));
        if (CollUtil.isNotEmpty(originalItems)) {
            for (PanelItem item : originalItems) {
                PanelItem itemCopy = BeanUtil.copyProperties(item, PanelItem.class);
                itemCopy.setId(IdUtil.fastSimpleUUID());
                itemCopy.setConfigId(copy.getId());
                itemCopy.setCreateBy(null);
                itemCopy.setCreateTime(null);
                itemCopy.setUpdateBy(null);
                itemCopy.setUpdateTime(null);
                panelItemMapper.insert(itemCopy);
            }
        }
        return copy.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int setDefaultPanel(String id, Long userId) {
        clearUserDefaultPanels(userId);
        PanelConfig config = new PanelConfig();
        config.setId(id);
        config.setDefaultFlag(1);
        int result = baseMapper.updateById(config);
        if (result > 0 && userId != null) {
            panelCacheService.evictUserPanel(userId);
        }
        return result;
    }

    @Override
    public PanelConfig getEffectivePanel(Long userId, Integer configType) {
        // 先从缓存获取
        if (userId != null) {
            PanelConfig cached = panelCacheService.getUserPanel(userId);
            if (cached != null && cached.getConfigType().equals(configType)) {
                return cached;
            }
        }
        // 查询个人面板
        PanelConfig userPanel = baseMapper.selectUserDefaultPanel(userId);
        if (userPanel != null && userPanel.getConfigType().equals(configType)) {
            if (userId != null) {
                panelCacheService.setUserPanel(userId, userPanel);
            }
            return userPanel;
        }
        // 查询公共面板
        PanelConfig publicPanel = baseMapper.selectPublicDefaultPanel(configType);
        if (publicPanel != null) {
            if (userId != null) {
                panelCacheService.setUserPanel(userId, publicPanel);
            }
            return publicPanel;
        }
        // 查询该用户该类型的任意面板
        PanelConfig effectivePanel = baseMapper.selectEffectivePanel(userId, configType);
        return effectivePanel;
    }

    @Override
    public Map<String, Object> getPanelWithItems(String id) {
        PanelConfigVo config = baseMapper.selectPanelConfigById(id);
        List<PanelItemVo> items = panelItemMapper.selectPanelItemListByConfigId(id);
        Map<String, Object> result = new HashMap<>();
        result.put("config", config);
        result.put("items", items);
        return result;
    }

    @Override
    public String exportPanelConfig(String id) {
        Map<String, Object> data = getPanelWithItems(id);
        return JsonUtils.toJsonString(data);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> importPanelConfig(String panelConfigJson, Long userId) {
        Map<String, Object> result = new HashMap<>();
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> data = JsonUtils.parseObject(panelConfigJson, Map.class);
            @SuppressWarnings("unchecked")
            PanelConfigVo configVo = JsonUtils.parseObject(JsonUtils.toJsonString(data.get("config")), PanelConfigVo.class);
            @SuppressWarnings("unchecked")
            List<PanelItemVo> items = JsonUtils.parseArray(JsonUtils.toJsonString(data.get("items")), PanelItemVo.class);

            // 创建新面板
            PanelConfig newConfig = BeanUtil.copyProperties(configVo, PanelConfig.class);
            newConfig.setId(IdUtil.fastSimpleUUID());
            newConfig.setConfigCode(configVo.getConfigCode() + "_" + System.currentTimeMillis());
            newConfig.setUserId(userId);
            newConfig.setDefaultFlag(0);
            newConfig.setCreateBy(null);
            newConfig.setCreateTime(null);
            newConfig.setUpdateBy(null);
            newConfig.setUpdateTime(null);
            baseMapper.insert(newConfig);

            // 创建面板项
            if (CollUtil.isNotEmpty(items)) {
                for (PanelItemVo itemVo : items) {
                    PanelItem item = BeanUtil.copyProperties(itemVo, PanelItem.class);
                    item.setId(IdUtil.fastSimpleUUID());
                    item.setConfigId(newConfig.getId());
                    item.setCreateBy(null);
                    item.setCreateTime(null);
                    item.setUpdateBy(null);
                    item.setUpdateTime(null);
                    panelItemMapper.insert(item);
                }
            }
            result.put("success", true);
            result.put("configId", newConfig.getId());
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "导入失败: " + e.getMessage());
        }
        return result;
    }

    private void clearUserDefaultPanels(Long userId) {
        LambdaQueryWrapper<PanelConfig> wrapper = Wrappers.<PanelConfig>lambdaQuery()
                .eq(PanelConfig::getUserId, userId)
                .eq(PanelConfig::getDefaultFlag, 1);
        PanelConfig config = new PanelConfig();
        config.setDefaultFlag(0);
        baseMapper.update(config, wrapper);
    }
}
