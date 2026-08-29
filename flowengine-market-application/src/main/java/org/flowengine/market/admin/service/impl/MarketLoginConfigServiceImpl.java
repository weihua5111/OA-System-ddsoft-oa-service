package org.flowengine.market.admin.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.admin.domain.bo.MarketLoginConfigBo;
import org.flowengine.market.admin.domain.entity.MarketLoginConfig;
import org.flowengine.market.admin.mapper.MarketLoginConfigMapper;
import org.flowengine.market.admin.service.IMarketLoginConfigService;
import org.flowengine.common.core.utils.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 登录配置 Service实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MarketLoginConfigServiceImpl implements IMarketLoginConfigService {

    private final MarketLoginConfigMapper mapper;

    @Override
    public IPage<MarketLoginConfig> queryPageList(MarketLoginConfigBo bo) {
        LambdaQueryWrapper<MarketLoginConfig> wrapper = buildQueryWrapper(bo);
        wrapper.orderByAsc(MarketLoginConfig::getSortOrder)
                .orderByDesc(MarketLoginConfig::getCreateTime);
        Page<MarketLoginConfig> page = new Page<>(bo.getPageNum(), bo.getPageSize());
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public List<MarketLoginConfig> queryList(MarketLoginConfigBo bo) {
        LambdaQueryWrapper<MarketLoginConfig> wrapper = buildQueryWrapper(bo);
        wrapper.orderByAsc(MarketLoginConfig::getSortOrder)
                .orderByDesc(MarketLoginConfig::getCreateTime);
        return mapper.selectList(wrapper);
    }

    @Override
    public MarketLoginConfig getById(String id) {
        return mapper.selectById(id);
    }

    @Override
    public Boolean insert(MarketLoginConfigBo bo) {
        MarketLoginConfig entity = new MarketLoginConfig();
        entity.setSystemId(bo.getSystemId());
        entity.setConfigKey(bo.getConfigKey());
        entity.setConfigValue(bo.getConfigValue());
        entity.setConfigType(bo.getConfigType());
        entity.setSortOrder(bo.getSortOrder());
        entity.setStatus(bo.getStatus() != null ? bo.getStatus() : "1");
        entity.setCreateBy(getUsername());
        return mapper.insert(entity) > 0;
    }

    @Override
    public Boolean update(MarketLoginConfigBo bo) {
        MarketLoginConfig entity = mapper.selectById(bo.getId());
        if (entity == null) {
            return false;
        }
        entity.setSystemId(bo.getSystemId());
        entity.setConfigKey(bo.getConfigKey());
        entity.setConfigValue(bo.getConfigValue());
        entity.setConfigType(bo.getConfigType());
        entity.setSortOrder(bo.getSortOrder());
        entity.setStatus(bo.getStatus());
        entity.setUpdateBy(getUsername());
        return mapper.updateById(entity) > 0;
    }

    @Override
    public Boolean deleteById(String id) {
        return mapper.deleteById(id) > 0;
    }

    @Override
    public Boolean deleteByIds(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return true;
        }
        return mapper.deleteBatchIds(ids) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean chooseConfigs(String systemId, List<String> configIds) {
        if (StringUtils.isBlank(systemId)) {
            return false;
        }
        // 先将系统下所有配置设置为未选中
        LambdaQueryWrapper<MarketLoginConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MarketLoginConfig::getSystemId, systemId);
        List<MarketLoginConfig> allConfigs = mapper.selectList(wrapper);
        for (MarketLoginConfig config : allConfigs) {
            config.setConfigValue("0");
            mapper.updateById(config);
        }
        // 再将选中的配置设置为选中
        if (configIds != null && !configIds.isEmpty()) {
            for (String id : configIds) {
                MarketLoginConfig config = mapper.selectById(id);
                if (config != null) {
                    config.setConfigValue("1");
                    mapper.updateById(config);
                }
            }
        }
        return true;
    }

    private LambdaQueryWrapper<MarketLoginConfig> buildQueryWrapper(MarketLoginConfigBo bo) {
        LambdaQueryWrapper<MarketLoginConfig> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.isNotBlank(bo.getSystemId())) {
            wrapper.eq(MarketLoginConfig::getSystemId, bo.getSystemId());
        }
        if (StringUtils.isNotBlank(bo.getConfigKey())) {
            wrapper.eq(MarketLoginConfig::getConfigKey, bo.getConfigKey());
        }
        if (StringUtils.isNotBlank(bo.getConfigType())) {
            wrapper.eq(MarketLoginConfig::getConfigType, bo.getConfigType());
        }
        if (StringUtils.isNotBlank(bo.getStatus())) {
            wrapper.eq(MarketLoginConfig::getStatus, bo.getStatus());
        }
        return wrapper;
    }

    private String getUsername() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "system";
        }
    }
}
