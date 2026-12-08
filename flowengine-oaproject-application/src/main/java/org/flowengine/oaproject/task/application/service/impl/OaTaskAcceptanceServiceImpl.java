package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.oaproject.task.application.dto.OaTaskAcceptanceCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskAcceptanceVO;
import org.flowengine.oaproject.task.application.dto.OaTaskVO;
import org.flowengine.oaproject.task.application.service.OaTaskAcceptanceService;
import org.flowengine.oaproject.task.application.service.OaTaskLogService;
import org.flowengine.oaproject.task.application.service.OaTaskService;
import org.flowengine.oaproject.task.common.constant.OaTaskStatus;
import org.flowengine.oaproject.task.domain.model.CollabTaskAcceptance;
import org.flowengine.oaproject.task.domain.repository.CollabTaskAcceptanceStorePort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 任务验收服务实现（B-P1-01）
 *
 * <p>单人 mode=single 一次通过即完成任务；会签/逐级 counter/level 需累计
 * 通过人数达到 requiredCount。驳回一律退回进行中，全部留痕。
 * 验收通过/驳回通过 {@link OaTaskService} 驱动任务 9 态状态机。
 *
 */
@Service
public class OaTaskAcceptanceServiceImpl implements OaTaskAcceptanceService {

    /** 待验收 */
    private static final int RESULT_PENDING = 0;
    /** 通过 */
    private static final int RESULT_PASS = 1;
    /** 驳回 */
    private static final int RESULT_REJECT = 2;

    private final CollabTaskAcceptanceStorePort acceptancePort;
    private final OaTaskService taskService;
    private final ObjectMapper objectMapper;
    private final OaTaskLogService taskLogService;

    public OaTaskAcceptanceServiceImpl(CollabTaskAcceptanceStorePort acceptancePort,
                                       OaTaskService taskService,
                                       ObjectMapper objectMapper,
                                       OaTaskLogService taskLogService) {
        this.acceptancePort = acceptancePort;
        this.taskService = taskService;
        this.objectMapper = objectMapper;
        this.taskLogService = taskLogService;
    }

    @Override
    public List<OaTaskAcceptanceVO> listByTask(Long taskId) {
        return acceptancePort.selectList(new QueryWrapper<CollabTaskAcceptance>()
                        .eq("task_id", taskId)
                        .orderByDesc("id"))
                .stream().map(po -> toVO(po, null)).collect(Collectors.toList());
    }

