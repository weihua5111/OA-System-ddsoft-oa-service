package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.exceptions.MybatisPlusException;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.flowengine.oaproject.task.application.dto.OaTaskNotifyCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskRecurrenceDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskRecurrenceVO;
import org.flowengine.oaproject.task.application.service.OaTaskNotifyService;
import org.flowengine.oaproject.task.application.service.OaTaskRecurrenceService;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.flowengine.oaproject.task.common.constant.OaTaskStatus;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskChecklistPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskRecurrencePO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskRelationPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskChecklistMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskRecurrenceMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskRelationMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 周期任务服务实现（B-P2-06 + P1-04 生成引擎）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
public class OaTaskRecurrenceServiceImpl implements OaTaskRecurrenceService {

    private static final Logger log = LoggerFactory.getLogger(OaTaskRecurrenceServiceImpl.class);

    private final CollabTaskRecurrenceMapper recurrenceMapper;
    private final CollabTaskMapper taskMapper;
    private final CollabTaskChecklistMapper checklistMapper;
    private final CollabTaskRelationMapper relationMapper;
    private final OaTaskNotifyService notifyService;

    public OaTaskRecurrenceServiceImpl(CollabTaskRecurrenceMapper recurrenceMapper,
                                       CollabTaskMapper taskMapper,
                                       CollabTaskChecklistMapper checklistMapper,
                                       CollabTaskRelationMapper relationMapper,
                                       OaTaskNotifyService notifyService) {
        this.recurrenceMapper = recurrenceMapper;
        this.taskMapper = taskMapper;
        this.checklistMapper = checklistMapper;
        this.relationMapper = relationMapper;
        this.notifyService = notifyService;
    }

