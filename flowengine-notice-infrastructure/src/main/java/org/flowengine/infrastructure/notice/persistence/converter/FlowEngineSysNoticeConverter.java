package org.flowengine.infrastructure.notice.persistence.converter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.flowengine.infrastructure.notice.persistence.FlowEngineSysNoticePO;
import org.flowengine.notice.domain.model.entity.FlowEngineSysNotice;

/** FlowEngineSysNotice 领域实体 ↔ 持久化对象转换器（M4 notice 批：字段集差分=0，含 join 回填字段与 null 语义）。 */
public final class FlowEngineSysNoticeConverter {

    private FlowEngineSysNoticeConverter() {
    }

    public static FlowEngineSysNotice toDomain(FlowEngineSysNoticePO po) {
        if (po == null) {
            return null;
        }
        FlowEngineSysNotice entity = new FlowEngineSysNotice();
        entity.setId(po.getId());
        entity.setUserId(po.getUserId());
        entity.setToUserId(po.getToUserId());
        entity.setContent(po.getContent());
        entity.setModuleCode(po.getModuleCode());
        entity.setFunctionCode(po.getFunctionCode());
        entity.setReadFlag(po.getReadFlag());
        entity.setReadDate(po.getReadDate());
        entity.setContentUrl(po.getContentUrl());
        entity.setAppContentUrl(po.getAppContentUrl());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantCode(po.getTenantCode());
        entity.setUserName(po.getUserName());
        entity.setUserPhoto(po.getUserPhoto());
        entity.setToUserName(po.getToUserName());
        entity.setModuleName(po.getModuleName());
        entity.setFunctionName(po.getFunctionName());
        return entity;
    }

    public static FlowEngineSysNoticePO toPO(FlowEngineSysNotice entity) {
        if (entity == null) {
            return null;
        }
        FlowEngineSysNoticePO po = new FlowEngineSysNoticePO();
        po.setId(entity.getId());
        po.setUserId(entity.getUserId());
        po.setToUserId(entity.getToUserId());
        po.setContent(entity.getContent());
        po.setModuleCode(entity.getModuleCode());
        po.setFunctionCode(entity.getFunctionCode());
        po.setReadFlag(entity.getReadFlag());
        po.setReadDate(entity.getReadDate());
        po.setContentUrl(entity.getContentUrl());
        po.setAppContentUrl(entity.getAppContentUrl());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantCode(entity.getTenantCode());
        po.setUserName(entity.getUserName());
        po.setUserPhoto(entity.getUserPhoto());
        po.setToUserName(entity.getToUserName());
        po.setModuleName(entity.getModuleName());
        po.setFunctionName(entity.getFunctionName());
        return po;
    }

    /**
     * 落库回填：纯化前实体直接交给 MyBatis-Plus，主键回填与填充策略（MetaObjectHandler）
     * 都发生在实体实例上；重挂钩 PO 后必须逐字段回填，保持调用方「insert 后即读」语义不变。
     */
    public static void copyBackToDomain(FlowEngineSysNoticePO po, FlowEngineSysNotice entity) {
        if (po == null || entity == null) {
            return;
        }
        entity.setId(po.getId());
        entity.setUserId(po.getUserId());
        entity.setToUserId(po.getToUserId());
        entity.setContent(po.getContent());
        entity.setModuleCode(po.getModuleCode());
        entity.setFunctionCode(po.getFunctionCode());
        entity.setReadFlag(po.getReadFlag());
        entity.setReadDate(po.getReadDate());
        entity.setContentUrl(po.getContentUrl());
        entity.setAppContentUrl(po.getAppContentUrl());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantCode(po.getTenantCode());
        entity.setUserName(po.getUserName());
        entity.setUserPhoto(po.getUserPhoto());
        entity.setToUserName(po.getToUserName());
        entity.setModuleName(po.getModuleName());
        entity.setFunctionName(po.getFunctionName());
    }

    /** 列表转换保持可变 ArrayList，null 列表返回空列表（口径与 pm P1 转换器一致）。 */
    public static List<FlowEngineSysNotice> toDomainList(List<FlowEngineSysNoticePO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(FlowEngineSysNoticeConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
