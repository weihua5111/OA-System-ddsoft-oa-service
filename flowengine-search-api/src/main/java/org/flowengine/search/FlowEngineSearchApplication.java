package org.flowengine.search;

import org.flowengine.common.mybatis.namegenerator.FullyQualifiedBeanNameGenerator;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * FlowEngine Search 搜索模块启动类
 *
 * @author 陈伟华
 */
@EnableAsync
@EnableScheduling
@SpringBootApplication(scanBasePackages = {"org.flowengine.search", "org.flowengine"})
@MapperScan(value = "org.flowengine.search.infrastructure.search.mapper", nameGenerator = FullyQualifiedBeanNameGenerator.class)
public class FlowEngineSearchApplication {

    public static void main(String[] args) {
        SpringApplication.run(FlowEngineSearchApplication.class, args);
    }
}
