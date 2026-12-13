package org.flowengine.infrastructure.notice.persistence.converter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.flowengine.infrastructure.notice.persistence.SysNoticeOptionsPO;
import org.flowengine.notice.domain.model.entity.SysNoticeOptions;

/** SysNoticeOptions 领域实体 ↔ 持久化对象转换器（M4 notice 批：字段集差分=0，含 updateTime/null 语义）。 */
public final class SysNoticeOptionsConverter {

    private SysNoticeOptionsConverter() {
    }

    public static SysNoticeOptions toDomain(SysNoticeOptionsPO po) {
        if (po == null) {
            return null;
        }
        SysNoticeOptions entity = new SysNoticeOptions();
        entity.setId(po.getId());
        entity.setCode(po.getCode());
        entity.setName(po.getName());
        entity.setType(po.getType());
        entity.setSortNo(po.getSortNo());
        entity.setStatus(po.getStatus());
        entity.setPackupMode(po.getPackupMode());
        entity.setDisplayMode(po.getDisplayMode());
        entity.setRing(po.getRing());
        entity.setOptionType(po.getOptionType());
        entity.setUserId(po.getUserId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantCode(po.getTenantCode());
        return entity;
    }

    public static SysNoticeOptionsPO toPO(SysNoticeOptions entity) {
        if (entity == null) {
            return null;
        }
        SysNoticeOptionsPO po = new SysNoticeOptionsPO();
        po.setId(entity.getId());
        po.setCode(entity.getCode());
        po.setName(entity.getName());
        po.setType(entity.getType());
        po.setSortNo(entity.getSortNo());
        po.setStatus(entity.getStatus());
        po.setPackupMode(entity.getPackupMode());
        po.setDisplayMode(entity.getDisplayMode());
        po.setRing(entity.getRing());
        po.setOptionType(entity.getOptionType());
        po.setUserId(entity.getUserId());
        po.setCreateBy(entity.getCreateBy());
        po.setCreateTime(entity.getCreateTime());
        po.setUpdateBy(entity.getUpdateBy());
        po.setUpdateTime(entity.getUpdateTime());
        po.setDelFlag(entity.getDelFlag());
        po.setTenantCode(entity.getTenantCode());
        return po;
    }

    /** 落库回填：保持纯化前「MP 直接写实体」的主键回填与填充策略语义。 */
    public static void copyBackToDomain(SysNoticeOptionsPO po, SysNoticeOptions entity) {
        if (po == null || entity == null) {
            return;
        }
        entity.setId(po.getId());
        entity.setCode(po.getCode());
        entity.setName(po.getName());
        entity.setType(po.getType());
        entity.setSortNo(po.getSortNo());
        entity.setStatus(po.getStatus());
        entity.setPackupMode(po.getPackupMode());
        entity.setDisplayMode(po.getDisplayMode());
        entity.setRing(po.getRing());
        entity.setOptionType(po.getOptionType());
        entity.setUserId(po.getUserId());
        entity.setCreateBy(po.getCreateBy());
        entity.setCreateTime(po.getCreateTime());
        entity.setUpdateBy(po.getUpdateBy());
        entity.setUpdateTime(po.getUpdateTime());
        entity.setDelFlag(po.getDelFlag());
        entity.setTenantCode(po.getTenantCode());
    }

    /** 列表转换保持可变 ArrayList（mergeUserOptions 调用方会遍历/新建列表），null 列表返回空列表。 */
    public static List<SysNoticeOptions> toDomainList(List<SysNoticeOptionsPO> list) {
        if (list == null) {
            return Collections.emptyList();
        }
        return list.stream().map(SysNoticeOptionsConverter::toDomain).collect(Collectors.toCollection(ArrayList::new));
    }
}
