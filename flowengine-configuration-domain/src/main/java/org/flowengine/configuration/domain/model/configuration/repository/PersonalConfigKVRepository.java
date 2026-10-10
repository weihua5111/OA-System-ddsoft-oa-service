package org.flowengine.configuration.domain.model.configuration.repository;

import java.util.List;
import java.util.Map;

/**
 * 个人设置-系统配置 KV 仓储端口（configuration 域）。
 * 20261010-chenweihua：2026-10-02 的 B 组业务配置后端化整改让
 * {@code SystemConfigApplicationService} 直接注入了 infrastructure 的
 * {@code PersonalConfigKVMapper}，撞上 R4「Application 依赖端口而非实现」红线
 * （archtest 实测 6 处反向依赖，长期挂在红灯）。
 *
 * <p>本次把「直访 sys_personal_config 的 KV 读写」抽成领域端口，应用层改为面向本接口。
 * <b>SQL 一行未改</b>——只换依赖方向，不动落库语义（原子 upsert + PG 部分唯一索引兜底
 * 并发双插的既有保证必须原样保留）。
 *
 * <p><b>为什么 data-permission 不介入</b>：sys_personal_config 是用户个人配置，
 * 不在 {@code dataPermissionInterceptor} 的管辖表白名单内，因此由应用层直接依赖
 * MyBatis-Plus 的 {@code IdWorker} 生成主键不会绕过任何拦截器。
 * 换句话说，抽端口只是去掉反向依赖，不改变运行时行为。
 *
 * @author ChenWeihua
 */
public interface PersonalConfigKVRepository {

    /**
     * 按配置键读取配置值。
     *
     * @param configKey 配置键
     * @return 配置值；不存在返回 null
     */
    String findValue(String configKey);

    /**
     * 批量按配置键读取。
     * 20261010-chenweihua：保留批量读是为了不把 2026-10-02 的
     * 「findConfig 单请求 6 次 KV 查询压成 1 次 IN 查询」优化退回成 N 次单键查询。
     *
     * @param keys 配置键列表
     * @return configKey → configValue；未命中的键不出现在 Map 里
     */
    Map<String, String> findValues(List<String> keys);

    /**
     * 原子 upsert（存在则更新、不存在则插入）。
     * 20261010-chenweihua：调用方传入主键，是为了让应用层能继续用 IdWorker 生成雪花 id，
     * 端口不替调用方决定主键策略。
     *
     * @param id          主键
     * @param configKey   配置键
     * @param configValue 配置值（JSON 字符串）
     * @param description 描述
     * @param operator    操作人
     * @return 受影响行数（0 表示未写成功，调用方据此判定「假成功」）
     */
    int upsert(Long id, String configKey, String configValue, String description, String operator);
}
