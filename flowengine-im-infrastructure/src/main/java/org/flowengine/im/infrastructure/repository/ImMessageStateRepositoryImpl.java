package org.flowengine.im.infrastructure.repository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.infrastructure.mapper.ImMessageStateMapper;
import org.flowengine.im.infrastructure.persistence.po.ImMessageStatePO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * P0-1: 消息状态仓储实现
 * <p>
 * 实现消息状态的持久化操作，仅负责PO对象的CRUD操作
 * 领域对象的转换在application层完成
 *
 * @author FlowEngine
 * @date 2026-09-12
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ImMessageStateRepositoryImpl {

    private final ImMessageStateMapper mapper;

    /**
     * 保存消息状态PO
     */
    public ImMessageStatePO save(ImMessageStatePO po) {
        if (po.getId() == null || po.getId().isBlank()) {
            po.setId(UUID.randomUUID().toString());
        }
        if (po.getCreateTime() == null) {
            po.setCreateTime(LocalDateTime.now());
        }
        if (po.getStateTime() == null) {
            po.setStateTime(LocalDateTime.now());
        }
        
        mapper.insert(po);
        return po;
    }

    /**
     * 根据ID查询消息状态PO
     */
    public Optional<ImMessageStatePO> findById(String id) {
        ImMessageStatePO po = mapper.selectById(id);
        return Optional.ofNullable(po);
    }

    /**
     * 根据消息ID查询所有状态历史PO
     */
    public List<ImMessageStatePO> findByMsgId(String msgId) {
        return mapper.selectByMsgId(msgId);
    }

    /**
     * 根据消息ID查询最新状态PO
     */
    public Optional<ImMessageStatePO> findLatestByMsgId(String msgId) {
        ImMessageStatePO po = mapper.selectLatestByMsgId(msgId);
        return Optional.ofNullable(po);
    }

    /**
     * 根据消息ID和状态类型查询状态PO
     */
    public List<ImMessageStatePO> findByMsgIdAndState(String msgId, String state) {
        return mapper.selectByMsgIdAndState(msgId, state);
    }

    /**
     * 根据用户ID查询最近的状态记录PO
     */
    public List<ImMessageStatePO> findRecentByUserId(Long userId, int limit) {
        return mapper.selectRecentByUserId(userId, limit);
    }

    /**
     * 根据设备ID查询最近的状态记录PO
     */
    public List<ImMessageStatePO> findRecentByDeviceId(String deviceId, int limit) {
        return mapper.selectRecentByDeviceId(deviceId, limit);
    }

    /**
     * 根据实例ID查询最近的状态记录PO
     */
    public List<ImMessageStatePO> findRecentByInstanceId(String instanceId, int limit) {
        return mapper.selectRecentByInstanceId(instanceId, limit);
    }

    /**
     * 删除指定消息的所有状态记录
     */
    public int deleteByMsgId(String msgId) {
        return mapper.deleteByMsgId(msgId);
    }

    /**
     * 删除指定时间之前的状态记录
     */
    public int deleteBeforeTime(LocalDateTime beforeTime) {
        return mapper.deleteBeforeTime(beforeTime);
    }

    /**
     * 统计指定状态的消息数量
     */
    public long countByState(String state) {
        return mapper.countByState(state);
    }

    /**
     * 批量保存消息状态PO
     */
    public int saveAll(List<ImMessageStatePO> pos) {
        if (pos == null || pos.isEmpty()) {
            return 0;
        }
        
        int count = 0;
        for (ImMessageStatePO po : pos) {
            if (po.getId() == null || po.getId().isBlank()) {
                po.setId(UUID.randomUUID().toString());
            }
            if (po.getCreateTime() == null) {
                po.setCreateTime(LocalDateTime.now());
            }
            if (po.getStateTime() == null) {
                po.setStateTime(LocalDateTime.now());
            }
            mapper.insert(po);
            count++;
        }
        
        return count;
    }
}
