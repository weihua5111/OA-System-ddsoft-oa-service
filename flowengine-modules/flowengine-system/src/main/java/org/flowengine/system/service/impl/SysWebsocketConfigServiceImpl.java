package org.flowengine.system.service.impl;

import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.MapstructUtils;
import org.flowengine.system.domain.SysWebsocketConfig;
import org.flowengine.system.domain.bo.SysWebsocketConfigBo;
import org.flowengine.system.domain.vo.SysWebsocketConfigVo;
import org.flowengine.system.mapper.SysWebsocketConfigMapper;
import org.flowengine.system.service.ISysWebsocketConfigService;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WebSocket限流配置 服务层实现
 *
 * @author 陈伟华
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class SysWebsocketConfigServiceImpl implements ISysWebsocketConfigService {

    private final SysWebsocketConfigMapper baseMapper;

    /**
     * 内存缓存配置值，避免频繁查库
     */
    private static final ConcurrentHashMap<String, Integer> configCache = new ConcurrentHashMap<>();

    /**
     * 缓存命名空间
     */
    private static final String CACHE_NAME = "websocket:config:";

    /**
     * 查询所有WebSocket限流配置
     */
    @Override
    public List<SysWebsocketConfigVo> selectWebsocketConfigList() {
        LambdaQueryWrapper<SysWebsocketConfig> lqw = Wrappers.lambdaQuery();
        lqw.orderByAsc(SysWebsocketConfig::getId);
        return baseMapper.selectVoList(lqw);
    }

    /**
     * 新增WebSocket限流配置
     */
    @Override
    public int insertWebsocketConfig(SysWebsocketConfigBo bo) {
        // 校验配置键是否已存在
        LambdaQueryWrapper<SysWebsocketConfig> lqw = Wrappers.lambdaQuery();
        lqw.eq(SysWebsocketConfig::getConfigKey, bo.getConfigKey());
        if (baseMapper.selectCount(lqw) > 0) {
            throw new RuntimeException("配置键已存在");
        }
        SysWebsocketConfig config = MapstructUtils.convert(bo, SysWebsocketConfig.class);
        if (config == null) {
            return 0;
        }
        return baseMapper.insert(config);
    }

    /**
     * 根据ID查询配置
     */
    @Override
    public SysWebsocketConfigVo selectWebsocketConfigById(Long id) {
        return baseMapper.selectVoById(id);
    }

    /**
     * 根据配置键查询配置
     */
    @Cacheable(cacheNames = CACHE_NAME, key = "#configKey")
    @Override
    public SysWebsocketConfigVo selectWebsocketConfigByKey(String configKey) {
        LambdaQueryWrapper<SysWebsocketConfig> lqw = Wrappers.lambdaQuery();
        lqw.eq(SysWebsocketConfig::getConfigKey, configKey);
        return baseMapper.selectVoOne(lqw);
    }

    /**
     * 修改配置
     */
    @CacheEvict(cacheNames = CACHE_NAME, allEntries = true)
    @Override
    public int updateWebsocketConfig(SysWebsocketConfigBo bo) {
        SysWebsocketConfig config = MapstructUtils.convert(bo, SysWebsocketConfig.class);
        if (config == null) {
            return 0;
        }
        int rows = baseMapper.updateById(config);
        if (rows > 0) {
            // 更新内存缓存
            refreshConfigCache();
        }
        return rows;
    }

    /**
     * 重置配置为默认值
     */
    @CacheEvict(cacheNames = CACHE_NAME, allEntries = true)
    @Override
    public int resetWebsocketConfig(Long id) {
        SysWebsocketConfig config = baseMapper.selectById(id);
        if (config == null || config.getDefaultValue() == null) {
            return 0;
        }
        SysWebsocketConfig update = new SysWebsocketConfig();
        update.setId(id);
        update.setConfigValue(config.getDefaultValue());
        int rows = baseMapper.updateById(update);
        if (rows > 0) {
            refreshConfigCache();
        }
        return rows;
    }

    /**
     * 重置所有配置为默认值
     */
    @CacheEvict(cacheNames = CACHE_NAME, allEntries = true)
    @Override
    public int resetAllWebsocketConfig() {
        List<SysWebsocketConfig> configs = baseMapper.selectList(null);
        if (configs == null || configs.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (SysWebsocketConfig config : configs) {
            if (ObjectUtil.isNotNull(config.getDefaultValue())) {
                SysWebsocketConfig update = new SysWebsocketConfig();
                update.setId(config.getId());
                update.setConfigValue(config.getDefaultValue());
                baseMapper.updateById(update);
                count++;
            }
        }
        refreshConfigCache();
        return count;
    }

    /**
     * 刷新配置缓存
     */
    @Override
    public void refreshConfigCache() {
        configCache.clear();
        List<SysWebsocketConfig> configs = baseMapper.selectList(null);
        if (configs != null) {
            for (SysWebsocketConfig config : configs) {
                if (config.getConfigKey() != null && config.getConfigValue() != null) {
                    configCache.put(config.getConfigKey(), config.getConfigValue().intValue());
                }
            }
        }
        log.info("[WebSocket限流] 配置已刷新到缓存: {}", configCache);
    }

    /**
     * 获取配置值（供限流器使用）
     */
    @Override
    public int getConfigValue(String configKey, int defaultValue) {
        Integer value = configCache.get(configKey);
        if (value != null) {
            return value;
        }
        // 缓存未命中，从数据库加载
        SysWebsocketConfigVo config = selectWebsocketConfigByKey(configKey);
        if (config != null && config.getConfigValue() != null) {
            int intValue = config.getConfigValue().intValue();
            configCache.put(configKey, intValue);
            return intValue;
        }
        return defaultValue;
    }

}
