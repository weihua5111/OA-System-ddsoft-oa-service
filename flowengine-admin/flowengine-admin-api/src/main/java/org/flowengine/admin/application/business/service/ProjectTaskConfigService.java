package org.flowengine.admin.application.business.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.domain.model.business.entity.ProjectTaskConfig;
import org.flowengine.admin.infrastructure.business.mapper.ProjectTaskConfigMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 项目任务配置 服务实现
 *
 * @author ChenWeihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProjectTaskConfigService extends ServiceImpl<ProjectTaskConfigMapper, ProjectTaskConfig> {

    private final ProjectTaskConfigMapper projectTaskConfigMapper;

    /**
     * 根据配置类型查询
     */
    public List<ProjectTaskConfig> listByConfigType(String configType) {
        if (!StringUtils.hasText(configType)) {
            return list();
        }
        return projectTaskConfigMapper.selectByConfigType(configType);
    }

    /**
     * 查询已启动的配置
     */
    public List<ProjectTaskConfig> listEnabled() {
        return projectTaskConfigMapper.selectEnabled();
    }

    /**
     * 根据用户ID查询有效的配置
     */
    public List<ProjectTaskConfig> listByUserId(Long userId) {
        return projectTaskConfigMapper.selectByUserId(userId);
    }

    /**
     * 根据配置类型获取单个配置
     */
    public ProjectTaskConfig getByConfigType(String configType) {
        LambdaQueryWrapper<ProjectTaskConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ProjectTaskConfig::getConfigType, configType);
        wrapper.last("LIMIT 1");
        return getOne(wrapper);
    }

    /**
     * 获取任务配置
     */
    public ProjectTaskConfig getTaskConfig() {
        return getByConfigType(ProjectTaskConfig.CONFIG_TYPE_TASK);
    }

    /**
     * 获取项目配置
     */
    public ProjectTaskConfig getProjectConfig() {
        return getByConfigType(ProjectTaskConfig.CONFIG_TYPE_PROJECT);
    }

    /**
     * 保存或更新配置
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean saveConfig(ProjectTaskConfig config) {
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
     * 保存任务表单配置
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean saveTaskFormConfig(ProjectTaskConfig config) {
        config.setConfigType(ProjectTaskConfig.CONFIG_TYPE_TASK);
        return saveConfig(config);
    }

    /**
     * 保存项目表单配置
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean saveProjectFormConfig(ProjectTaskConfig config) {
        config.setConfigType(ProjectTaskConfig.CONFIG_TYPE_PROJECT);
        return saveConfig(config);
    }
}
