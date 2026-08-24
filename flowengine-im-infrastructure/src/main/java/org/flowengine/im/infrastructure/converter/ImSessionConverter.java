package org.flowengine.im.infrastructure.converter;

import org.flowengine.im.domain.model.aggregate.ImChatSession;
import org.flowengine.im.infrastructure.persistence.po.ImSessionPO;

import java.util.List;

/**
 * ImSession PO → Domain 转换器接口（MapStruct 自动生成实现）
 *
 * @author 陈伟华
 * @date 2026-04-13
 */
public interface ImSessionConverter {

    ImChatSession toDomain(ImSessionPO po);

    ImSessionPO toPO(ImChatSession domain);

    List<ImChatSession> toDomainList(List<ImSessionPO> poList);

    List<ImSessionPO> toPOList(List<ImChatSession> domainList);
}
