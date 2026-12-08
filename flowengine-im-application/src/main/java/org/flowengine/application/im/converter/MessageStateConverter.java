package org.flowengine.application.im.converter;

import org.flowengine.application.im.dto.MessageStateDTO;
import org.flowengine.im.domain.model.row.ImMessageState;

import java.util.List;
import java.util.function.Supplier;

/**
 * 消息状态 DTO 与行结构互转；行实例由仓储端口工厂提供，避免应用层直接依赖 PO。
 */
public class MessageStateConverter {

    /** 将行结构转换为 DTO */
    public static MessageStateDTO toDTO(ImMessageState po) {
        if (po == null) return null;

        return MessageStateDTO.builder()
                .id(po.getId())
                .msgId(po.getMsgId())
                .state(po.getState())
                .stateTime(po.getStateTime())
                .deviceId(po.getDeviceId())
                .userId(po.getUserId())
                .instanceId(po.getInstanceId())
                .extraData(po.getExtraData())
                .createTime(po.getCreateTime())
                .build();
    }

    /** 将 DTO 转换为行结构 */
    public static ImMessageState toPO(MessageStateDTO dto, Supplier<ImMessageState> factory) {
        if (dto == null) return null;

        ImMessageState po = factory.get();
        po.setId(dto.getId());
        po.setMsgId(dto.getMsgId());
        po.setState(dto.getState());
        po.setStateTime(dto.getStateTime());
        po.setDeviceId(dto.getDeviceId());
        po.setUserId(dto.getUserId());
        po.setInstanceId(dto.getInstanceId());
        po.setExtraData(dto.getExtraData());
        po.setCreateTime(dto.getCreateTime());
        return po;
    }

    /** 将行结构列表转换为 DTO 列表 */
    public static List<MessageStateDTO> toDTOList(List<ImMessageState> pos) {
        if (pos == null || pos.isEmpty()) {
            return List.of();
        }
        return pos.stream().map(MessageStateConverter::toDTO).toList();
    }

    /** 将 DTO 列表转换为行结构列表 */
    public static List<ImMessageState> toPOList(List<MessageStateDTO> dtos, Supplier<ImMessageState> factory) {
        if (dtos == null || dtos.isEmpty()) {
            return List.of();
        }
        return dtos.stream().map(dto -> toPO(dto, factory)).toList();
    }
}
