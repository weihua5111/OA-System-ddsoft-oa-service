package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.TimingSubmitMyListMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.TimingSubmitMyListPO;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstTimingSubmitMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstTimingSubmitPO;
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
 * @author 陈伟华 Developer
 * @since JDK 25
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

    private final InstTimingSubmitMapper instTimingSubmitMapper;
    private final InstInfoMapper instInfoMapper;
    private final InstStepMapper instStepMapper;
    private final FlowableEngineService flowableEngineService;
    private final TimingSubmitMyListMapper timingSubmitMyListMapper;
    private final ProcessOperateLogService processOperateLogService;

    /**
     * 设置定时提交
     */
    @Transactional(rollbackFor = Exception.class)
    public TimingSubmitResponse setTimingSubmit(String instanceId, TimingSubmitRequest request) {
        log.info("设置定时提交: instanceId={}, userId={}, submitTime={}",
                instanceId, request.userId(), request.timingSubmitTime());

        // 1. 校验流程实例
        InstInfoPO instInfo = instInfoMapper.selectByInstId(instanceId);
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
        InstTimingSubmitPO existing = instTimingSubmitMapper.selectByTaskId(request.stepId());
        if (existing != null && existing.getStatus() == STATUS_PENDING) {
            return TimingSubmitResponse.fail("该任务已存在待执行的定时提交");
        }

        // 5. 保存定时提交记录
        InstTimingSubmitPO submit = new InstTimingSubmitPO();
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

        instTimingSubmitMapper.insert(submit);

        log.info("定时提交保存成功: id={}", submit.getId());

        // 20260729-新增：写操作日志到 fe_wf_operate_log，供前端日志面板展示。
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

        // 20260729-新增：写操作日志到 fe_wf_operate_log。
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

        int updated = instTimingSubmitMapper.cancelByInstId(instanceId);
        log.info("取消定时提交完成: instanceId={}, updated={}", instanceId, updated);

        return TimingSubmitResponse.cancelled();
    }

    /**
     * 取消定时提交（按任务ID）
     */
    @Transactional(rollbackFor = Exception.class)
    public TimingSubmitResponse cancelTimingSubmitByTaskId(String taskId, String userId) {
        log.info("取消定时提交: taskId={}, userId={}", taskId, userId);

        InstTimingSubmitPO existing = instTimingSubmitMapper.selectByTaskId(taskId);
        if (existing == null) {
            return TimingSubmitResponse.fail("定时提交记录不存在");
        }

        if (existing.getStatus() != STATUS_PENDING) {
            return TimingSubmitResponse.fail("只能取消待执行的定时提交");
        }

        instTimingSubmitMapper.updateStatus(existing.getId(), STATUS_CANCELLED);
        log.info("取消定时提交成功: id={}", existing.getId());

        return TimingSubmitResponse.cancelled();
    }

    /**
     * 获取定时提交状态
     */
    public TimingSubmitStatusVO getTimingSubmitStatus(String instanceId) {
        List<InstTimingSubmitPO> list = instTimingSubmitMapper.selectByInstId(instanceId);
        if (list == null || list.isEmpty()) {
            return null;
        }

        InstTimingSubmitPO submit = list.get(0);
        InstInfoPO instInfo = instInfoMapper.selectByInstId(instanceId);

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
        InstTimingSubmitPO submit = instTimingSubmitMapper.selectByTaskId(taskId);
        if (submit == null) {
            return null;
        }

        InstInfoPO instInfo = instInfoMapper.selectByInstId(submit.getInstId());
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

        // 20261015-下沉后：Mapper 归属 infrastructure 层，返回 PO；此处转换为应用层 VO
        List<TimingSubmitMyListPO> poList = timingSubmitMyListMapper.selectMyTimingSubmitList(userId, pageSize, offset);
        long total = timingSubmitMyListMapper.countMyTimingSubmitList(userId);

        List<TimingSubmitMyListVO> list = poList.stream()
                .map(po -> new TimingSubmitMyListVO(
                        po.getInstId(),
                        po.getTitle(),
                        po.getTimingSubmitTime() != null ? po.getTimingSubmitTime().format(DF) : null,
                        getStatusText(po.getStatus() != null ? po.getStatus() : STATUS_PENDING),
                        po.getCreateTime() != null ? po.getCreateTime().format(DF) : null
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
        var task = flowableEngineService.getTaskById(taskId);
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
        flowableEngineService.completeTask(taskId, variables);

        log.info("定时提交执行成功: taskId={}", taskId);
    }

    // ==================== 私有方法 ====================

    private String getStepName(String stepId, InstInfoPO instInfo) {
        if (stepId == null || instInfo == null) {
            return null;
        }
        var step = instStepMapper.selectByInstIdAndStepId(instInfo.getInstId(), stepId);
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
