package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.flowengine.oaproject.task.application.converter.TaskConverter;
import org.flowengine.oaproject.task.application.dto.OaTaskNotifyCreateDTO;
import org.flowengine.oaproject.task.application.service.OaTaskNotifyService;
import org.flowengine.oaproject.task.application.service.OaTaskReminderService;
import org.flowengine.oaproject.task.common.constant.OaTaskStatus;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskNotifyPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskNotifyRulePO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskPO;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskReadPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskNotifyMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskNotifyRuleMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskReadMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 任务提醒调度服务实现（P1-01）
 *
 * <p>三档递进（业界「提前预警→到期提醒→逾期升级」方法论落地）：
 * <ul>
 *   <li>提前预警：截止前 N 天（N 取负责人 notify_rule.advance_days，未配置默认 3），只发负责人；</li>
 *   <li>到期提醒：截止当天，发负责人+参与人；</li>
 *   <li>逾期升级：逾期 1-2 天发负责人+创建人；3-4 天加参与人并升强级别；≥5 天严重逾期强级别。</li>
 * </ul>
 * 每档每任务每天至多一条（mergeKey 含日期，发送前查当日已发记录去重，避免十分钟扫描造成轰炸）；
 * 免打扰/合并由 {@link OaTaskNotifyService#sendBatch} 统一处理。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
public class OaTaskReminderServiceImpl implements OaTaskReminderService {

    private static final Logger log = LoggerFactory.getLogger(OaTaskReminderServiceImpl.class);
    /** 未配置提醒规则时的默认提前预警天数 */
    private static final int DEFAULT_ADVANCE_DAYS = 3;

    private final CollabTaskMapper taskMapper;
    private final CollabTaskNotifyMapper notifyMapper;
    private final CollabTaskNotifyRuleMapper ruleMapper;
    private final CollabTaskReadMapper readMapper;
    private final OaTaskNotifyService notifyService;
    private final org.flowengine.oaproject.task.application.service.OaTaskAutomationService automationService;

    public OaTaskReminderServiceImpl(CollabTaskMapper taskMapper,
                                     CollabTaskNotifyMapper notifyMapper,
                                     CollabTaskNotifyRuleMapper ruleMapper,
                                     CollabTaskReadMapper readMapper,
                                     OaTaskNotifyService notifyService,
                                     org.flowengine.oaproject.task.application.service.OaTaskAutomationService automationService) {
        this.taskMapper = taskMapper;
        this.notifyMapper = notifyMapper;
        this.ruleMapper = ruleMapper;
        this.readMapper = readMapper;
        this.notifyService = notifyService;
        this.automationService = automationService;
    }

    @Override
    public int scanReminders() {
        LocalDate today = LocalDate.now();
        List<CollabTaskPO> tasks = taskMapper.selectList(Wrappers.<CollabTaskPO>lambdaQuery()
                .isNotNull(CollabTaskPO::getDueDate)
                .notIn(CollabTaskPO::getStatus, OaTaskStatus.COMPLETED, OaTaskStatus.CANCELLED, OaTaskStatus.CLOSED));
        // 审计 P1/P2 修复：规则与当日去重集合一次性批量加载，消除每任务/每用户的 N+1 查询
        Map<Long, Integer> advanceMap = new HashMap<>();
        for (CollabTaskNotifyRulePO rule : ruleMapper.selectList(Wrappers.emptyWrapper())) {
            if (rule.getUserId() != null && rule.getAdvanceDays() != null) {
                advanceMap.putIfAbsent(rule.getUserId(), rule.getAdvanceDays());
            }
        }
        Set<String> sentKeys = new HashSet<>();
        LocalDateTime dayStart = today.atStartOfDay();
        for (CollabTaskNotifyPO n : notifyMapper.selectList(Wrappers.<CollabTaskNotifyPO>lambdaQuery()
                .eq(CollabTaskNotifyPO::getBizType, "reminder")
                .ge(CollabTaskNotifyPO::getCreateTime, dayStart))) {
            sentKeys.add(n.getUserId() + ":" + n.getMergeKey());
        }
        int sent = 0;
        for (CollabTaskPO task : tasks) {
            try {
                sent += remindOne(task, today, advanceMap, sentKeys);
            } catch (Exception e) {
                log.error("[P1-01] 单任务提醒失败 taskId={}", task.getId(), e);
            }
        }
        return sent;
    }

    private int remindOne(CollabTaskPO task, LocalDate today, Map<Long, Integer> advanceMap, Set<String> sentKeys) {
        long days = ChronoUnit.DAYS.between(today, task.getDueDate().toLocalDate());
        List<Long> owners = listOf(task.getOwnerId());
        if (days > 0) {
            int advance = advanceMap.getOrDefault(task.getOwnerId(), DEFAULT_ADVANCE_DAYS);
            if (days <= advance) {
                return sendTier(task, owners, 1, "任务临期提醒",
                        "「" + task.getTitle() + "」将于 " + days + " 天后到期，请确认进度是否可控",
                        "advance:" + task.getId() + ":" + today, sentKeys);
            }
            return 0;
        }
        if (days == 0) {
            List<Long> targets = new ArrayList<>(owners);
            targets.addAll(TaskConverter.toLongList(task.getParticipantIds()));
            // P2-12：到期事件触发自动化规则
            automationService.onTaskEvent(task, "due", Map.of());
            return sendTier(task, targets, 1, "任务今日到期",
                    "「" + task.getTitle() + "」今天到期，请提交成果或回复预计完成时间",
                    "due:" + task.getId() + ":" + today, sentKeys);
        }
        long overdue = -days;
        List<Long> targets = new ArrayList<>(owners);
        targets.add(task.getCreatorId());
        int level = 1;
        String label = "任务逾期 " + overdue + " 天";
        if (overdue >= 3) {
            targets.addAll(TaskConverter.toLongList(task.getParticipantIds()));
            level = 2;
        }
        if (overdue >= 5) {
            label = "任务严重逾期 " + overdue + " 天";
        }
        String tier = overdue >= 5 ? "L3" : overdue >= 3 ? "L2" : "L1";
        return sendTier(task, targets, level, label,
                "「" + task.getTitle() + "」已逾期 " + overdue + " 天，请说明延误原因并给出补救计划",
                "overdue:" + task.getId() + ":" + tier + ":" + today, sentKeys);
    }

    /** 按用户当日去重后发送（去重集合由扫描批次预加载，发送后追加，同批不重复发） */
    private int sendTier(CollabTaskPO task, List<Long> targets, int level, String title, String content,
                         String mergeKey, Set<String> sentKeys) {
        List<OaTaskNotifyCreateDTO> dtos = targets.stream()
                .filter(Objects::nonNull)
                .distinct()
                .filter(uid -> !sentKeys.contains(uid + ":" + mergeKey))
                .map(uid -> new OaTaskNotifyCreateDTO(uid, task.getId(), title, content,
                        "system", level, "reminder", task.getId(), mergeKey))
                .collect(Collectors.toList());
        dtos.forEach(d -> sentKeys.add(d.createUserId() + ":" + mergeKey));
        notifyService.sendBatch(dtos);
        return dtos.size();
    }

    @Override
    public int scanUnreadReceipts() {
        LocalDateTime threshold = LocalDateTime.now().minusHours(24);
        // 审计 M2：加上限，避免未读回执随数据增长无界全表扫
        List<CollabTaskReadPO> unread = readMapper.selectList(Wrappers.<CollabTaskReadPO>lambdaQuery()
                .eq(CollabTaskReadPO::getReadFlag, 0)
                .le(CollabTaskReadPO::getCreateTime, threshold)
                .last("LIMIT 5000"));
        Map<Long, List<CollabTaskReadPO>> byUser = unread.stream()
                .filter(r -> r.getUserId() != null)
                .collect(Collectors.groupingBy(CollabTaskReadPO::getUserId));
        LocalDate today = LocalDate.now();
        LocalDateTime dayStart = today.atStartOfDay();
        // 当日已发 unread 提醒批量预加载，消除每用户一次 count 查询
        Set<String> sentUnread = new HashSet<>();
        for (CollabTaskNotifyPO n : notifyMapper.selectList(Wrappers.<CollabTaskNotifyPO>lambdaQuery()
                .eq(CollabTaskNotifyPO::getBizType, "unread")
                .ge(CollabTaskNotifyPO::getCreateTime, dayStart))) {
            sentUnread.add(String.valueOf(n.getUserId()));
        }
        int sent = 0;
        for (Map.Entry<Long, List<CollabTaskReadPO>> entry : byUser.entrySet()) {
            Long uid = entry.getKey();
            String mergeKey = "unread:" + uid + ":" + today;
            if (sentUnread.contains(String.valueOf(uid))) {
                continue;
            }
            notifyService.sendBatch(List.of(new OaTaskNotifyCreateDTO(uid, null, "任务未读提醒",
                    "你有 " + entry.getValue().size() + " 个任务超过 24 小时未读，请及时查看确认",
                    "system", 1, "unread", null, mergeKey)));
            sentUnread.add(String.valueOf(uid));
            sent++;
        }
        return sent;
    }

    private List<Long> listOf(Long id) {
        List<Long> list = new ArrayList<>();
        if (id != null) {
            list.add(id);
        }
        return list;
    }
}