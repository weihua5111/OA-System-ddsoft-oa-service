package org.flowengine.workflow.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 工作流模块OpenAPI配置
 */
@Configuration
public class WorkflowOpenApiConfig {

    @Bean
    public OpenAPI workflowOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("FlowEngine 工作流API")
                        .description("FlowEngine 企业级工作流平台 API文档")
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("chenweihua")
                                .email("support@flowengine.com")));
    }
}
