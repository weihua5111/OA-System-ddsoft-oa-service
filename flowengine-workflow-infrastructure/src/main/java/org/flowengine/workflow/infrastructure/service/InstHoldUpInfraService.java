package org.flowengine.workflow.infrastructure.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstHoldUpMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstHoldUpPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 流程实例挂起基础设施服务
 * 负责挂起/恢复操作的数据持久化，属于 Infrastructure 层
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InstHoldUpInfraService {

    private final InstHoldUpMapper instHoldUpMapper;
    private final InstInfoMapper instInfoMapper;

    public static final int HOLD_UP_STATUS_NORMAL = 0;
    public static final int HOLD_UP_STATUS_SUSPENDED = 1;

    /**
     * 创建挂起记录
     *
     * @param instId 流程实例ID
     * @param holdUpUserId 挂起用户ID
     * @param holdUpUserName 挂起用户名称
     * @param reason 挂起原因
     * @return 创建的挂起记录
     */
    @Transactional(rollbackFor = Exception.class)
    public InstHoldUpPO createHoldUpRecord(String instId, Long holdUpUserId,
                                           String holdUpUserName, String reason) {
        log.info("创建挂起记录: instId={}, holdUpUserId={}, reason={}", instId, holdUpUserId, reason);

        InstHoldUpPO record = new InstHoldUpPO();
        record.setInstId(instId);
        record.setHoldUpUserId(holdUpUserId);
        record.setHoldUpUserName(holdUpUserName);
        record.setHoldUpTime(LocalDateTime.now());
        record.setHoldUpReason(reason);
        record.setCreateTime(LocalDateTime.now());
        record.setDelFlag(0);

        instHoldUpMapper.insert(record);
        log.info("挂起记录创建成功: id={}", record.getId());

        return record;
    }

    /**
     * 更新挂起记录为已恢复状态
     *
     * @param instId 流程实例ID
     * @param activateUserId 恢复用户ID
     * @param activateUserName 恢复用户名称
     * @param reason 恢复原因
     * @return 是否更新成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean activateRecord(String instId, Long activateUserId,
                                  String activateUserName, String reason) {
        log.info("恢复挂起记录: instId={}, activateUserId={}, reason={}", instId, activateUserId, reason);

        InstHoldUpPO record = instHoldUpMapper.selectByInstId(instId);
        if (record == null) {
            log.warn("挂起记录不存在: instId={}", instId);
            return false;
        }

        record.setActivateUserId(activateUserId);
        record.setActivateUserName(activateUserName);
        record.setActivateTime(LocalDateTime.now());
        record.setActivateReason(reason);

        int updated = instHoldUpMapper.updateById(record);
        log.info("恢复记录更新完成: instId={}, rowsAffected={}", instId, updated);

        return updated > 0;
    }

    /**
     * 根据流程实例ID获取挂起记录
     *
     * @param instId 流程实例ID
     * @return 挂起记录
     */
    public InstHoldUpPO getHoldUpRecord(String instId) {
        return instHoldUpMapper.selectByInstId(instId);
    }

    /**
     * 检查流程实例是否已挂起
     *
     * @param instId 流程实例ID
     * @return 是否已挂起
     */
    public boolean isSuspended(String instId) {
        return instHoldUpMapper.isSuspended(instId);
    }

    /**
     * 根据挂起用户ID查询挂起记录列表
     *
     * @param userId 用户ID
     * @return 挂起记录列表
     */
    public List<InstHoldUpPO> getHoldUpRecordsByUser(Long userId) {
        return instHoldUpMapper.selectByHoldUpUserId(userId);
    }

    /**
     * 更新流程实例的挂起状态
     *
     * @param instId 流程实例ID
     * @param holdUpStatus 挂起状态 (0-未挂起, 1-已挂起)
     * @return 是否更新成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateInstHoldUpStatus(String instId, int holdUpStatus) {
        log.info("更新流程实例挂起状态: instId={}, holdUpStatus={}", instId, holdUpStatus);

        InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
        if (instInfo == null) {
            log.warn("流程实例不存在: instId={}", instId);
            return false;
        }

        instInfo.setHoldUpStatus(holdUpStatus);
        instInfo.setUpdateTime(LocalDateTime.now());

        int updated = instInfoMapper.updateById(instInfo);
        log.info("更新流程实例挂起状态完成: instId={}, holdUpStatus={}, rowsAffected={}",
                instId, holdUpStatus, updated);

        return updated > 0;
    }

    /**
     * 删除挂起记录（软删除）
     *
     * @param instId 流程实例ID
     * @return 是否删除成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteHoldUpRecord(String instId) {
        log.info("删除挂起记录: instId={}", instId);

        InstHoldUpPO record = instHoldUpMapper.selectByInstId(instId);
        if (record == null) {
            log.warn("挂起记录不存在: instId={}", instId);
            return false;
        }

        record.setDelFlag(1);
        int updated = instHoldUpMapper.updateById(record);
        log.info("删除挂起记录完成: instId={}, rowsAffected={}", instId, updated);

        return updated > 0;
    }
}
