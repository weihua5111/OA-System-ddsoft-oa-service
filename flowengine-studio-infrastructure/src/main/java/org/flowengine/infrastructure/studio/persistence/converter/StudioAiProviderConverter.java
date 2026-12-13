package org.flowengine.infrastructure.studio.persistence.converter;

import org.flowengine.infrastructure.studio.persistence.StudioAiProviderPO;
import org.flowengine.studio.domain.model.entity.StudioAiProvider;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/** StudioAiProvider 领域实体 ↔ 持久化对象转换器（M4 studio B2 批：字段集差分=0，含 updateTime/null 语义）。 */
public final class StudioAiProviderConverter {

    private StudioAiProviderConverter() {
    }

    public static StudioAiProvider toDomain(StudioAiProviderPO po) {
        if (po == null) {
            return null;
        }
        StudioAiProvider entity = new StudioAiProvider();
        entity.setId(po.getId());
        entity.setTenantId(po.getTenantId());
        entity.setName(po.getName());
        entity.setProviderType(po.getProviderType());
        entity.setBaseUrl(po.getBaseUrl());
        entity.setModel(po.getModel());
        entity.setApiKeyCipher(po.getApiKeyCipher());
        entity.setEnabled(po.getEnabled());
        entity.setTimeoutSeconds(po.getTimeoutSeconds());
        entity.setMaxOutputTokens(po.getMaxOutputTokens());
        entity.setMaxConcurrent(po.getMaxConcurrent());
        entity.setSortNo(po.getSortNo());
        entity.setRevision(po.getRevision());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        return entity;
    }

    public static StudioAiProviderPO toPO(StudioAiProvider entity) {
        if (entity == null) {
            return null;
        }
        StudioAiProviderPO po = new StudioAiProviderPO();
        po.setId(entity.getId());
        po.setTenantId(entity.getTenantId());
        po.setName(entity.getName());
        po.setProviderType(entity.getProviderType());
        po.setBaseUrl(entity.getBaseUrl());
        po.setModel(entity.getModel());
        po.setApiKeyCipher(entity.getApiKeyCipher());
        po.setEnabled(entity.getEnabled());
        po.setTimeoutSeconds(entity.getTimeoutSeconds());
        po.setMaxOutputTokens(entity.getMaxOutputTokens());
        po.setMaxConcurrent(entity.getMaxConcurrent());
        po.setSortNo(entity.getSortNo());
        po.setRevision(entity.getRevision());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        return po;
    }

    /** 列表转换保持可变 ArrayList（口径与 Mapper 直返一致，调用方存在原地排序） */
    public static List<StudioAiProvider> toDomainList(List<StudioAiProviderPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(StudioAiProviderConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
