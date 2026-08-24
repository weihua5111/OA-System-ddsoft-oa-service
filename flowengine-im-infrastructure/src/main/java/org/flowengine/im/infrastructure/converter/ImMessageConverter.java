package org.flowengine.im.infrastructure.converter;

import org.flowengine.im.domain.model.aggregate.ImMessage;
import org.flowengine.im.infrastructure.persistence.po.ImMessagePO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;


import java.util.List;

/**
 * 即时通讯消息转换器
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface ImMessageConverter {


    @Mapping(target = "fromUsername", source = "fromUserName")
    @Mapping(target = "toUserId", source = "toUserId")
    @Mapping(target = "msgType", source = "messageType")
    @Mapping(target = "extendData", source = "extData")
    @Mapping(target = "createTime", source = "sendTime")
    @Mapping(target = "status", source = "readStatus")
    ImMessage toEntity(ImMessagePO po);

    @Mapping(target = "fromUserName", source = "fromUsername")
    @Mapping(target = "toUserId", source = "toUserId")
    @Mapping(target = "messageType", source = "msgType")
    @Mapping(target = "extData", source = "extendData")
    @Mapping(target = "sendTime", source = "createTime")
    @Mapping(target = "readStatus", source = "status")
    ImMessagePO toPO(ImMessage entity);

    List<ImMessage> toEntityList(List<ImMessagePO> poList);

    List<ImMessagePO> toPOList(List<ImMessage> entityList);
}
