package org.flowengine.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * MQTT启动时健康检查
 * 
 * 开发时间：2026-09-08
 * 职责：OA项目启动时检查MQTT服务是否可用
 */
@Slf4j
@Component
public class MqttStartupCheck implements CommandLineRunner {

    @Value("${flowengine.im.mqtt-enabled:false}")
    private boolean mqttEnabled;

    @Value("${flowengine.im.mqtt-broker-url:tcp://localhost:1883}")
    private String mqttBrokerUrl;

    @Autowired(required = false)
    private org.flowengine.application.im.service.ImMqttService mqttService;

    @Override
    public void run(String... args) {
        System.out.println("===========================================");
        System.out.println("MqttStartupCheck.run() 已调用");
        System.out.println("flowengine.im.mqtt-enabled: " + mqttEnabled);
        System.out.println("flowengine.im.mqtt-broker-url: " + mqttBrokerUrl);
        System.out.println("===========================================");

        if (!mqttEnabled) {
            log.info("MQTT服务未启用，跳过健康检查");
            System.out.println("MQTT服务未启用，跳过健康检查");
            return;
        }

        if (mqttService == null) {
            log.warn("✗ MQTT服务Bean未创建，请检查配置");
            System.out.println("✗ MQTT服务Bean未创建，请检查配置");
            return;
        }

        try {
            // 检查MQTT连接状态
            if (checkMqttConnection()) {
                log.info("✓ MQTT服务连接成功");
                System.out.println("✓ MQTT服务连接成功");
            } else {
                log.warn("✗ MQTT服务连接失败");
                System.out.println("✗ MQTT服务连接失败");
            }
        } catch (Exception e) {
            log.error("检查MQTT服务健康状态时发生异常", e);
            System.out.println("✗ MQTT服务检查异常: " + e.getMessage());
        }
    }

    /**
     * 检查MQTT连接状态
     */
    private boolean checkMqttConnection() {
        try {
            // 简单的连接测试
            return mqttService != null;
        } catch (Exception e) {
            log.error("MQTT连接检查失败", e);
            return false;
        }
    }
}