    @Override
    public OaTaskAcceptanceVO detail(Long id) {
        CollabTaskAcceptance po = getOrNull(id);
        if (po == null) {
            throw new com.baomidou.mybatisplus.core.exceptions.MybatisPlusException("验收单不存在: id=" + id);
        }
        return toVO(po, taskService.getTaskDetail(po.getTaskId()).status());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(OaTaskAcceptanceCreateDTO dto, Long userId, String userName) {
        // 先校验任务处于可发起验收状态（待提交/待验收），校验失败抛异常不产生脏单；
        // 事务保证校验成功后落库，避免脏验收单残留。
        requireInAuditStatus(dto.taskId(), userId);
        CollabTaskAcceptance po = acceptancePort.create();
        po.setTaskId(dto.taskId());
        po.setMode(dto.mode());
        po.setResult(RESULT_PENDING);
        po.setPassCount(0);
        // 单人默认需通过 1 人；会签/逐级取入参（缺省 2）
        po.setRequiredCount(resolveRequired(dto.mode(), dto.requiredCount()));
        po.setAcceptanceItems(writeJson(dto.acceptanceItems()));
        po.setCreateBy(userId);
        po.setApproverId(userId);
        po.setApproverName(userName);
        acceptancePort.insert(po);
        // 补操作日志：发起验收（after 拼 mode+明细数）
        taskLogService.record(dto.taskId(), "acceptance", "发起验收", null,
                dto.mode() + "，明细" + (dto.acceptanceItems() == null ? 0 : dto.acceptanceItems().size()) + "项",
                userId, userName);
        return po.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(Long id, Integer score, String comment, Long userId, String userName) {
        CollabTaskAcceptance po = getOrNull(id);
        if (po == null) {
            throw new com.baomidou.mybatisplus.core.exceptions.MybatisPlusException("验收单不存在: id=" + id);
        }
        if (!Objects.equals(po.getResult(), RESULT_PENDING)) {
            throw new com.baomidou.mybatisplus.core.exceptions.MybatisPlusException("该验收单已处理，不能重复操作");
        }
        po.setApproverId(userId);
        po.setApproverName(userName);
        po.setScore(score);
        po.setComment(StringUtils.hasText(comment) ? comment : "验收通过");
        po.setPassCount(Math.max(1, (po.getPassCount() == null ? 0 : po.getPassCount()) + 1));

        boolean reached = po.getPassCount() >= po.getRequiredCount();
        if (reached) {
            po.setResult(RESULT_PASS);
            po.setApproveTime(LocalDateTime.now());
            acceptancePort.updateById(po);
            // 单人/会签达标 → 驱动任务完成态（ACCEPTING→COMPLETED）
            taskService.updateTaskStatus(po.getTaskId(), OaTaskStatus.COMPLETED, userId, userName);
        } else {
            // 会签/逐级未达标：仅记录本次通过，任务仍停留待验收
            acceptancePort.updateById(po);
        }
        // 补操作日志：验收通过（after 拼 score+comment）
        taskLogService.record(po.getTaskId(), "acceptance", "验收通过", null,
                "评分" + score + "：" + po.getComment(), userId, userName);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reject(Long id, String reason, Long userId, String userName) {
        CollabTaskAcceptance po = getOrNull(id);
        if (po == null) {
            throw new com.baomidou.mybatisplus.core.exceptions.MybatisPlusException("验收单不存在: id=" + id);
        }
        if (!Objects.equals(po.getResult(), RESULT_PENDING)) {
            throw new com.baomidou.mybatisplus.core.exceptions.MybatisPlusException("该验收单已处理，不能重复操作");
        }
        if (!StringUtils.hasText(reason)) {
            throw new com.baomidou.mybatisplus.core.exceptions.MybatisPlusException("驳回必须填写原因");
        }
        po.setResult(RESULT_REJECT);
        po.setComment(reason);
        po.setApproverId(userId);
        po.setApproverName(userName);
        po.setApproveTime(LocalDateTime.now());
        acceptancePort.updateById(po);
        // 驳回 → 退回进行中（ACCEPTING/SUBMITTED → IN_PROGRESS），由状态机校验
        taskService.rejectTask(po.getTaskId(), reason, userId, userName);
    }

    /** 任务须处于待提交/待验收态才可发起验收；负责人豁免前置状态（与负责人直改状态同口径）。 */
    private OaTaskVO requireInAuditStatus(Long taskId, Long userId) {
        OaTaskVO task = taskService.getTaskDetail(taskId);
        if (task == null) {
            throw new com.baomidou.mybatisplus.core.exceptions.MybatisPlusException("任务不存在: id=" + taskId);
        }
        // 负责人可直接提交验收（产品决策，同状态直改绕过规则）；
        // 非负责人仍须待提交/待验收，防止未开始任务被发起验收
        if (!Objects.equals(task.ownerId(), userId)
                && !Objects.equals(task.status(), OaTaskStatus.SUBMITTED)
                && !Objects.equals(task.status(), OaTaskStatus.ACCEPTING)) {
            throw new com.baomidou.mybatisplus.core.exceptions.MybatisPlusException(
                    "当前状态不允许发起验收，请先提交任务");
        }
        return task;
    }

    private int resolveRequired(String mode, Integer requiredCount) {
        if (requiredCount != null && requiredCount > 0) {
            return requiredCount;
        }
        return "single".equalsIgnoreCase(mode) ? 1 : 2;
    }

    private CollabTaskAcceptance getOrNull(Long id) {
        return id == null ? null : acceptancePort.selectById(id);
    }

    private String writeJson(List<String> items) {
        try {
            return items == null || items.isEmpty() ? null : objectMapper.writeValueAsString(items);
        } catch (Exception e) {
            return null;
        }
    }

    private List<String> readJson(String json) {
        if (!StringUtils.hasText(json)) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {
            });
        } catch (Exception e) {
            return List.of();
        }
    }

    private OaTaskAcceptanceVO toVO(CollabTaskAcceptance po, Integer taskStatus) {
        return new OaTaskAcceptanceVO(
                po.getId(),
                po.getTaskId(),
                po.getMode(),
                readJson(po.getAcceptanceItems()),
                po.getResult(),
                po.getScore(),
                po.getComment(),
                po.getApproverId(),
                po.getApproverName(),
                po.getPassCount(),
                po.getRequiredCount(),
                po.getApproveTime(),
                resultName(po.getResult())
        );
    }

    private String resultName(Integer result) {
        if (result == null) {
            return "";
        }
        return switch (result) {
            case RESULT_PENDING -> "待验收";
            case RESULT_PASS -> "通过";
            case RESULT_REJECT -> "驳回";
            default -> "未知";
        };
    }
}