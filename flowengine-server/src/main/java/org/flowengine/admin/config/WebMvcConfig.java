package org.flowengine.admin.config;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.FileStorageUtils;
import org.springframework.context.annotation.DependsOn;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * FlowEngine 静态资源映射配置
 *
 * <p>2026-08-16 统一改造说明：</p>
 * <ul>
 *   <li>所有上传文件统一存储在 {@link FileStorageUtils#getBasePath()} 返回的固定根目录下，
 *       不再依赖 {@code ${user.dir}}。</li>
 *   <li>存储根目录解析优先级：{@code file.upload.path} → 环境变量 {@code FLOWENGINE_FILE_ROOT}
 *       → 按 OS 选择固定根（Windows: D:/flowengine/uploads/，Linux/Mac: /opt/flowengine/uploads/）。</li>
 *   <li>访问 URL 与磁盘目录一一对应：{@code /{module}/{yyyy-MM}/xxx.png}
 *       → {@code {basePath}/{module}/{yyyy-MM}/xxx.png}。</li>
 * </ul>
 *
 * @author 陈伟华
 */
@Slf4j
@Component
@DependsOn("fileStorageUtils")
public class WebMvcConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String basePath = FileStorageUtils.getBasePath();
        if (basePath == null) {
            return;
        }

        log.info("[WebMvcConfig] 配置静态资源映射，basePath={}", basePath);

        // 文件资源都实际落在 {basePath}/{module}/... 下，所以每个模块都要映射到各自目录。
        // 20261115-chenweihua：P0-05 已知风险接受（用户拍板暂缓）——filemanager 静态路径免登录直取，
        // 知道 UUID 可绕过单文件 ACL，UUID 不可枚举是当前唯一屏障。不能直接加登录校验：
        // 本项目 token 只走 header 不走 cookie，studio/菜单/IM 的 <img> 静态预览会大面积白图。
        // 彻底修复（签名 URL 或私有文件迁出静态目录）属跨模块重大重构，单独立项。
        // 决策与证据见 oa-web/docs/20261115-文件系统企业级功能加强优化清单.md §3 P0-05。
        registerModule(registry, basePath, FileStorageUtils.MODULE_FILEMANAGER);
        registerModule(registry, basePath, "files/im", "im");
        registerModule(registry, basePath, FileStorageUtils.MODULE_WORKFLOW);
        registerModule(registry, basePath, FileStorageUtils.MODULE_AVATAR);
        registerModule(registry, basePath, FileStorageUtils.MODULE_PDF);
        registerModule(registry, basePath, FileStorageUtils.MODULE_CAROUSEL);
        registerModule(registry, basePath, FileStorageUtils.MODULE_IM);
        registerModule(registry, basePath, FileStorageUtils.MODULE_FORM);
        registerModule(registry, basePath, FileStorageUtils.MODULE_ONLINEFORM);
        registerModule(registry, basePath, FileStorageUtils.MODULE_COMMUNITY);
        registerModule(registry, basePath, FileStorageUtils.MODULE_PERSONNEL);
        registerModule(registry, basePath, FileStorageUtils.MODULE_APP);
        registerModule(registry, basePath, FileStorageUtils.MODULE_WIKI);
        registerModule(registry, basePath, FileStorageUtils.MODULE_MEETING);
        registerModule(registry, basePath, FileStorageUtils.MODULE_OAPROJECT);
        registerModule(registry, basePath, FileStorageUtils.MODULE_EBOOK);
        registerModule(registry, basePath, FileStorageUtils.MODULE_NEWSCOLLECT);
        registerModule(registry, basePath, FileStorageUtils.MODULE_QUESTIONNAIRE);
        registerModule(registry, basePath, FileStorageUtils.MODULE_VOTE);
        registerModule(registry, basePath, FileStorageUtils.MODULE_HOME);
        registerModule(registry, basePath, FileStorageUtils.MODULE_PANEL);
        registerModule(registry, basePath, FileStorageUtils.MODULE_REPORT);
        registerModule(registry, basePath, FileStorageUtils.MODULE_LIBRARY);
        registerModule(registry, basePath, FileStorageUtils.MODULE_ATTENDANCE);
        registerModule(registry, basePath, FileStorageUtils.MODULE_CMS);
        registerModule(registry, basePath, FileStorageUtils.MODULE_NOTE);
        // 20261104-chenweihua 合同附件：上传落在 {basePath}/contract/{yyyy-MM}/，需映射才能被前端直接访问
        registerModule(registry, basePath, FileStorageUtils.MODULE_CONTRACT);
        // 20261123-chenweihua CRM 附件（任务详情相关附件）：上传落在 {basePath}/crm/{yyyy-MM}/，同理需静态映射
        registerModule(registry, basePath, FileStorageUtils.MODULE_CRM);
        registerModule(registry, basePath, FileStorageUtils.MODULE_COMMON);
        // 20261028-兼容层拆除：flowengine-appfa-compat 已删除，其 FaWebMvcConfig 的
        // /userfiles/** 静态映射随模块移除；存量 appfa 上传文件（旧 srjeeping 语义，
        // 磁盘 {base}/userfiles/...）迁移到主配置，避免存量图片 404。
        registerModule(registry, basePath, "userfiles", "userfiles");
    }

    private void registerModule(ResourceHandlerRegistry registry, String basePath, String module) {
        registerModule(registry, basePath, module, module);
    }

    private void registerModule(ResourceHandlerRegistry registry, String basePath, String patternModule, String locationModule) {
        registry.addResourceHandler("/" + patternModule + "/**")
                .addResourceLocations("file:" + basePath + locationModule + "/");
    }
}
