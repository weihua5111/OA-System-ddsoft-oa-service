package org.flowengine.admin.monitor;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot Admin Server 启动入口。
 *
 * <p>20260903-说明：独立部署进程（与 flowengine-server 分离），负责：
 * <ul>
 *   <li>暴露 Admin UI（默认 http://localhost:8848）</li>
 *   <li>接收 flowengine-server 等通过 {@code spring-boot-admin-starter-client}
 *       主动注册上来的客户端，并周期拉取 actuator 指标</li>
 *   <li>健康度/日志级别/JVM/线程/请求追踪等只读运维能力</li>
 * </ul>
 *
 * <p>故障域隔离原则：Admin 服务挂掉不影响业务进程；业务进程挂掉 Admin 仍能展示历史快照。
 */
@SpringBootApplication
public class MonitorAdminApplication {

    public static void main(String[] args) {
        SpringApplication.run(MonitorAdminApplication.class, args);
    }
}
