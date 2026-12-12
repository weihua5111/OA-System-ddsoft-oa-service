package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.config.ExternalConfig;

/**
 * 外部系统配置仓储接口（DDD 端口，AD-002 第九批）。
 * <p>
 * 封装 oa_external_config 表在 ExternalUseService 里的剩余直连
 * （鉴权读 / 开关更新 / 配置读取 / 旧保存分支 / 删除），
 * 方法集取应用层实际调用的最小子集。
 * <p>
 * 与 {@link ExternalConfigSaveRepository} 刻意分立：后者承载 wfapi1 收编的
 * 「保存外部配置」单一动作（DTO 实现领域接口的写入契约，updateTime=now 口径），
 * 本端口承载其余读写路径——旧 saveConfig(ExternalConfigDTO) 的缺省值编排
 * （强制 enabled=1、status 缺省 1、updateTime 仅透传）仍在应用层，
 * 两套保存语义不同，不可互相替代。
 */
public interface ExternalConfigRepository {

    /**
     * 按外部系统标识查询启用配置。
     * <p>口径逐字沿用 {@code ExternalConfigMapper#selectBySystem}
     * （WHERE external_system = ? AND enabled = 1，显式列清单）。
     *
     * @param system 外部系统标识
     * @return 配置；未命中返回 null
     */
    ExternalConfig findBySystem(String system);

    /**
     * 按 APIKey 查询启用配置。
     * <p>口径逐字沿用 {@code ExternalConfigMapper#selectByApiKey}
     * （WHERE api_key = ? AND enabled = 1，显式列清单）。
     *
     * @param apiKey API密钥
     * @return 配置；未命中返回 null
     */
    ExternalConfig findByApiKey(String apiKey);

    /**
     * 按主键查询配置（MyBatis-Plus BaseMapper.selectById 语义，不过滤启用位）。
     *
     * @param configId 配置主键
     * @return 配置；无记录返回 null
     */
    ExternalConfig findById(String configId);

    /**
     * 按主键整条更新配置（MyBatis-Plus updateById 语义：仅更新非 null 字段）。
     * <p>领域模型全 15 字段转 PO，读改写路径的非 null 字段写回口径与旧 PO 直连一致。
     *
     * @param config 待更新配置（configId 必须非空）
     * @return 受影响行数
     */
    int updateById(ExternalConfig config);

    /**
     * 插入配置（MyBatis-Plus insert 语义：IdType.INPUT，主键由调用方给定，仅插入非 null 字段）。
     *
     * @param config 待插入配置
     * @return 受影响行数
     */
    int insert(ExternalConfig config);

    /**
     * 按主键删除配置（MyBatis-Plus deleteById 语义）。
     *
     * @param configId 配置主键
     * @return 受影响行数
     */
    int deleteById(String configId);
}