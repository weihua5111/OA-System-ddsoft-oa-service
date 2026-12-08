package org.flowengine.im.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.im.domain.model.row.ImMessageState;
import org.flowengine.im.domain.repository.ImMessageStateStorePort;
import org.flowengine.im.infrastructure.persistence.po.ImMessageStatePO;
import org.flowengine.im.infrastructure.repository.ImMessageStateRepositoryImpl;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** 消息状态端口适配器，委托既有 RepositoryImpl，SQL 不变。 */
@Repository
@RequiredArgsConstructor
public class ImMessageStateStorePortAdapter implements ImMessageStateStorePort {
    private final ImMessageStateRepositoryImpl repository;

    @Override public ImMessageState save(ImMessageState state) { return repository.save((ImMessageStatePO) state); }
    @Override public int saveAll(List<ImMessageState> states) {
        return repository.saveAll(states.stream().map(ImMessageStatePO.class::cast).toList());
    }
    @Override public Optional<ImMessageState> findById(String id) {
        return repository.findById(id).map(r -> (ImMessageState) r);
    }
    @Override public List<ImMessageState> findByMsgId(String msgId) {
        return repository.findByMsgId(msgId).stream().map(r -> (ImMessageState) r).toList();
    }
    @Override public Optional<ImMessageState> findLatestByMsgId(String msgId) {
        return repository.findLatestByMsgId(msgId).map(r -> (ImMessageState) r);
    }
    @Override public List<ImMessageState> findByMsgIdAndState(String msgId, String state) {
        return repository.findByMsgIdAndState(msgId, state).stream().map(r -> (ImMessageState) r).toList();
    }
    @Override public int deleteByMsgId(String msgId) { return repository.deleteByMsgId(msgId); }
    @Override public int deleteBeforeTime(LocalDateTime beforeTime) { return repository.deleteBeforeTime(beforeTime); }
    @Override public long countByState(String state) { return repository.countByState(state); }
    @Override public ImMessageState create() { return new ImMessageStatePO(); }
    @Override public ImMessageState createState(String id, String msgId, String state, java.time.LocalDateTime stateTime, String deviceId, Long userId, String instanceId, String extraData, java.time.LocalDateTime createTime) {
        ImMessageStatePO po = new ImMessageStatePO();
        po.setId(id); po.setMsgId(msgId); po.setState(state); po.setStateTime(stateTime); po.setDeviceId(deviceId);
        po.setUserId(userId); po.setInstanceId(instanceId); po.setExtraData(extraData); po.setCreateTime(createTime);
        return po;
    }
}
