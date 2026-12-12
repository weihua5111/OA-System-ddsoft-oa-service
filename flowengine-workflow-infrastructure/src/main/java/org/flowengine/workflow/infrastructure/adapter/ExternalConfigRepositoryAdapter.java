package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.config.ExternalConfig;
import org.flowengine.workflow.domain.repository.ExternalConfigRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.ExternalConfigMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ExternalConfigPO;
import org.springframework.stereotype.Component;

/**
 * {@link ExternalConfigRepository} 的 infrastructure 实现（AD-002 第九批，薄委托）。
 *
 * <p>自定义 SQL（selectBySystem/selectByApiKey）与 MP 通用写法
 * （selectById/updateById/insert/deleteById）原样转发，不加加工；
 * PO 与领域模型逐字段手写互转（15 字段，禁反射/BeanUtils），
 * 读改写路径的非 null 字段写回口径与旧 PO 直连一致。
 * 本类刻意不加 {@code @Primary}：按接口类型注入即可被 Spring 唯一匹配。
 */
@Component
@RequiredArgsConstructor
public class ExternalConfigRepositoryAdapter implements ExternalConfigRepository {

    private final ExternalConfigMapper externalConfigMapper;

    @Override
    public ExternalConfig findBySystem(String system) {
        return toDomain(externalConfigMapper.selectBySystem(system));
    }

    @Override
    public ExternalConfig findByApiKey(String apiKey) {
        return toDomain(externalConfigMapper.selectByApiKey(apiKey));
    }

    @Override
    public ExternalConfig findById(String configId) {
        return toDomain(externalConfigMapper.selectById(configId));
    }

    @Override
    public int updateById(ExternalConfig config) {
        return externalConfigMapper.updateById(toPo(config));
    }

    @Override
    public int insert(ExternalConfig config) {
        return externalConfigMapper.insert(toPo(config));
    }

    @Override
    public int deleteById(String configId) {
        return externalConfigMapper.deleteById(configId);
    }

    /** PO → 领域模型全 15 字段拷贝（与 ExternalConfigPO 字段集一一对应）。 */
    private static ExternalConfig toDomain(ExternalConfigPO po) {
        if (po == null) {
            return null;
        }
        ExternalConfig config = new ExternalConfig();
        config.setConfigId(po.getConfigId());
        config.setExternalSystem(po.getExternalSystem());
        config.setApiKey(po.getApiKey());
        config.setSecretKey(po.getSecretKey());
        config.setCallbackUrl(po.getCallbackUrl());
        config.setAuthType(po.getAuthType());
        config.setAllowedProcIds(po.getAllowedProcIds());
        config.setEnabled(po.getEnabled());
        config.setStatus(po.getStatus());
        config.setDescription(po.getDescription());
        config.setDelFlag(po.getDelFlag());
        config.setCreateTime(po.getCreateTime());
        config.setUpdateTime(po.getUpdateTime());
        config.setCreateBy(po.getCreateBy());
        config.setUpdateBy(po.getUpdateBy());
        return config;
    }

    /** 领域模型 → PO 全 15 字段拷贝（与 toDomain 对称）。 */
    private static ExternalConfigPO toPo(ExternalConfig config) {
        if (config == null) {
            return null;
        }
        ExternalConfigPO po = new ExternalConfigPO();
        po.setConfigId(config.getConfigId());
        po.setExternalSystem(config.getExternalSystem());
        po.setApiKey(config.getApiKey());
        po.setSecretKey(config.getSecretKey());
        po.setCallbackUrl(config.getCallbackUrl());
        po.setAuthType(config.getAuthType());
        po.setAllowedProcIds(config.getAllowedProcIds());
        po.setEnabled(config.getEnabled());
        po.setStatus(config.getStatus());
        po.setDescription(config.getDescription());
        po.setDelFlag(config.getDelFlag());
        po.setCreateTime(config.getCreateTime());
        po.setUpdateTime(config.getUpdateTime());
        po.setCreateBy(config.getCreateBy());
        po.setUpdateBy(config.getUpdateBy());
        return po;
    }
}