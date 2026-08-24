package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.CheckInConfig;

import java.util.List;

/**
 * 考勤配置服务接口
 */
public interface CheckInConfigService {

    /**
     * 获取所有考勤配置
     */
    List<CheckInConfig> list();

    /**
     * 根据配置类型获取
     */
    List<CheckInConfig> listByType(String configType);

    /**
     * 获取已启用的配置
     */
    List<CheckInConfig> listEnabled();

    /**
     * 根据ID获取
     */
    CheckInConfig getById(Long id);

    /**
     * 保存（新增或更新）
     */
    boolean save(CheckInConfig entity);

    /**
     * 删除
     */
    boolean deleteById(Long id);
}
