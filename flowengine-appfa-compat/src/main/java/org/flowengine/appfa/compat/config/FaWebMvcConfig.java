package org.flowengine.appfa.compat.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Locale;

/**
 * 20261027-chenweihua-appfa兼容层静态资源映射。
 * 旧后台上传目录 userfiles 经 {base}/userfiles 直访（appfa 相对路径 /userfiles/xxx + vite /userfiles 代理）。
 * oa-service 既有 WebMvcConfig 只映射模块目录，没有 userfiles——这里补上，路径口径与
 * FaUploadController.userfilesRoot 同源（同一个 file.upload.path 解析规则）。
 */
@Slf4j
@Configuration
public class FaWebMvcConfig implements WebMvcConfigurer {

    @Value("${file.upload.path:${FLOWENGINE_FILE_ROOT:}}")
    private String fileRoot;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String root = resolveRoot();
        log.info("[FaWebMvcConfig] userfiles 静态映射 /userfiles/** -> file:{}", root);
        registry.addResourceHandler("/userfiles/**")
            .addResourceLocations("file:" + root);
        // appfa 部分组件拼 API_BASE_URL(含/fa上下文) + 相对图片路径（如 MessageItem 头像），
        // 同一目录再挂一个 /fa/userfiles 出口，两种拼法都能命中
        registry.addResourceHandler("/fa/userfiles/**")
            .addResourceLocations("file:" + root);
    }

    private String resolveRoot() {
        String base = fileRoot == null || fileRoot.isBlank()
            ? (System.getProperty("os.name", "").toLowerCase(Locale.ENGLISH).contains("win")
                ? "D:/flowengine/uploads/" : "/opt/flowengine/uploads/")
            : fileRoot;
        base = base.replace('\\', '/');
        if (!base.endsWith("/")) {
            base = base + "/";
        }
        return base + "userfiles/";
    }
}
