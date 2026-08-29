package org.flowengine.common.doc.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import org.flowengine.common.doc.config.properties.SpringDocProperties;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 接口文档配置
 * 基于 SpringDoc 3.x 重写
 *
 * @author 陈伟华
 */
@AutoConfiguration
@EnableConfigurationProperties(SpringDocProperties.class)
@ConditionalOnProperty(name = "springdoc.api-docs.enabled", havingValue = "true", matchIfMissing = true)
public class SpringDocConfig {

    /**
     * 创建默认 OpenAPI 配置
     */
    @Bean
    @ConditionalOnMissingBean(OpenAPI.class)
    public OpenAPI openApi(SpringDocProperties properties) {
        OpenAPI openApi = new OpenAPI();
        SpringDocProperties.InfoProperties infoProperties = properties.getInfo();
        Info info = convertInfo(infoProperties);
        openApi.info(info);
        if (properties.getExternalDocs() != null) {
            openApi.externalDocs(properties.getExternalDocs());
        }
        if (properties.getTags() != null && !properties.getTags().isEmpty()) {
            openApi.tags(properties.getTags());
        }
        if (properties.getPaths() != null) {
            openApi.paths(properties.getPaths());
        }
        if (properties.getComponents() != null) {
            openApi.components(properties.getComponents());
            // 添加全局安全配置
            Set<String> keySet = properties.getComponents().getSecuritySchemes().keySet();
            if (keySet != null && !keySet.isEmpty()) {
                List<SecurityRequirement> list = new ArrayList<>();
                SecurityRequirement securityRequirement = new SecurityRequirement();
                keySet.forEach(securityRequirement::addList);
                list.add(securityRequirement);
                openApi.security(list);
            }
        }
        return openApi;
    }

    /**
     * 创建默认分组 OpenAPI
     */
    @Bean
    @ConditionalOnMissingBean(GroupedOpenApi.class)
    public GroupedOpenApi defaultGroupedOpenApi() {
        return GroupedOpenApi.builder()
                .group("default")
                .packagesToScan("org.flowengine.admin.web", "org.flowengine.community.web")
                .build();
    }

    /**
     * 转换 Info 配置
     */
    private Info convertInfo(SpringDocProperties.InfoProperties infoProperties) {
        Info info = new Info();
        if (infoProperties == null) {
            return info;
        }
        info.setTitle(infoProperties.getTitle());
        info.setDescription(infoProperties.getDescription());
        if (infoProperties.getContact() != null) {
            info.setContact(convertContact(infoProperties.getContact()));
        }
        if (infoProperties.getLicense() != null) {
            info.setLicense(convertLicense(infoProperties.getLicense()));
        }
        info.setVersion(infoProperties.getVersion());
        return info;
    }

    private Contact convertContact(SpringDocProperties.ContactProperties contact) {
        if (contact == null) {
            return null;
        }
        Contact c = new Contact();
        c.setName(contact.getName());
        c.setUrl(contact.getUrl());
        c.setEmail(contact.getEmail());
        return c;
    }

    private License convertLicense(SpringDocProperties.LicenseProperties license) {
        if (license == null) {
            return null;
        }
        License l = new License();
        l.setName(license.getName());
        l.setUrl(license.getUrl());
        l.setIdentifier(license.getIdentifier());
        return l;
    }

}
