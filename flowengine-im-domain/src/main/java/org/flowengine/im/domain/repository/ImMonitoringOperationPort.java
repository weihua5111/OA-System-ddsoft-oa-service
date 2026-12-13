package org.flowengine.im.domain.repository;

import java.util.List;

/**
 * IM 监控关系持久化端口（第二十波 im9 端口化）。
 *
 * <p>应用层此前直接注入 {@code org.flowengine.infrastructure.im.service.ImMonitoringOperationDomainService}，
 * 只用到三个方法（添加 / 移除 / 兜底读取监控对象 ID）。实现类返回的
 * {@code MonitoringOperationDTO} / {@code MonitoringSessionDTO} 住在 {@code flowengine-im-api}
 * （包名 {@code org.flowengine.im.application.dto}），而 {@code im-api → im-domain} 已有依赖，
 * domain 反向引用即成环，故端口不暴露 DTO：</p>
 * <ul>
 *   <li>写入两法的 DTO 返回值在应用层被整体丢弃（调用方只在 try/catch 里判断是否抛异常），
 *       端口收敛为 {@code void}，异常口径一字未改；</li>
 *   <li>列表法收敛为「已监控 targetUserId 视图」，等价于应用层原来的
 *       {@code getMonitoringList(userId).stream().map(getTargetUserId).filter(nonNull).toList()}
 *       （顺序、过滤、去重口径均由实现类原样委托，不新增语义）。</li>
 * </ul>
 *
 * <p>方法集仍守 §2.6：只取应用层实际调用且签名不含框架类型的方法；
 * 实现类的 {@code isMonitoring} / {@code getMonitoringCount} / {@code cleanupExpiredMonitors}
 * 未被应用层调用，不进端口。</p>
 */
public interface ImMonitoringOperationPort {

    /** 新增监控关系（已存在时实现类记 warn 并返回，不抛异常——口径同原方法）。 */
    void persistMonitoring(String userId, String targetUserId);

    /** 删除监控关系（无记录时实现类记 fail 返回，不抛异常——口径同原方法）。 */
    void deleteMonitoring(String userId, String targetUserId);

    /** 该用户全部监控对象 ID（已过滤 null，顺序与实现类查询一致）。 */
    List<String> listMonitoredTargetUserIds(String userId);
}
