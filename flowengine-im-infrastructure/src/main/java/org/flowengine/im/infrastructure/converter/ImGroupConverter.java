package org.flowengine.im.infrastructure.converter;

import org.flowengine.im.domain.model.aggregate.ImGroup;
import org.flowengine.im.infrastructure.persistence.po.ImGroupPO;

import java.util.List;

/**
 * ImGroup PO → Domain 转换器接口（MapStruct 自动生成实现）
 *
 * @author 陈伟华
 * @date 2026-04-13
 */
public interface ImGroupConverter {

    ImGroup toDomain(ImGroupPO po);

    ImGroupPO toPO(ImGroup domain);

    List<ImGroup> toDomainList(List<ImGroupPO> poList);

    List<ImGroupPO> toPOList(List<ImGroup> domainList);
}