    @Override
    public List<OaTaskRecurrenceVO> listByTask(Long taskId) {
        return recurrenceMapper.selectList(Wrappers.<CollabTaskRecurrencePO>lambdaQuery()
                        .eq(CollabTaskRecurrencePO::getTaskId, taskId)
                        .orderByAsc(CollabTaskRecurrencePO::getId))
                .stream().map(OaTaskRecurrenceServiceImpl::toVO).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(OaTaskRecurrenceDTO dto, Long userId) {
        CollabTaskRecurrencePO po = new CollabTaskRecurrencePO();
        applyDto(po, dto);
        po.setCreateBy(userId);
        po.setCreateTime(java.time.LocalDateTime.now());
        recurrenceMapper.insert(po);
        return po.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, OaTaskRecurrenceDTO dto, Long userId) {
        CollabTaskRecurrencePO po = getExisting(id);
        applyDto(po, dto);
        recurrenceMapper.updateById(po);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        CollabTaskRecurrencePO po = getExisting(id);
        recurrenceMapper.deleteById(po.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void toggle(Long id, Integer enabled) {
        CollabTaskRecurrencePO po = getExisting(id);
        po.setEnabled(Objects.equals(enabled, 1) ? 1 : 0);
        recurrenceMapper.updateById(po);
    }

    private void applyDto(CollabTaskRecurrencePO po, OaTaskRecurrenceDTO dto) {
        if (dto.taskId() != null) {
            po.setTaskId(dto.taskId());
        }
        if (dto.freq() != null) {
            po.setFreq(dto.freq());
        }
        po.setIntervalNum(dto.intervalNum() == null ? 1 : dto.intervalNum());
        po.setDayOfWeek(dto.dayOfWeek());
        po.setDayOfMonth(dto.dayOfMonth());
        po.setStartDate(dto.startDate());
        po.setEndDate(dto.endDate());
        po.setEnabled(dto.enabled() == null ? 1 : dto.enabled());
    }

    /**
     * P1-04 生成引擎：扫描启用规则，命中今日周期且间隔已到的生成新实例。
     * 实例继承源任务标题/参与人/抄送/标签/项目/检查项，状态重置待开始、进度 0，
     * 计划区间按源任务时长平移到今天；relation 落 recurrence 关联溯源；水位 lastGenDate 防重。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int generateDueInstances() {
        LocalDate today = LocalDate.now();
        List<CollabTaskRecurrencePO> rules = recurrenceMapper.selectList(Wrappers.<CollabTaskRecurrencePO>lambdaQuery()
                .eq(CollabTaskRecurrencePO::getEnabled, 1));
        int generated = 0;
        for (CollabTaskRecurrencePO rule : rules) {
            try {
                if (rule.getStartDate() != null && today.isBefore(rule.getStartDate())) {
                    continue;
                }
                if (rule.getEndDate() != null && today.isAfter(rule.getEndDate())) {
                    continue;
                }
                if (rule.getLastGenDate() != null && !rule.getLastGenDate().isBefore(today)) {
                    continue;
                }
                if (!matchesToday(rule, today) || !intervalElapsed(rule, today)) {
                    continue;
                }
                CollabTaskPO src = taskMapper.selectById(rule.getTaskId());
                if (src == null) {
                    continue;
                }
                createInstance(src, rule, today);
                rule.setLastGenDate(today);
                recurrenceMapper.updateById(rule);
                generated++;
            } catch (Exception e) {
                log.error("[P1-04] 重复任务生成失败 ruleId={}", rule.getId(), e);
            }
        }
        return generated;
    }

    /** 今日是否命中周期（DAILY 恒命中；WEEKLY 按 dayOfWeek CSV 1-7；MONTHLY 按 dayOfMonth） */
    private boolean matchesToday(CollabTaskRecurrencePO rule, LocalDate today) {
        String freq = rule.getFreq() == null ? "DAILY" : rule.getFreq().trim().toUpperCase();
        return switch (freq) {
            case "WEEKLY" -> {
                String dow = rule.getDayOfWeek();
                yield dow != null && List.of(dow.split(",")).stream()
                        .map(String::trim)
                        .anyMatch(s -> s.equals(String.valueOf(today.getDayOfWeek().getValue())));
            }
            case "MONTHLY" -> {
                Integer dom = rule.getDayOfMonth();
                yield dom != null && dom == today.getDayOfMonth();
            }
            default -> true;
        };
    }

    /** 距上次生成是否已满间隔（DAILY 按天 / WEEKLY 按 7×interval 天 / MONTHLY 按月） */
    private boolean intervalElapsed(CollabTaskRecurrencePO rule, LocalDate today) {
        if (rule.getLastGenDate() == null) {
            return true;
        }
        int interval = rule.getIntervalNum() == null || rule.getIntervalNum() < 1 ? 1 : rule.getIntervalNum();
        String freq = rule.getFreq() == null ? "DAILY" : rule.getFreq().trim().toUpperCase();
        long days = ChronoUnit.DAYS.between(rule.getLastGenDate(), today);
        return switch (freq) {
            case "WEEKLY" -> days >= 7L * interval;
            case "MONTHLY" -> ChronoUnit.MONTHS.between(rule.getLastGenDate(), today) >= interval;
            default -> days >= interval;
        };
    }

    private void createInstance(CollabTaskPO src, CollabTaskRecurrencePO rule, LocalDate today) {
        CollabTaskPO inst = new CollabTaskPO();
        inst.setTitle(src.getTitle());
        inst.setDescription(src.getDescription());
        inst.setType(src.getType());
        inst.setCategory(src.getCategory());
        inst.setStatus(OaTaskStatus.PENDING);
        inst.setPriority(src.getPriority());
        inst.setProjectId(src.getProjectId());
        inst.setModuleId(src.getModuleId());
        inst.setDeptId(src.getDeptId());
        inst.setEstHours(src.getEstHours());
        inst.setWeight(src.getWeight());
        inst.setAcceptanceCriteria(src.getAcceptanceCriteria());
        inst.setTags(src.getTags());
        inst.setParticipantIds(src.getParticipantIds());
        inst.setCcIds(src.getCcIds());
        inst.setProjectIds(src.getProjectIds());
        inst.setGoalIds(src.getGoalIds());
        inst.setAssigneeType(src.getAssigneeType());
        inst.setLevel(1);
        inst.setProgress(0);
        inst.setReadFlag(0);
        // 计划区间按源任务时长平移到今天
        long duration = src.getPlanStart() != null && src.getPlanEnd() != null
                ? Math.max(0, ChronoUnit.DAYS.between(src.getPlanStart().toLocalDate(), src.getPlanEnd().toLocalDate()))
                : 0;
        inst.setPlanStart(today.atStartOfDay());
        inst.setPlanEnd(today.plusDays(duration).atStartOfDay());
        inst.setDueDate(today.plusDays(duration).atTime(18, 0));
        inst.setOwnerId(src.getOwnerId());
        inst.setCreatorId(rule.getCreateBy());
        inst.setCreateBy(rule.getCreateBy());
        inst.setUpdateBy(rule.getCreateBy());
        inst.setCreateTime(LocalDateTime.now());
        inst.setUpdateTime(LocalDateTime.now());
        inst.setTaskNo("CT" + IdWorker.getId());
        taskMapper.insert(inst);
        // 审计 M1：根实例 rootId 指向自身，与 copyTask 口径一致
        inst.setRootId(inst.getId());
        taskMapper.updateById(inst);
        // 检查项随实例（重置勾选；不复制子任务，subTaskId 置空）
        List<CollabTaskChecklistPO> items = checklistMapper.selectList(Wrappers.<CollabTaskChecklistPO>lambdaQuery()
                .eq(CollabTaskChecklistPO::getTaskId, src.getId()));
        for (CollabTaskChecklistPO item : items) {
            CollabTaskChecklistPO ci = new CollabTaskChecklistPO();
            ci.setTaskId(inst.getId());
            ci.setTitle(item.getTitle());
            ci.setChecked(0);
            ci.setSortOrder(item.getSortOrder());
            ci.setCheckCycle(item.getCheckCycle());
            ci.setDueDate(item.getDueDate());
            ci.setAssigneeId(item.getAssigneeId());
            ci.setCreateBy(rule.getCreateBy());
            ci.setCreateTime(LocalDateTime.now());
            checklistMapper.insert(ci);
        }
        // 溯源关联：实例 → 源任务
        CollabTaskRelationPO rel = new CollabTaskRelationPO();
        rel.setTaskId(inst.getId());
        rel.setTargetTaskId(src.getId());
        rel.setTargetType("task");
        rel.setRelationType("recurrence");
        rel.setCreateBy(rule.getCreateBy());
        rel.setCreateTime(LocalDateTime.now());
        relationMapper.insert(rel);
        // 通知负责人新实例已生成
        if (inst.getOwnerId() != null) {
            notifyService.sendBatch(List.of(new OaTaskNotifyCreateDTO(inst.getOwnerId(), inst.getId(),
                    "周期任务已生成", "「" + inst.getTitle() + "」的本期任务已生成，请及时处理",
                    "system", 1, "recurrence", inst.getId(), "recurrence:" + inst.getId())));
        }
    }

    private CollabTaskRecurrencePO getExisting(Long id) {
        CollabTaskRecurrencePO po = recurrenceMapper.selectById(id);
        if (po == null) {
            throw new MybatisPlusException("周期任务不存在: id=" + id);
        }
        return po;
    }

    private static OaTaskRecurrenceVO toVO(CollabTaskRecurrencePO po) {
        return new OaTaskRecurrenceVO(po.getId(), po.getTaskId(), po.getFreq(),
                po.getIntervalNum(), po.getDayOfWeek(), po.getDayOfMonth(),
                po.getStartDate(), po.getEndDate(), po.getEnabled(), po.getCreateTime());
    }
}