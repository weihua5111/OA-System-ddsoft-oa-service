package org.flowengine.superform.application.record;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.application.info.dto.InfoArticleSaveDTO;
import org.flowengine.community.application.info.dto.InfoArticleVO;
import org.flowengine.community.application.info.service.InfoArticleService;
import org.flowengine.community.domain.model.oa.calendar.CalendarEvent;
import org.flowengine.community.domain.repository.oa.CalendarEventRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.okr.application.service.ObjectiveApplicationService;
import org.flowengine.okr.domain.entity.FeOkrObjective;
import org.flowengine.oaproject.task.application.dto.OaTaskCreateDTO;
import org.flowengine.oaproject.task.application.service.OaTaskService;
import org.flowengine.superform.application.SuperFormCollaborationService;
import org.flowengine.superform.domain.model.entity.SuperFormInstanceRecord;
import org.flowengine.superform.domain.repository.SuperFormInstanceRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 超级表单业务记录 tab 的写入
 * <p>
 * 创建走各域既有能力（各域的字段校验、审核流程、状态机都在那边），拿到业务 ID 后
 * 在关联表登记一条 (instanceId, bizType, bizId)，实例详情页据此只显示本实例新建的记录。
 * <p>
 * 关联登记与业务写入必须同事务：业务记录写成功但关联没登记，
 * 这条记录就成了"系统里存在但任何实例都看不到"的孤儿。
 *
 * 新增超级表单业务记录 tab 写入。
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class SuperFormRecordWriteService {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final SuperFormInstanceRecordRepository recordRepository;
    private final SuperFormCollaborationService collaborationService;
    private final OaTaskService oaTaskService;
    private final ObjectiveApplicationService objectiveApplicationService;
    private final InfoArticleService infoArticleService;
    private final CalendarEventRepository calendarEventRepository;

    /**
     * 在实例下新建一条业务记录。
     *
     * @param instanceId 实例ID
     * @param bizType    业务类型（task/schedule/goal/info）
     * @param data       业务数据（各域字段名）
     * @return 新建的业务记录ID
     */
    @Transactional(rollbackFor = Exception.class)
    public String create(Long instanceId, String bizType, Map<String, Object> data) {
        if (StringUtils.isBlank(bizType)) {
            throw new ServiceException("业务类型不能为空");
        }
        if (data == null) {
            data = Map.of();
        }
        String bizId = switch (bizType) {
            case "task" -> createTask(data);
            case "goal" -> createGoal(data);
            case "schedule" -> createSchedule(data);
            case "info" -> createInfo(data);
            default -> throw new ServiceException("不支持的业务类型：" + bizType);
        };
        // 关联登记：与业务写入同事务，缺了这步记录就成了谁都看不到的孤儿
        recordRepository.insert(new SuperFormInstanceRecord()
                .setId(com.baomidou.mybatisplus.core.toolkit.IdWorker.getId())
                .setInstanceId(instanceId)
                .setBizType(bizType)
                .setBizId(bizId)
                .setCreateBy(LoginHelper.getUserIdStr())
                .setCreateTime(LocalDateTime.now())
                .setDelFlag("0"));
        // 新建了一条业务记录，记一条操作日志
        collaborationService.writeLog(instanceId, "create", "record", bizId,
                bizTypeName(bizType), "新建" + bizTypeName(bizType));
        return bizId;
    }

    /**
     * 把一条已存在的业务记录挂到本实例下（不新建业务记录）。
     * <p>
     * 各域的「新建」用的是原业务页面的同一个表单，
     * 只有保存成功之后才知道业务记录 ID——所以只能先在原处新建、再挂到实例。
     * 重复挂同一条记录按幂等处理（已存在就直接返回，不重复插关联行）。
     *
     * @param instanceId 实例ID
     * @param bizType    业务类型（task/schedule/goal/info）
     * @param bizId      业务记录ID
     * @return 业务记录ID
     */
    @Transactional(rollbackFor = Exception.class)
    public String link(Long instanceId, String bizType, String bizId) {
        if (StringUtils.isBlank(bizType)) {
            throw new ServiceException("业务类型不能为空");
        }
        if (StringUtils.isBlank(bizId)) {
            throw new ServiceException("业务记录ID不能为空");
        }
        boolean alreadyLinked = recordRepository.selectByInstanceAndType(instanceId, bizType).stream()
                .anyMatch(record -> bizId.equals(record.getBizId()));
        if (alreadyLinked) {
            return bizId;
        }
        recordRepository.insert(new SuperFormInstanceRecord()
                .setId(com.baomidou.mybatisplus.core.toolkit.IdWorker.getId())
                .setInstanceId(instanceId)
                .setBizType(bizType)
                .setBizId(bizId)
                .setCreateBy(LoginHelper.getUserIdStr())
                .setCreateTime(LocalDateTime.now())
                .setDelFlag("0"));
        // 把已有记录挂进实例，也算一条「新建」
        collaborationService.writeLog(instanceId, "create", "record", bizId,
                bizTypeName(bizType), "新建" + bizTypeName(bizType));
        return bizId;
    }

    /** 业务类型中文名（日志里显示用） */
    private String bizTypeName(String bizType) {
        if (bizType == null) {
            return "记录";
        }
        return switch (bizType) {
            case "task" -> "任务";
            case "schedule" -> "日程";
            case "goal" -> "目标";
            case "info" -> "信息文章";
            default -> bizType;
        };
    }

    /**
     * 取一条关联记录的创建人（权限判定用：协作人只能摘自己挂的记录）。
     * <p>
     * 关联记录没有单独的行主键对外暴露，
     * 按「实例 + 业务类型 + 业务 ID」定位；找不到返回 null，由调用方按无权限处理。
     */
    public String creatorOf(Long instanceId, String bizType, String bizId) {
        if (instanceId == null || bizType == null || bizId == null) {
            return null;
        }
        for (SuperFormInstanceRecord record : recordRepository.selectByInstanceAndType(instanceId, bizType)) {
            if (bizId.equals(record.getBizId())) {
                return record.getCreateBy();
            }
        }
        return null;
    }

    /**
     * 解除记录与实例的关联。
     * <p>
     * 只删关联，不动业务记录本身——业务记录是各域的真实数据，
     * 在实例里删掉一条任务不等于这个任务该从系统里消失。
     */
    @Transactional(rollbackFor = Exception.class)
    public int delete(Long instanceId, String bizType, List<String> bizIds) {
        if (bizIds == null || bizIds.isEmpty()) {
            throw new ServiceException("请选择要删除的记录");
        }
        int deleted = 0;
        for (String bizId : bizIds) {
            if (StringUtils.isBlank(bizId)) {
                continue;
            }
            deleted += recordRepository.deleteByInstanceAndBiz(instanceId, bizType, bizId);
            // 实例里的「删除」语义是移出实例，记一条删除日志
            collaborationService.writeLog(instanceId, "delete", "record", bizId,
                    bizTypeName(bizType), "移出" + bizTypeName(bizType));
        }
        return deleted;
    }

    /** 任务：走协同任务域的既有创建能力 */
    private String createTask(Map<String, Object> data) {
        String title = str(data.get("title"));
        if (StringUtils.isBlank(title)) {
            throw new ServiceException("任务标题不能为空");
        }
        OaTaskCreateDTO dto = new OaTaskCreateDTO(
                title,
                str(data.get("description")),
                str(data.get("type")),
                str(data.get("category")),
                intOf(data.get("priority")),
                longOf(data.get("parentId")),
                longOf(data.get("projectId")),
                longOf(data.get("moduleId")),
                longOf(data.get("deptId")),
                dateTimeOf(data.get("planStart")),
                dateTimeOf(data.get("planEnd")),
                dateTimeOf(data.get("dueDate")),
                intOf(data.get("estHours")),
                intOf(data.get("weight")),
                // 故事点：实例页表单暂未提供该控件，显式传 null
                null,
                str(data.get("acceptanceCriteria")),
                null,
                null,
                null,
                intOf(data.get("status")),
                longOf(data.get("ownerId")),
                null,
                null,
                // OaTaskCreateDTO 新增 customFields（P2-01 自定义字段值）与 setId（P2-06 所属任务集），
                // 实例页表单没有这两类控件，显式传 null，保持与 Excel 导入 / 公开表单建任务同一口径。
                null,
                null,
                // 公开表单建任务暂不指定模块关联，后续在表单里配置时沿用同一 DTO 字段。
                null, null, null);
        Long id = oaTaskService.createTask(dto, LoginHelper.getUserId(), LoginHelper.getUsername());
        return String.valueOf(id);
    }

    /** 目标：走 OKR 域的既有创建能力 */
    private String createGoal(Map<String, Object> data) {
        String title = str(data.get("title"));
        if (StringUtils.isBlank(title)) {
            throw new ServiceException("目标标题不能为空");
        }
        FeOkrObjective objective = new FeOkrObjective();
        objective.setTitle(title);
        objective.setDescription(str(data.get("description")));
        objective.setCycleId(longOf(data.get("cycleId")));
        objective.setParentId(longOf(data.get("parentId")));
        // 负责人/部门缺省为当前登录人：OKR 域把 ownerId 视为必填，
        // 而实例 tab 的表单没有选人控件，不给默认值就必然创建失败。
        objective.setOwnerId(longOf(data.get("ownerId")) != null ? longOf(data.get("ownerId")) : LoginHelper.getUserId());
        objective.setDeptId(longOf(data.get("deptId")) != null ? longOf(data.get("deptId")) : LoginHelper.getDeptId());
        objective.setWeight(decimalOf(data.get("weight")));
        objective.setProgress(intOf(data.get("progress")));
        objective.setStatus(str(data.get("status")));
        objective.setObjectiveType(str(data.get("objectiveType")));
        objective.setProjectId(longOf(data.get("projectId")));
        Long id = objectiveApplicationService.create(objective);
        return String.valueOf(id);
    }

    /** 日程：走社区域的日历事件仓储 */
    private String createSchedule(Map<String, Object> data) {
        String title = str(data.get("title"));
        if (StringUtils.isBlank(title)) {
            throw new ServiceException("日程标题不能为空");
        }
        LocalDateTime startTime = dateTimeOf(data.get("startTime"));
        LocalDateTime endTime = dateTimeOf(data.get("endTime"));
        if (startTime == null || endTime == null) {
            throw new ServiceException("日程的开始时间与结束时间不能为空");
        }
        CalendarEvent event = new CalendarEvent();
        event.setId(com.baomidou.mybatisplus.core.toolkit.IdWorker.getId());
        event.setUserId(LoginHelper.getUserId());
        event.setTitle(title);
        event.setContent(str(data.get("content")));
        event.setStartTime(startTime);
        event.setEndTime(endTime);
        event.setEventType(StringUtils.isBlank(str(data.get("eventType"))) ? "personal" : str(data.get("eventType")));
        event.setRemindMinutes(intOf(data.get("remindMinutes")));
        event.setLocation(str(data.get("location")));
        event.setColor(str(data.get("color")));
        event.setAllDay(Boolean.TRUE.equals(data.get("allDay")));
        event.setCreateBy(LoginHelper.getUserIdStr());
        event.setCreateTime(LocalDateTime.now());
        event.setUpdateBy(LoginHelper.getUserIdStr());
        event.setUpdateTime(LocalDateTime.now());
        event.setDelFlag("0");
        CalendarEvent saved = calendarEventRepository.save(event);
        return String.valueOf(saved.getId());
    }

    /** 信息文章：走社区域的文章发布能力 */
    private String createInfo(Map<String, Object> data) {
        String title = str(data.get("articleTitle"));
        if (StringUtils.isBlank(title)) {
            throw new ServiceException("文章标题不能为空");
        }
        InfoArticleSaveDTO dto = new InfoArticleSaveDTO();
        dto.setArticleTitle(title);
        dto.setArticleContent(str(data.get("articleContent")));
        dto.setModuleId(str(data.get("moduleId")));
        dto.setColumnId(str(data.get("columnId")));
        dto.setClassId(str(data.get("classId")));
        Long id = infoArticleService.publish(dto, LoginHelper.getUserIdStr(),
                LoginHelper.getUsername(), null);
        return String.valueOf(id);
    }

    private String str(Object value) {
        return value == null ? null : value.toString();
    }

    private Integer intOf(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.valueOf(value.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Long longOf(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.valueOf(value.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private BigDecimal decimalOf(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            return BigDecimal.valueOf(number.doubleValue());
        }
        try {
            return new BigDecimal(value.toString().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 时间解析：接受 "yyyy-MM-dd HH:mm:ss" 与 ISO 格式 */
    private LocalDateTime dateTimeOf(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof LocalDateTime dateTime) {
            return dateTime;
        }
        String text = value.toString().trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return LocalDateTime.parse(text, DATE_TIME_FORMATTER);
        } catch (Exception e) {
            try {
                return LocalDateTime.parse(text);
            } catch (Exception ignored) {
                return null;
            }
        }
    }
}
