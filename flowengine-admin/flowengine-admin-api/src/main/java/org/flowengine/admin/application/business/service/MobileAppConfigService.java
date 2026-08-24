package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.MobileAppConfig;

/**
 * 移动端整体配置服务（单例）
 *
 * @author 陈伟华
 */
public interface MobileAppConfigService {

    MobileAppConfig get();

    boolean save(MobileAppConfig entity);
}