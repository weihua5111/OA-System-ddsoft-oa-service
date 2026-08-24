package org.flowengine.im.infrastructure.converter;

import org.flowengine.im.domain.model.aggregate.ImGroupMember;
import org.flowengine.im.infrastructure.persistence.po.ImGroupMemberPO;

import java.util.List;

/**
 * ImGroupMember PO → Domain 转换器接口（MapStruct 自动生成实现）
 *
 * @author 陈伟华
 * @date 2026-04-13
 */
public interface ImGroupMemberConverter {

    ImGroupMember toDomain(ImGroupMemberPO po);

    ImGroupMemberPO toPO(ImGroupMember domain);

    List<ImGroupMember> toDomainList(List<ImGroupMemberPO> poList);

    List<ImGroupMemberPO> toPOList(List<ImGroupMember> domainList);
}
