package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.LoginPageConfig;
import java.util.List;

/**
 * 登录页配置服务接口
 */
public interface LoginPageConfigService {
    List<LoginPageConfig> list();
    List<LoginPageConfig> listByConfigType(String configType);
    List<LoginPageConfig> listEnabled();
    LoginPageConfig getById(Long id);
    boolean save(LoginPageConfig entity);
    boolean deleteById(Long id);
    boolean enable(Long id);
    boolean disable(Long id);
}
