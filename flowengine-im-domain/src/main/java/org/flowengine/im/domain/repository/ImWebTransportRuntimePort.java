package org.flowengine.im.domain.repository;

import java.util.Map;

/**
 * WebTransport 服务端运行态端口（第二十波 im9 端口化）。
 *
 * <p>应用层此前直接注入 {@code org.flowengine.infrastructure.im.config.ImWebTransportServerBootstrap}
 * 读取 QUIC 监听运行态。端口只收纯 JDK 签名方法；枚举不上端口，按 name 字符串透出，
 * 与既有 REST 响应口径逐字一致（应用层 switch 的枚举映射改按同名字符串分支，
 * 分支集合与原枚举常量一一对应）。真源 {@code RuntimeStatus} 枚举留在 bootstrap 不动。</p>
 */
public interface ImWebTransportRuntimePort {

    /** 真实 QUIC 监听是否在跑。 */
    boolean isRuntimeReady();

    /** webtransport4j 是否在 classpath。 */
    boolean isLibraryPresent();

    /** 运行态枚举名（RUNNING / STARTING / CERT_MISSING / LIBRARY_MISSING / FAILED / DISABLED）。 */
    String getStatusName();

    /** 运行统计（键值口径与实现类一致）。 */
    Map<String, Object> getStats();
}
