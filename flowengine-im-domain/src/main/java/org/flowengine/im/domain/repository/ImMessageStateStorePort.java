package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.row.ImMessageState;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** 消息状态仓储端口，替代 application 对 RepositoryImpl 的直接注入。 */
public interface ImMessageStateStorePort {
    ImMessageState save(ImMessageState state);
    int saveAll(List<ImMessageState> states);
    Optional<ImMessageState> findById(String id);
    List<ImMessageState> findByMsgId(String msgId);
    Optional<ImMessageState> findLatestByMsgId(String msgId);
    List<ImMessageState> findByMsgIdAndState(String msgId, String state);
    int deleteByMsgId(String msgId);
    int deleteBeforeTime(LocalDateTime beforeTime);
    long countByState(String state);
    ImMessageState create();
    ImMessageState createState(String id, String msgId, String state, java.time.LocalDateTime stateTime, String deviceId, Long userId, String instanceId, String extraData, java.time.LocalDateTime createTime);
}
