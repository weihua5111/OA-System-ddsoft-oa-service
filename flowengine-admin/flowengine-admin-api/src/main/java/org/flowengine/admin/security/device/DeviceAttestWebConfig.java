package org.flowengine.admin.security.device;

import org.flowengine.admin.application.business.service.DeviceAttestService;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 设备准入拦截器注册（20261121-chenweihua）。
 *
 * <p>order=1 表示排在 SaInterceptor（order=0）之后：先判登录，再判设备，
 * 未登录请求优先得到 401 而不是设备验签错误，便于前端既有静默续期链路工作。
 */
@Configuration
public class DeviceAttestWebConfig implements WebMvcConfigurer {

    private final DeviceAttestService deviceAttestService;
    private final DeviceAttestProperties properties;

    public DeviceAttestWebConfig(DeviceAttestService deviceAttestService, DeviceAttestProperties properties) {
        this.deviceAttestService = deviceAttestService;
        this.properties = properties;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new DeviceAttestInterceptor(deviceAttestService, properties))
            .addPathPatterns("/**")
            .order(1);
    }
}
