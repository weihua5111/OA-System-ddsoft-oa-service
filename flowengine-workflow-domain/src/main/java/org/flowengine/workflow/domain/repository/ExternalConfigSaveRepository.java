package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.config.ExternalConfigSaveData;

/**
 * 外部系统配置保存端口（wfapi1 M3 批次，绞杀者范式最小子集）。
 *
 * <p>只承载「保存外部配置」一个动作：DTO→PO 全字段转换与
 * insert/update 分支（configId 空→UUID+createTime+insert，
 * 非空→updateTime+updateById）收进 infrastructure 适配器，
 * 口径与原 ExternalUseService.saveConfigPo 逐字一致。
 * ExternalUseService 其余 ExternalConfigMapper 直连为登记存量，
 * 待 ExternalConfig 整体端口化批次收敛。
 */
public interface ExternalConfigSaveRepository {

    /**
     * 保存外部系统配置（新增或更新，按 configId 是否为空分支）。
     *
     * @param data 保存入参的领域视图（应用层 DTO 实现）
     */
    void save(ExternalConfigSaveData data);
}