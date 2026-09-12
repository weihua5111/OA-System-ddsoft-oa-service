package org.flowengine.application.im.converter;

import org.flowengine.application.im.dto.MessageStateDTO;
import org.flowengine.im.infrastructure.persistence.po.ImMessageStatePO;

import java.util.List;
import java.util.stream.Collectors;

/**
 * P0-1: 消息状态DTO转换器
 * <p>
 * 负责在PO和DTO之间进行转换，解决DDD分层架构依赖问题
 *
 * @author FlowEngine
 * @date 2026-09-12
 */
public class MessageStateConverter {

    /**
     * 将PO转换为DTO
     */
    public static MessageStateDTO toDTO(ImMessageStatePO po) {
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

    /**
     * 将DTO转换为PO
     */
    public static ImMessageStatePO toPO(MessageStateDTO dto) {
        if (dto == null) return null;

        return ImMessageStatePO.builder()
                .id(dto.getId())
                .msgId(dto.getMsgId())
                .state(dto.getState())
                .stateTime(dto.getStateTime())
                .deviceId(dto.getDeviceId())
                .userId(dto.getUserId())
                .instanceId(dto.getInstanceId())
                .extraData(dto.getExtraData())
                .createTime(dto.getCreateTime())
                .build();
    }

    /**
     * 将PO列表转换为DTO列表
     */
    public static List<MessageStateDTO> toDTOList(List<ImMessageStatePO> pos) {
        if (pos == null || pos.isEmpty()) {
            return List.of();
        }
        return pos.stream().map(MessageStateConverter::toDTO).collect(Collectors.toList());
    }

    /**
     * 将DTO列表转换为PO列表
     */
    public static List<ImMessageStatePO> toPOList(List<MessageStateDTO> dtos) {
        if (dtos == null || dtos.isEmpty()) {
            return List.of();
        }
        return dtos.stream().map(MessageStateConverter::toPO).collect(Collectors.toList());
    }
}
