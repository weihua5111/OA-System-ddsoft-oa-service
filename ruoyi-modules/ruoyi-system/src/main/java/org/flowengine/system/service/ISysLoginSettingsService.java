package org.flowengine.system.service;

import org.flowengine.system.domain.bo.LoginSettingsBo;
import org.flowengine.system.domain.bo.LoginTemplateConfigBo;
import org.flowengine.system.domain.vo.LoginSettingsVo;
import org.flowengine.system.domain.vo.LoginTemplateConfigVo;

/**
 * 登录页面设置 Service
 *
 * @author 陈伟华
 * @date 2026-08-12
 */
public interface ISysLoginSettingsService {

    /**
     * 获取当前登录页设置
     * <p>数据库无记录或 JSON 解析失败时返回默认值兜底</p>
     */
    LoginSettingsVo getLoginSettings();

    /**
     * 保存登录页设置（整体覆盖）
     * <p>内部自动刷新缓存，无需手动清缓存</p>
     */
    void saveLoginSettings(LoginSettingsBo bo);

    /**
     * 获取单个模板配置
     */
    LoginTemplateConfigVo getTemplateConfig(String templateId);

    /**
     * 保存单个模板配置
     */
    void saveTemplateConfig(String templateId, LoginTemplateConfigBo bo);

    /**
     * 重置为默认设置
     * <p>将 sys_config 中对应的 configValue 清空，使 getSettings() 返回默认值</p>
     */
    void resetToDefault();
}
