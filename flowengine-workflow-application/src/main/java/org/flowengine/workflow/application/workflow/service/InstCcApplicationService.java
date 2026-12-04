package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.PageResult;
import org.flowengine.workflow.application.workflow.dto.CcReadTimeDTO;
import org.flowengine.workflow.application.workflow.dto.InstCcSaveDTO;
import org.flowengine.workflow.application.workflow.vo.CcHistoryVO;
import org.flowengine.workflow.application.workflow.vo.CcTaskVO;
import org.flowengine.workflow.domain.model.instance.InstCc;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.repository.InstCcRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.application.workflow.util.BatchQueryUtil;
import org.flowengine.workflow.application.workflow.dto.CcReadTimeResponse;
import org.flowengine.workflow.application.workflow.dto.CcResponse;
import org.flowengine.workflow.application.workflow.dto.CcSaveRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 流程实例抄送应用服务
 *
 * 功能覆盖:
 * 1. testCcReadTime - 测试抄送阅读时间
 * 2. updateCcReadTime - 更新抄送阅读时间
 * 3. saveInstInfoCc - 保存实例抄送记录
 * 4. addCc - 批量添加抄送
 * 5. getCcHistoryByInstId - 获取实例抄送历史
 * 6. getCcTaskPage - 分页获取用户抄送任务
 * 7. deleteCc - 删除抄送记录
 *
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InstCcApplicationService {

    private final InstCcRepository instCcRepository;
    // 抄送通知服务，每写一条 fe_wf_inst_cc 立刻发通知给抄送人
    private final NotificationApplicationService notificationApplicationService;
    // 实例信息查询，用于通知里展示 processName
    private final InstInfoRepository instInfoRepository;
    private final ProcessOperateLogService processOperateLogService;

    /**
     * 测试抄送阅读时间
     * 对应系统 /process/testCcReadTime
     * 
     * @param userId 用户ID
     * @return 阅读时长统计
     */
    public CcReadTimeDTO testCcReadTime(String userId) {
        log.info("[抄送] 测试阅读时间: userId={}", userId);
        
        List<InstCc> ccList = instCcRepository.findByUserId(userId);
        
        if (ccList == null || ccList.isEmpty()) {
            return CcReadTimeDTO.of(0, 0, 0, 0, List.of());
        }
        
        long readCount = ccList.stream()
                .filter(cc -> cc.getReadStatus() != null && cc.getReadStatus() == 1)
                .count();
        long unreadCount = ccList.size() - readCount;
        
        List<CcReadTimeDTO.ReadRecord> readRecords = new ArrayList<>();
        double avgReadDuration = 0;
        
        for (InstCc cc : ccList) {
            if (cc.getReadStatus() != null && cc.getReadStatus() == 1
                    && cc.getCcTime() != null && cc.getReadTime() != null) {
                long minutes = Duration.between(cc.getCcTime(), cc.getReadTime()).toMinutes();
                readRecords.add(CcReadTimeDTO.ReadRecord.of(
                        cc.getId(),
                        cc.getInstId(),
                        cc.getStepName(),
                        cc.getCcTime(),
                        cc.getReadTime(),
                        minutes
                ));
            }
        }
        
        if (!readRecords.isEmpty()) {
            avgReadDuration = readRecords.stream()
                    .mapToLong(record -> record.getDurationMinutes())
                    .average()
                    .orElse(0);
        }
        
        return CcReadTimeDTO.of(
                ccList.size(),
                readCount,
                unreadCount,
                avgReadDuration,
                readRecords
        );
    }

    /**
     * 更新抄送阅读时间
     * 对应系统 /process/updateCcReadTime
     * 
     * @param instId 流程实例ID
     * @param userId 用户ID
     * @return 更新结果
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateCcReadTime(String instId, String userId) {
        log.info("[抄送] 更新阅读时间: instId={}, userId={}", instId, userId);
        
        int updateCount = instCcRepository.updateReadTimeByInstIdAndUserId(
                instId, userId, LocalDateTime.now());
        
        log.info("[抄送] 更新阅读时间完成: instId={}, userId={}, count={}", 
                instId, userId, updateCount);
        return updateCount >= 0;
    }

    /**
     * 更新抄送阅读时间（按抄送ID）
     * 
     * @param ccId 抄送记录ID
     * @return 更新结果
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateCcReadTimeByCcId(Long ccId) {
        log.info("[抄送] 按抄送ID更新阅读时间: ccId={}", ccId);
        
        int rows = instCcRepository.updateReadTimeByCcId(ccId, LocalDateTime.now());
        return rows > 0;
    }

    /**
     * 批量标记用户所有抄送为已读
     * 
     * @param userId 用户ID
     * @return 更新数量
     */
    @Transactional(rollbackFor = Exception.class)
    public int markAllAsRead(String userId) {
        log.info("[抄送] 批量标记已读: userId={}", userId);
        
        int rows = instCcRepository.batchMarkAsReadByUserId(userId, LocalDateTime.now());
        log.info("[抄送] 批量标记已读完成: userId={}, count={}", userId, rows);
        return rows;
    }

    /**
     * 保存实例抄送记录
     * 对应系统 /process/saveInstInfoCc
     * 
     * @param dto 抄送保存DTO
     * @return 抄送记录ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveInstInfoCc(InstCcSaveDTO dto) {
        log.info("[抄送] 保存实例抄送: instId={}, ccUserId={}", dto.getInstId(), dto.getCcUserId());

        // 检查是否已存在相同的抄送记录
        List<InstCc> existingRecords = instCcRepository.findByInstIdAndUserId(
                dto.getInstId(), dto.getCcUserId());

        if (existingRecords != null && !existingRecords.isEmpty()) {
            log.info("[抄送] 抄送记录已存在，跳过: instId={}, ccUserId={}",
                    dto.getInstId(), dto.getCcUserId());
            return existingRecords.get(0).getId();
        }

        InstCc cc = new InstCc();
        cc.setInstId(dto.getInstId());
        cc.setStepId(dto.getStepId());
        cc.setStepName(dto.getStepName());
        cc.setTaskId(dto.getTaskId());
        cc.setCcFormUserId(dto.getCcFormUserId());
        cc.setCcToUserId(dto.getCcUserId());
        cc.setOperator(dto.getOperator());
        cc.setOpinion(dto.getOpinion());
        cc.setCcTime(dto.getCcTime() != null ? dto.getCcTime() : LocalDateTime.now());
        cc.setCreateTime(LocalDateTime.now());
        cc.setReadStatus(0); // 默认未读
        cc.setDelFlag(0);

        instCcRepository.insert(cc);

        log.info("[抄送] 保存实例抄送成功: id={}, instId={}, ccUserId={}",
                cc.getId(), dto.getInstId(), dto.getCcUserId());
        return cc.getId();
    }

    /**
     * 根据实例ID获取抄送列表
     * 
     * @param instId 流程实例ID
     * @return 抄送列表
     */
    public List<InstCc> getByInstId(String instId) {
        return instCcRepository.findByInstId(instId);
    }

    /**
     * 根据用户ID获取抄送列表（被抄送人视角）
     * 
     * @param userId 用户ID
     * @return 抄送列表
     */
    public List<InstCc> getByUserId(String userId) {
        return instCcRepository.findByUserId(userId);
    }

    /**
     * 获取某用户抄送出去的全部记录（cc_form_user_id = 我），抄送时间倒序。
     * <p>【我抄送的】列表专用：按发起人维度取数，不能复用 {@link #getByUserId(String)}，
     * 那条是按接收人查的，两个方向混用会把真实抄送出去的记录全过滤掉。
     *
     * 开发时间：2026-12-04
     * 作者：chenweihua
     *
     * @param userId 抄送发起人ID
     * @return 抄送记录列表，未命中时返回空列表
     */
    public List<InstCc> getByCcFormUserId(String userId) {
        return instCcRepository.findByCcFormUserId(userId);
    }

    /**
     * 获取用户未读抄送数量
     * 
     * @param userId 用户ID
     * @return 未读数量
     */
    public long getUnreadCount(String userId) {
        return instCcRepository.countUnreadByCcUserId(userId);
    }

    /**
     * 获取用户抄送总数
     *
     * @param userId 用户ID
     * @return 抄送总数
     */
    public long getTotalCount(String userId) {
        return instCcRepository.findByUserId(userId).size();
    }

    // ========== 新增方法 ==========

    /**
     * 批量添加抄送
     *
     * @param instanceId 实例ID
     * @param request   抄送请求
     * @return 抄送响应
     */
    @Transactional(rollbackFor = Exception.class)
    public CcResponse addCc(String instanceId, CcSaveRequest request) {
        log.info("[抄送] 批量添加抄送: instanceId={}, userId={}, ccUserIds={}",
                instanceId, request.userId(), request.ccUserIds());

        List<CcResponse.CcUserInfo> successList = new ArrayList<>();

        // 用于通知里展示 processName / stepName
        InstInfo instPo = instInfoRepository.findByInstId(instanceId).orElse(null);
        final String processName = (instPo != null && instPo.getProcessName() != null && !instPo.getProcessName().isBlank())
                ? instPo.getProcessName()
                : (instPo != null && instPo.getName() != null ? instPo.getName() : "流程");

        // 原本在循环里逐条 COUNT 判重，抄送人一多就是 N 次查询；改为进入循环前一次取回本实例已有的抄送对象。
        // 循环里新增成功的 userId 要回写集合：事务内的新记录在 COUNT 版本里能被下一次迭代查到，
        // 要保证「同一次请求里的重复抄送人仍然只插入一条」这一行为不变。
        // 开发时间：2026-10-05
        // 作者：chenweihua
        List<String> ccUserIds = request.ccUserIds() == null ? List.of() : request.ccUserIds();
        Set<String> existedCcUserIds = new HashSet<>(BatchQueryUtil.queryInBatches(
                ccUserIds, BatchQueryUtil.DEFAULT_BATCH_SIZE,
                part -> instCcRepository.findCcToUserIds(instanceId, part)));

        for (String ccUserId : ccUserIds) {
            // 去重检查
            if (existedCcUserIds.contains(ccUserId)) {
                log.info("[抄送] 用户已抄送过，跳过: instanceId={}, ccUserId={}", instanceId, ccUserId);
                continue;
            }

            InstCc cc = new InstCc();
            cc.setInstId(instanceId);
            cc.setStepId(request.stepId());
            cc.setStepName(request.stepName());
            cc.setTaskId(request.taskId());
            cc.setCcFormUserId(request.userId());
            cc.setCcToUserId(ccUserId);
            cc.setOperator(request.userId());
            cc.setOpinion(request.opinion());
            cc.setCcTime(LocalDateTime.now());
            cc.setCreateTime(LocalDateTime.now());
            cc.setReadStatus(0);
            cc.setDelFlag(0);

            instCcRepository.insert(cc);
            log.info("[抄送] 添加抄送成功: id={}, ccUserId={}", cc.getId(), ccUserId);
            // 为空 userId 不入集合：原逻辑里 COUNT 对 NULL 恒为 0，重复空值会被再次插入，此处保持一致。
            if (ccUserId != null) {
                existedCcUserIds.add(ccUserId);
            }

            successList.add(new CcResponse.CcUserInfo(ccUserId, null, cc.getId()));

            // 给抄送人发通知（三渠道统一：站内列表 + 消息中心 + WebSocket 实时弹窗）。
            // 注意：抄送通知不应影响主事务——任何异常仅记日志，不阻断抄送逻辑。
            try {
                notificationApplicationService.sendCarbonCopyNotification(
                        ccUserId, instanceId, processName, request.stepName(), request.opinion());
            } catch (Exception ex) {
                log.warn("[抄送] 发抄送通知失败（不影响抄送逻辑）: instanceId={}, ccUserId={}, err={}",
                        instanceId, ccUserId, ex.getMessage());
            }
        }

        // 写操作日志到 fe_wf_operate_log，供前端日志面板展示。
        try {
            processOperateLogService.addInstOperateLog(
                    instanceId, request.stepId(), null,
                    "ADD_CC",
                    request.userId(), request.userId(),
                    "添加抄送（" + successList.size() + " 人）",
                    request.opinion(),
                    null,
                    null,
                    String.format("{\"ccUserIds\":%s}", request.ccUserIds()));
        } catch (Exception logErr) {
            log.warn("[抄送] 操作日志写入失败（不影响抄送）: instanceId={}, err={}", instanceId, logErr.getMessage());
        }

        return CcResponse.ok(successList.size(), successList);
    }

    /**
     * 获取实例抄送历史
     *
     * @param instanceId 实例ID
     * @return 抄送历史列表
     */
    public List<CcHistoryVO> getCcHistoryByInstId(String instanceId) {
        log.info("[抄送] 获取抄送历史: instanceId={}", instanceId);

        List<InstCc> ccList = instCcRepository.findByInstId(instanceId);
        return ccList.stream()
                .map(cc -> new CcHistoryVO(
                        cc.getId(),
                        cc.getCcFormUserId(),
                        null,  // ccFromUserName 需查询用户服务
                        cc.getCcToUserId(),
                        null,  // ccToUserName 需查询用户服务
                        cc.getStepId(),
                        cc.getStepName(),
                        cc.getOpinion(),
                        cc.getCcTime(),
                        cc.getReadTime(),
                        cc.getReadStatus() != null && cc.getReadStatus() == 1
                ))
                .toList();
    }

    /**
     * 分页获取用户抄送任务
     *
     * @param userId   用户ID
     * @param pageNum  页码
     * @param pageSize 每页数量
     * @return 分页结果
     */
    public PageResult<CcTaskVO> getCcTaskPage(Long userId, Integer pageNum, Integer pageSize) {
        log.info("[抄送] 分页获取抄送任务: userId={}, pageNum={}, pageSize={}", userId, pageNum, pageSize);

        String userIdStr = String.valueOf(userId);
        int offset = (pageNum - 1) * pageSize;

        List<InstCc> ccList = instCcRepository.findByUserIdWithPage(userIdStr, pageSize, offset);
        long total = instCcRepository.countByUserId(userIdStr);

        List<CcTaskVO> voList = ccList.stream()
                .map(cc -> new CcTaskVO(
                        cc.getId(),
                        cc.getInstId(),
                        cc.getProcId(),
                        cc.getProcName(),
                        cc.getTitle(),
                        cc.getStepId(),
                        cc.getStepName(),
                        cc.getStarterId(),
                        cc.getStarterName(),
                        cc.getUrgency(),
                        cc.getCcTime(),
                        cc.getReadTime(),
                        cc.getReadStatus() != null && cc.getReadStatus() == 1
                ))
                .toList();

        return PageResult.of(voList, total, pageNum, pageSize);
    }

    /**
     * 分页获取我抄送的任务（我抄送给别人的）
     * 对应 cc_form_user_id = userId 的记录
     *
     * @param userId   用户ID
     * @param pageNum  页码
     * @param pageSize 每页大小
     * @return 分页结果
     */
    public PageResult<CcTaskVO> getMySentCcPage(Long userId, Integer pageNum, Integer pageSize) {
        log.info("[抄送] 分页获取我抄送的任务: userId={}, pageNum={}, pageSize={}", userId, pageNum, pageSize);

        String userIdStr = String.valueOf(userId);
        int offset = (pageNum - 1) * pageSize;

        List<InstCc> ccList = instCcRepository.findByCcFormUserIdWithPage(userIdStr, pageSize, offset);
        long total = instCcRepository.countCcFromUserActive(userIdStr);

        List<CcTaskVO> voList = ccList.stream()
                .map(cc -> new CcTaskVO(
                        cc.getId(),
                        cc.getInstId(),
                        cc.getProcId(),
                        cc.getProcName(),
                        cc.getTitle(),
                        cc.getStepId(),
                        cc.getStepName(),
                        cc.getStarterId(),
                        cc.getStarterName(),
                        cc.getUrgency(),
                        cc.getCcTime(),
                        cc.getReadTime(),
                        cc.getReadStatus() != null && cc.getReadStatus() == 1
                ))
                .toList();

        return PageResult.of(voList, total, pageNum, pageSize);
    }

    /**
     * 更新抄送阅读时间（Controller调用）
     *
     * @param instanceId 实例ID
     * @param userId    用户ID
     * @return 阅读时间响应
     */
    public CcReadTimeResponse updateReadTime(String instanceId, String userId) {
        log.info("[抄送] 更新阅读时间: instanceId={}, userId={}", instanceId, userId);

        LocalDateTime readTime = LocalDateTime.now();
        instCcRepository.updateReadTimeByInstIdAndUserId(instanceId, userId, readTime);

        return CcReadTimeResponse.ok(readTime);
    }

    /**
     * 删除抄送记录
     *
     * @param ccId 抄送ID
     * @return 删除响应
     */
    @Transactional(rollbackFor = Exception.class)
    public CcResponse deleteCc(Long ccId) {
        log.info("[抄送] 删除抄送: ccId={}", ccId);

        // 写操作日志到 fe_wf_operate_log。
        try {
            InstCc cc = instCcRepository.findById(ccId);
            if (cc != null) {
                processOperateLogService.addInstOperateLog(
                        cc.getInstId(), cc.getStepId(), cc.getTaskId(),
                        "DELETE_CC",
                        cc.getOperator(), cc.getOperator(),
                        "删除抄送（抄送人：" + cc.getCcToUserId() + "）",
                        cc.getOpinion(),
                        null,
                        null,
                        String.format("{\"ccId\":%d,\"ccToUser\":\"%s\"}", ccId, cc.getCcToUserId()));
            }
        } catch (Exception logErr) {
            log.warn("[抄送] 操作日志写入失败（不影响删除）: ccId={}, err={}", ccId, logErr.getMessage());
        }

        int rows = instCcRepository.deleteByCcId(ccId);
        boolean success = rows > 0;

        log.info("[抄送] 删除抄送完成: ccId={}, success={}", ccId, success);
        return success ? CcResponse.ok(0, java.util.List.of()) : CcResponse.fail();
    }
}
