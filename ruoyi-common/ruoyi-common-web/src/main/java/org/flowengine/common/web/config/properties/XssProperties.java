package org.flowengine.common.web.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * xss过滤 配置属性
 *
 * @author 陈伟华
 */
@Data
@ConfigurationProperties(prefix = "xss")
public class XssProperties {

    /**
     * Xss开关
     */
    private Boolean enabled;

    /**
     * 排除路径
     */
    private List<String> excludeUrls = new ArrayList<>();

    /**
     * XSS 清理模式
     * <ul>
     *   <li>strict - 严格模式，仅保留基础文本格式</li>
     *   <li>normal - 普通模式，允许常见安全标签（默认）</li>
     *   <li>rich - 富文本模式，允许富文本编辑器标签</li>
     * </ul>
     */
    private String mode = XssConstants.XSS_MODE_NORMAL;

    /**
     * 是否启用日志记录
     */
    private Boolean logEnabled = false;

    /**
     * 启用文件上传文件名清理
     */
    private Boolean sanitizeFilename = true;

    /**
     * 启用 JSON 请求体清理
     */
    private Boolean sanitizeJson = true;

    /**
     * 默认构造函数，添加常用排除路径
     */
    public XssProperties() {
        // 默认排除路径
        excludeUrls.add("/static/**");
        excludeUrls.add("/public/**");
        excludeUrls.add("/css/**");
        excludeUrls.add("/js/**");
        excludeUrls.add("/images/**");
        excludeUrls.add("/favicon.ico");
        excludeUrls.add("/swagger-ui/**");
        excludeUrls.add("/v3/api-docs/**");
        excludeUrls.add("/doc.html");
    }
}
