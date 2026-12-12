package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.model.config.ExternalConfigSaveData;
import org.flowengine.workflow.domain.repository.ExternalConfigSaveRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.ExternalConfigMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ExternalConfigPO;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * {@link ExternalConfigSaveRepository} 的 infrastructure 实现（wfapi1 M3 批次）。
 *
 * <p>DTO→PO 全字段显式拷贝（禁反射/BeanUtils）与 insert/update 分支逻辑
 * 自 ExternalUseService.saveConfig(ExternalConfigSaveDTO)/saveConfigPo 原样收编，
 * 逐字保持：configId null/空串→UUID 回填 + createTime=now + insert；
 * 非空→updateTime=now + updateById；日志文案不变。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ExternalConfigSaveRepositoryAdapter implements ExternalConfigSaveRepository {

    private final ExternalConfigMapper externalConfigMapper;

    @Override
    public void save(ExternalConfigSaveData data) {
        ExternalConfigPO config = toPo(data);
        log.info("保存外部系统配置: system={}", config.getExternalSystem());

        if (config.getConfigId() == null || config.getConfigId().isEmpty()) {
            config.setConfigId(UUID.randomUUID().toString());
            config.setCreateTime(LocalDateTime.now());
            externalConfigMapper.insert(config);
        } else {
            config.setUpdateTime(LocalDateTime.now());
            externalConfigMapper.updateById(config);
        }
    }

    /** 领域视图 → PO 全字段拷贝（15 字段，与原应用层转换块逐字一致）。 */
    private static ExternalConfigPO toPo(ExternalConfigSaveData data) {
        ExternalConfigPO config = new ExternalConfigPO();
        config.setConfigId(data.getConfigId());
        config.setExternalSystem(data.getExternalSystem());
        config.setApiKey(data.getApiKey());
        config.setSecretKey(data.getSecretKey());
        config.setCallbackUrl(data.getCallbackUrl());
        config.setAuthType(data.getAuthType());
        config.setAllowedProcIds(data.getAllowedProcIds());
        config.setEnabled(data.getEnabled());
        config.setStatus(data.getStatus());
        config.setDescription(data.getDescription());
        config.setDelFlag(data.getDelFlag());
        config.setCreateTime(data.getCreateTime());
        config.setUpdateTime(data.getUpdateTime());
        config.setCreateBy(data.getCreateBy());
        config.setUpdateBy(data.getUpdateBy());
        return config;
    }
}