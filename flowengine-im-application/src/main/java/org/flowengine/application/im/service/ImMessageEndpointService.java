package org.flowengine.application.im.service;

import org.flowengine.application.im.dto.MessageDTO;

/**
 * IM统一消息端点服务
 *
 * 将发送、投递、离线补偿、ACK 统一在一个应用层入口上编排。
 */
public interface ImMessageEndpointService {

    /**
     * 发送并投递消息
     */
    MessageDTO sendAndDeliver(MessageDTO message);

    /**
     * 补发离线消息
     */
    void replayOffline(String userId);
}
