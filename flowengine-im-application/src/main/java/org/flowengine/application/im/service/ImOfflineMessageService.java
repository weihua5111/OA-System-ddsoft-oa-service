package org.flowengine.application.im.service;

import org.flowengine.application.im.dto.MessageDTO;
import org.flowengine.application.im.dto.OfflineMessageDTO;

import java.util.List;

/**
 * IM离线消息服务
 */
public interface ImOfflineMessageService {

    void store(String userId, MessageDTO message, long ttlSeconds);

    List<OfflineMessageDTO> listPending(String userId);

    void remove(String userId, String msgId);

    /** 离线消息盐 */
    private static final long OFFLINE_SALT = 0x85F3EFD5CCA5L;

}
