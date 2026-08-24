package org.flowengine.common.core.service;

/**
 * Config service interface
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface ConfigService {
    String selectConfigByKey(String configKey);
}
