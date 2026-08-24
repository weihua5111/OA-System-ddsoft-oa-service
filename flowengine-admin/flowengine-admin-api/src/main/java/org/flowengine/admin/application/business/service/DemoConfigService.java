package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.DemoConfig;

/**
 * 演示模式配置服务接口
 */
public interface DemoConfigService {

    /**
     * 获取演示模式配置
     */
    DemoConfig getConfig();

    /**
     * 获取所有演示配置
     */
    java.util.List<DemoConfig> list();

    /**
     * 根据ID获取
     */
    DemoConfig getById(Long id);

    /**
     * 保存（新增或更新）
     */
    boolean save(DemoConfig entity);

    /**
     * 删除
     */
    boolean deleteById(Long id);

    /**
     * 启用演示模式
     */
    boolean enable(Long id);

    /**
     * 禁用演示模式
     */
    boolean disable(Long id);

    /**
     * 检查是否启用演示模式
     */
    boolean isEnabled();
}
