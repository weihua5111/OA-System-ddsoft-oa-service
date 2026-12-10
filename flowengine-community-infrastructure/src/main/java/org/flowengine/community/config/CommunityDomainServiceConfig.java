package org.flowengine.community.config;

import org.flowengine.community.domain.repository.community.ArticleRepository;
import org.flowengine.community.domain.repository.community.CommentRepository;
import org.flowengine.community.domain.service.community.CommunityDomainService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 社区领域服务装配。
 *
 * <p>领域层按 ADR-0006 不带 Spring stereotype， bean 由基础设施侧声明。
 */
@Configuration
public class CommunityDomainServiceConfig {

    @Bean
    public CommunityDomainService communityDomainService(
            ArticleRepository articleRepository, CommentRepository commentRepository) {
        return new CommunityDomainService(articleRepository, commentRepository);
    }
}