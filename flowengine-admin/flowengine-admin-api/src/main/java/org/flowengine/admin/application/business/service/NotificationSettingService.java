package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.NotificationSetting;
import java.util.List;

/**
 * 通知设置服务接口
 */
public interface NotificationSettingService {
    List<NotificationSetting> list();
    List<NotificationSetting> listByConfigType(String configType);
    List<NotificationSetting> listEnabled();
    NotificationSetting getById(Long id);
    boolean save(NotificationSetting entity);
    boolean deleteById(Long id);
    boolean enable(Long id);
    boolean disable(Long id);
}
