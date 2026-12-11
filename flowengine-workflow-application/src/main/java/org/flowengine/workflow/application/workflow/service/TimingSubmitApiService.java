package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.InstTimingSubmit;
import org.flowengine.workflow.domain.model.instance.TimingSubmitMyListRow;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.domain.repository.InstTimingSubmitRepository;
import org.flowengine.workflow.domain.repository.TimingSubmitMyListRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.application.workflow.dto.TimingSubmitRequest;
import org.flowengine.workflow.application.workflow.dto.TimingSubmitResponse;
import org.flowengine.workflow.application.workflow.vo.TimingSubmitMyListVO;
import org.flowengine.workflow.application.workflow.vo.TimingSubmitPageVO;
import org.flowengine.workflow.application.workflow.vo.TimingSubmitStatusVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 定时提交API应用服务
 *
 * <p>提供定时提交的CRUD操作接口。
 *
 * <p>AD-002 第七批：注入收口为 domain 端口（InstTimingSubmitRepository/InstInfoRepository/
 * InstStepQueryRepository/FlowableEngineGateway/TimingSubmitMyListRepository），
 * 方法体逻辑/异常文案/操作日志 11 参原样（含存量参数错位口径，不修）零改动。
 *
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TimingSubmitApiService {

    private static final DateTimeFormatter DF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // 状态常量
    private static final int STATUS_PENDING = 0;
    private static final int STATUS_EXECUTED = 1;
    private static final int STATUS_CANCELLED = 2;

    private final InstTimingSubmitRepository instTimingSubmitRepository;
    private final InstInfoRepository instInfoRepository;
    private final InstStepQueryRepository instStepQueryRepository;
    private final FlowableEngineGateway flowableEngineGateway;
    private final TimingSubmitMyListRepository timingSubmitMyListRepository;
    private final ProcessOperateLogService processOperateLogService;

    /**
     * 设置定时提交
     */
    @Transactional(rollbackFor = Exception.class)
    public TimingSubmitResponse setTimingSubmit(String instanceId, TimingSubmitRequest request) {
        log.info("设置定时提交: instanceId={}, userId={}, submitTime={}",
                instanceId, request.userId(), request.timingSubmitTime());

        // 1. 校验流程实例
        InstInfo instInfo = instInfoRepository.findByInstId(instanceId).orElse(null);
        if (instInfo == null) {
            return TimingSubmitResponse.fail("流程实例不存在: " + instanceId);
        }

        // 2. 校验流程状态
        if (instInfo.getStatus() != 2) {
            return TimingSubmitResponse.fail("流程状态不是进行中，无法设置定时提交");
        }

        // 3. 校验定时提交时间
        if (request.timingSubmitTime().isBefore(LocalDateTime.now())) {
            return TimingSubmitResponse.fail("定时提交时间必须是未来时间");
        }

        // 4. 检查是否已存在待执行的定时提交
        InstTimingSubmit existing = instTimingSubmitRepository.findByTaskId(request.stepId());
        if (existing != null && existing.getStatus() == STATUS_PENDING) {
            return TimingSubmitResponse.fail("该任务已存在待执行的定时提交");
        }

        // 5. 保存定时提交记录
        InstTimingSubmit submit = new InstTimingSubmit();
        submit.setInstId(instanceId);
        submit.setProcId(instInfo.getProcId());
        submit.setStepId(request.stepId());
        submit.setTaskId(request.taskId());
        submit.setSubmitTime(request.timingSubmitTime());
        submit.setSubmitUser(request.userId());
        submit.setStatus(STATUS_PENDING);
        submit.setRemark(request.opinion());
        submit.setTenantId(instInfo.getTenantId());
        submit.setCreateBy(request.userId());
        submit.setCreateTime(LocalDateTime.now());
        submit.setDelFlag(0);

        instTimingSubmitRepository.insert(submit);

        log.info("定时提交保存成功: id={}", submit.getId());

        // 写操作日志到 fe_wf_operate_log，供前端日志面板展示。
        try {
            processOperateLogService.addInstOperateLog(
                    instanceId, request.stepId(), request.taskId(),
                    "SET_TIMING_SUBMIT",
                    request.userId(), request.userId(),
                    "设置定时提交（" + request.timingSubmitTime().format(DF) + "）",
                    request.opinion(),
                    null,
                    null,
                    String.format("{\"submitTime\":\"%s\",\"opinion\":\"%s\"}",
                            request.timingSubmitTime().format(DF),
                            request.opinion() != null ? request.opinion() : ""));
        } catch (Exception logErr) {
            log.warn("[定时提交] 操作日志写入失败（不影响定时提交）: instanceId={}, err={}", instanceId, logErr.getMessage());
        }

        String timeStr = request.timingSubmitTime().format(DF);
        return TimingSubmitResponse.success(submit.getId(), timeStr);
    }

    /**
     * 取消定时提交
     */
    @Transactional(rollbackFor = Exception.class)
    public TimingSubmitResponse cancelTimingSubmit(String instanceId, String userId) {
        log.info("取消定时提交: instanceId={}, userId={}", instanceId, userId);

        // 写操作日志到 fe_wf_operate_log。
        try {
            processOperateLogService.addInstOperateLog(
                    instanceId, null, null,
                    "CANCEL_TIMING_SUBMIT",
                    userId, userId,
                    "取消定时提交",
                    null,
                    null,
                    null,
                    "{}");
        } catch (Exception logErr) {
            log.warn("[定时提交] 操作日志写入失败（不影响取消）: instanceId={}, err={}", instanceId, logErr.getMessage());
        }

        int updated = instTimingSubmitRepository.cancelByInstId(instanceId);
        log.info("取消定时提交完成: instanceId={}, updated={}", instanceId, updated);

        return TimingSubmitResponse.cancelled();
    }

    /**
     * 取消定时提交（按任务ID）
     */
    @Transactional(rollbackFor = Exception.class)
    public TimingSubmitResponse cancelTimingSubmitByTaskId(String taskId, String userId) {
        log.info("取消定时提交: taskId={}, userId={}", taskId, userId);

        InstTimingSubmit existing = instTimingSubmitRepository.findByTaskId(taskId);
        if (existing == null) {
            return TimingSubmitResponse.fail("定时提交记录不存在");
        }

        if (existing.getStatus() != STATUS_PENDING) {
            return TimingSubmitResponse.fail("只能取消待执行的定时提交");
        }

        instTimingSubmitRepository.updateStatus(existing.getId(), STATUS_CANCELLED);
        log.info("取消定时提交成功: id={}", existing.getId());

        return TimingSubmitResponse.cancelled();
    }

    /**
     * 获取定时提交状态
     */
    public TimingSubmitStatusVO getTimingSubmitStatus(String instanceId) {
        List<InstTimingSubmit> list = instTimingSubmitRepository.findByInstId(instanceId);
        if (list == null || list.isEmpty()) {
            return null;
        }

        InstTimingSubmit submit = list.get(0);
        InstInfo instInfo = instInfoRepository.findByInstId(instanceId).orElse(null);

        String stepName = getStepName(submit.getStepId(), instInfo);

        return new TimingSubmitStatusVO(
                submit.getId(),
                submit.getInstId(),
                submit.getTaskId(),
                submit.getStepId(),
                stepName,
                submit.getSubmitTime(),
                getStatusText(submit.getStatus()),
                submit.getRemark(),
                1,
                submit.getCreateTime(),
                null,
                null
        );
    }

    /**
     * 获取定时提交状态（按任务ID）
     */
    public TimingSubmitStatusVO getTimingSubmitStatusByTaskId(String taskId) {
        InstTimingSubmit submit = instTimingSubmitRepository.findByTaskId(taskId);
        if (submit == null) {
            return null;
        }

        InstInfo instInfo = instInfoRepository.findByInstId(submit.getInstId()).orElse(null);
        String stepName = getStepName(submit.getStepId(), instInfo);

        return new TimingSubmitStatusVO(
                submit.getId(),
                submit.getInstId(),
                submit.getTaskId(),
                submit.getStepId(),
                stepName,
                submit.getSubmitTime(),
                getStatusText(submit.getStatus()),
                submit.getRemark(),
                1,
                submit.getCreateTime(),
                null,
                null
        );
    }

    /**
     * 获取当前用户的定时提交列表
     */
    public TimingSubmitPageVO getMyTimingSubmitList(String userId, int pageNum, int pageSize) {
        int offset = (pageNum - 1) * pageSize;

        // 端口返回领域读侧投影；此处转换为应用层 VO
        List<TimingSubmitMyListRow> poList = timingSubmitMyListRepository.listMyTimingSubmit(userId, pageSize, offset);
        long total = timingSubmitMyListRepository.countMyTimingSubmit(userId);

        List<TimingSubmitMyListVO> list = poList.stream()
                .map(po -> new TimingSubmitMyListVO(
                        po.instId(),
                        po.title(),
                        po.timingSubmitTime() != null ? po.timingSubmitTime().format(DF) : null,
                        getStatusText(po.status() != null ? po.status() : STATUS_PENDING),
                        po.createTime() != null ? po.createTime().format(DF) : null
                ))
                .collect(java.util.stream.Collectors.toList());

        return new TimingSubmitPageVO(list, total, pageNum, pageSize);
    }

    /**
     * 执行定时提交
     */
    public void executeSubmitByTaskId(String taskId, String userId, String opinion, Map<String, Object> variables) {
        log.info("执行定时提交: taskId={}, userId={}", taskId, userId);

        // 1. 检查任务是否存在
        var task = flowableEngineGateway.findTaskById(taskId);
        if (task == null) {
            throw new WorkflowBusinessException("任务已不存在: " + taskId);
        }

        // 2. 设置默认变量
        if (variables == null) {
            variables = new HashMap<>();
        }
        variables.put("opinion", opinion);
        variables.put("timingSubmit", true);

        // 3. 执行任务提交
        flowableEngineGateway.completeTask(taskId, variables);

        log.info("定时提交执行成功: taskId={}", taskId);
    }

    // ==================== 私有方法 ====================

    private String getStepName(String stepId, InstInfo instInfo) {
        if (stepId == null || instInfo == null) {
            return null;
        }
        var step = instStepQueryRepository.findOneByInstIdAndStepId(instInfo.getInstId(), stepId);
        return step != null ? step.getStepName() : null;
    }

    private String getStatusText(int status) {
        return switch (status) {
            case 0 -> "pending";
            case 1 -> "executed";
            case 2 -> "cancelled";
            default -> "unknown";
        };
    }
}
