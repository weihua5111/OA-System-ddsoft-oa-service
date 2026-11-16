package org.flowengine.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.info.BuildProperties;
import org.springframework.stereotype.Component;
@Component
public class BuildFingerprintLogger implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BuildFingerprintLogger.class);

    private final ObjectProvider<BuildProperties> buildProperties;

    public BuildFingerprintLogger(ObjectProvider<BuildProperties> buildProperties) {
        this.buildProperties = buildProperties;
    }

    @Override
    public void run(ApplicationArguments args) {
        BuildProperties properties = buildProperties.getIfAvailable();
        if (properties == null) {
            log.warn("[DDSoft][build] build-info 未生成，version=unknown；请确认 spring-boot-maven-plugin 已执行 build-info goal");
            return;
        }
        log.info("[DDSoft][build] version={} artifact={} name={} time={} :: LicenseRef-DDSoft-2.2 / 广东思软信息科技有限公司",
                properties.getVersion(), properties.getArtifact(), properties.getName(), properties.getTime());
    }
}
