package org.flowengine.community.application.info.service;

import java.util.Map;

/**
 * 信息系统配置 Service
 *
 * @author flowengine
 * @since JDK 25
 */
public interface InfoSystemConfigService {

    /**
     * 读取所有配置
     *
     * @return Map<configKey, configValue>
     */
    Map<String, String> getAllConfig();

    /**
     * 保存配置（单个 key）
     *
     * @param configKey   配置键
     * @param configValue 配置值（JSON 字符串）
     * @param remark      配置说明
     */
    void saveConfig(String configKey, String configValue, String remark);
}
