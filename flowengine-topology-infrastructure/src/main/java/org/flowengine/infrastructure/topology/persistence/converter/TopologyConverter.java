package org.flowengine.infrastructure.topology.persistence.converter;

import org.flowengine.domain.model.topology.aggregate.Topology;
import org.flowengine.domain.model.topology.aggregate.TopologyMember;
import org.flowengine.domain.model.topology.aggregate.TopologyShareInfo;
import org.flowengine.infrastructure.topology.persistence.TopologyPO;
import org.flowengine.infrastructure.topology.persistence.TopologyMemberPO;
import org.flowengine.infrastructure.topology.persistence.TopologyShareInfoPO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;

import java.util.List;

/**
 * 20260417-拓扑图模块对象转换器
 * 使用 MapStruct 高性能对象拷贝
 */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface TopologyConverter {

    /**
     * PO转领域对象
     */
    @Mapping(target = "id", source = "id")
    Topology toDomain(TopologyPO po);

    /**
     * 领域对象转PO
     */
    TopologyPO toPO(Topology domain);

    /**
     * PO列表转领域对象列表
     */
    List<Topology> toDomainList(List<TopologyPO> poList);

    /**
     * 成员PO转领域对象
     */
    TopologyMember toMemberDomain(TopologyMemberPO po);

    /**
     * 成员领域对象转PO
     */
    TopologyMemberPO toMemberPO(TopologyMember domain);

    /**
     * 分享信息PO转领域对象
     */
    TopologyShareInfo toShareInfoDomain(TopologyShareInfoPO po);

    /**
     * 分享信息领域对象转PO
     */
    TopologyShareInfoPO toShareInfoPO(TopologyShareInfo domain);
}
