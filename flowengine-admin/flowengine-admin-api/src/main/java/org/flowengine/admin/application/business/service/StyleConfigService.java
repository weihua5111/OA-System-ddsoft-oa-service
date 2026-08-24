package org.flowengine.admin.application.business.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.domain.model.business.entity.StyleConfig;
import org.flowengine.admin.infrastructure.business.mapper.StyleConfigMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 样式配置 服务实现
 *
 * @author ChenWeihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StyleConfigService extends ServiceImpl<StyleConfigMapper, StyleConfig> {

    private final StyleConfigMapper styleConfigMapper;

    /**
     * 根据配置类型查询
     */
    public List<StyleConfig> listByConfigType(String configType) {
        if (!StringUtils.hasText(configType)) {
            return list();
        }
        return styleConfigMapper.selectByConfigType(configType);
    }

    /**
     * 查询已启动的配置
     */
    public List<StyleConfig> listEnabled() {
        return styleConfigMapper.selectEnabled();
    }

    /**
     * 根据用户ID查询有效的样式配置
     */
    public List<StyleConfig> listByUserId(Long userId) {
        return styleConfigMapper.selectByUserId(userId);
    }

    /**
     * 根据配置类型获取单个配置
     */
    public StyleConfig getByConfigType(String configType) {
        LambdaQueryWrapper<StyleConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StyleConfig::getConfigType, configType);
        wrapper.eq(StyleConfig::getEnabled, StyleConfig.ENABLED);
        wrapper.last("LIMIT 1");
        return getOne(wrapper);
    }

    /**
     * 保存或更新配置
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean saveConfig(StyleConfig config) {
        if (config.getId() != null) {
            return updateById(config);
        }
        return save(config);
    }

    /**
     * 根据ID删除配置
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteByConfigId(Long id) {
        return removeById(id);
    }

    /**
     * 批量删除配置
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteByIds(List<Long> ids) {
        return removeByIds(ids);
    }

    /**
     * 获取皮肤配置
     */
    public StyleConfig getSkinConfig() {
        return getByConfigType(StyleConfig.CONFIG_TYPE_SKIN);
    }

    /**
     * 获取流程样式配置
     */
    public StyleConfig getFlowStyleConfig() {
        return getByConfigType(StyleConfig.CONFIG_TYPE_FLOW);
    }

    /**
     * 获取工作台样式配置
     */
    public StyleConfig getWorkStyleConfig() {
        return getByConfigType(StyleConfig.CONFIG_TYPE_WORK);
    }

    /**
     * 获取菜单折叠样式配置
     */
    public StyleConfig getMenuStyleConfig() {
        return getByConfigType(StyleConfig.CONFIG_TYPE_MENU);
    }
}
