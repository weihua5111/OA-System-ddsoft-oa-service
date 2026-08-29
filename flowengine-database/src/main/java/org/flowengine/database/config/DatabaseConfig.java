package org.flowengine.database.config;

import org.flowengine.common.mybatis.namegenerator.FullyQualifiedBeanNameGenerator;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Configuration;

/**
 * 数据库管理模块配置
 *
 * @author 陈伟华
 */
@Configuration
@MapperScan(value = "org.flowengine.database.mapper", nameGenerator = FullyQualifiedBeanNameGenerator.class)
public class DatabaseConfig {
    // MyBatis-Plus 配置通过 application.yml 统一管理
}
