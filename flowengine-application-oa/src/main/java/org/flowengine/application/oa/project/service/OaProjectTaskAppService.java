package org.flowengine.application.oa.project.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.application.oa.project.dto.*;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.community.infrastructure.oa.mapper.FeOaProjectMapper;
import org.flowengine.community.infrastructure.oa.mapper.FeOaProjectMilestoneMapper;
import org.flowengine.community.infrastructure.oa.mapper.FeOaProjectTaskMapper;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectPO;
import org.flowengine.community.infrastructure.oa.persistence.FeOaProjectTaskPO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.flowengine.common.core.utils.SnowflakeIdUtils;

/**
 * OA项目任务应用服务
 *
 * @author 陈伟华
 */
@Service
@Transactional(rollbackFor = Exception.class)
public class OaProjectTaskAppService {

    private static final Logger log = LoggerFactory.getLogger(OaProjectTaskAppService.class);

    private final FeOaProjectTaskMapper taskMapper;
    private final FeOaProjectMapper projectMapper;
    private final FeOaProjectMilestoneMapper milestoneMapper;

    public OaProjectTaskAppService(FeOaProjectTaskMapper taskMapper, FeOaProjectMapper projectMapper, FeOaProjectMilestoneMapper milestoneMapper) {
        this.taskMapper = taskMapper;
        this.projectMapper = projectMapper;
        this.milestoneMapper = milestoneMapper;
    }

    private static final String STATUS_NOT_STARTED = "0";
    private static final String STATUS_ONGOING = "1";
    private static final String STATUS_COMPLETED = "2";
    private static final String STATUS_SUSPENDED = "3";
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    public ProjectTaskListResp listTasks(ProjectTaskQueryDTO query) {
        log.info("查询任务列表: pageNo={}, pageSize={}, projectId={}", query.getPageNo(), query.getPageSize(), query.getProjectId());

        Page<FeOaProjectTaskPO> page = new Page<>(query.getPageNo(), query.getPageSize());
        IPage<FeOaProjectTaskPO> pageResult = taskMapper.selectTaskPage(page, query.getProjectId(), query.getMilestoneId(), query.getKeyword(), query.getStatus(), query.getAssigneeId());

        ProjectTaskListResp resp = new ProjectTaskListResp();
        resp.setPageNo(query.getPageNo());
        resp.setPageSize(query.getPageSize());
        resp.setTotal(pageResult.getTotal());

        List<ProjectTaskItemDTO> items = new ArrayList<>();
        for (FeOaProjectTaskPO po : pageResult.getRecords()) {
            items.add(convertToItemDTO(po));
        }
        resp.setList(items);

        return resp;
    }

    public ProjectTaskDetailDTO getTaskDetail(String id) {
        log.info("获取任务详情: id={}", id);

        FeOaProjectTaskPO po = taskMapper.selectTaskDetailById(id);
        if (po == null) {
            log.warn("任务不存在: id={}", id);
            return null;
        }

        return convertToDetailDTO(po);
    }

    public List<ProjectTaskItemDTO> listTasksByProject(String projectId) {
        log.info("根据项目获取任务列表: projectId={}", projectId);
        List<FeOaProjectTaskPO> list = taskMapper.selectByProjectId(projectId);
        List<ProjectTaskItemDTO> result = new ArrayList<>();
        for (FeOaProjectTaskPO po : list) {
            result.add(convertToItemDTO(po));
        }
        return result;
    }

    public List<ProjectTaskItemDTO> listTasksByMilestone(String milestoneId) {
        log.info("根据里程碑获取任务列表: milestoneId={}", milestoneId);
        List<FeOaProjectTaskPO> list = taskMapper.selectByMilestoneId(milestoneId);
        List<ProjectTaskItemDTO> result = new ArrayList<>();
        for (FeOaProjectTaskPO po : list) {
            result.add(convertToItemDTO(po));
        }
        return result;
    }

    public String createTask(ProjectTaskCreateDTO dto, String username) {
        log.info("创建任务: name={}, projectId={}, username={}", dto.getName(), dto.getProjectId(), username);

        FeOaProjectPO project = projectMapper.selectById(SnowflakeIdUtils.parse(dto.getProjectId()));
        if (project == null) {
            throw new ServiceException("项目不存在");
        }

        FeOaProjectTaskPO po = new FeOaProjectTaskPO();
        po.setId(UUID.randomUUID().toString());
        po.setProjectId(dto.getProjectId());
        po.setMilestoneId(dto.getMilestoneId());
        po.setTaskNo(generateTaskNo());
        po.setName(dto.getName());
        po.setDescription(dto.getDescription());
        po.setStatus(STATUS_NOT_STARTED);
        po.setPriority(dto.getPriority() != null ? dto.getPriority() : 2);
        po.setProgress(0);
        po.setParentId(dto.getParentId());
        po.setLevel(dto.getParentId() != null ? 1 : 0);
        po.setChildTaskFlag(dto.getParentId() != null ? "1" : "0");
        po.setCommentFlag("1");
        po.setAttachmentFlag("1");
        po.setSubtaskCount(0);
        po.setCompletedSubtaskCount(0);
        po.setSort(dto.getSort() != null ? dto.getSort() : 0);
        po.setCreateBy(username);
        po.setCreateTime(LocalDateTime.now());
        po.setDelFlag("0");

        if (StringUtils.hasText(dto.getBeginDate())) {
            po.setBeginDate(LocalDate.parse(dto.getBeginDate(), DATE_FORMATTER).atStartOfDay());
        }
        if (StringUtils.hasText(dto.getEndDate())) {
            po.setEndDate(LocalDate.parse(dto.getEndDate(), DATE_FORMATTER).atStartOfDay());
        }
        if (StringUtils.hasText(dto.getAssigneeId())) {
            po.setAssigneeId(dto.getAssigneeId());
            po.setAssigneeName(dto.getAssigneeName());
            po.setAssigneeImage(dto.getAssigneeImage());
        }
        if (dto.getEstimatedTime() != null) {
            po.setEstimatedTime(dto.getEstimatedTime());
        }
        if (dto.getParentId() != null) {
            FeOaProjectTaskPO parentTask = taskMapper.selectById(dto.getParentId());
            if (parentTask != null) {
                po.setStageId(parentTask.getStageId());
                po.setStageName(parentTask.getStageName());
            }
        }

        taskMapper.insert(po);
        log.info("任务创建成功: id={}", po.getId());

        return po.getId();
    }

    public void updateTask(String id, ProjectTaskCreateDTO dto, String username) {
        log.info("更新任务: id={}, username={}", id, username);

        FeOaProjectTaskPO po = taskMapper.selectById(id);
        if (po == null) {
            log.warn("任务不存在: id={}", id);
            return;
        }

        if (StringUtils.hasText(dto.getName())) {
            po.setName(dto.getName());
        }
        if (dto.getDescription() != null) {
            po.setDescription(dto.getDescription());
        }
        if (dto.getPriority() != null) {
            po.setPriority(dto.getPriority());
        }
        if (dto.getSort() != null) {
            po.setSort(dto.getSort());
        }
        if (dto.getEstimatedTime() != null) {
            po.setEstimatedTime(dto.getEstimatedTime());
        }
        if (StringUtils.hasText(dto.getBeginDate())) {
            po.setBeginDate(LocalDate.parse(dto.getBeginDate(), DATE_FORMATTER).atStartOfDay());
        }
        if (StringUtils.hasText(dto.getEndDate())) {
            po.setEndDate(LocalDate.parse(dto.getEndDate(), DATE_FORMATTER).atStartOfDay());
        }
        if (dto.getMilestoneId() != null) {
            po.setMilestoneId(dto.getMilestoneId());
        }
        po.setUpdateBy(username);
        po.setUpdateTime(LocalDateTime.now());

        taskMapper.updateById(po);
        log.info("任务更新成功: id={}", id);
    }

    public void deleteTask(String id) {
        log.info("删除任务: id={}", id);
        taskMapper.deleteById(id);
        log.info("任务删除成功: id={}", id);
    }

    public void assignTask(String id, String assigneeId, String assigneeName, String assigneeImage) {
        log.info("分配任务: id={}, assigneeId={}", id, assigneeId);
        FeOaProjectTaskPO task = taskMapper.selectById(id);
        if (task == null) {
            throw new ServiceException("任务不存在");
        }
        taskMapper.assignTask(id, assigneeId, assigneeName, assigneeImage, "system");
        if (!STATUS_ONGOING.equals(task.getStatus()) && !STATUS_COMPLETED.equals(task.getStatus())) {
            taskMapper.updateTaskStatus(id, STATUS_ONGOING, "system");
        }
        log.info("任务已分配: id={}", id);
    }

    public void completeTask(String id) {
        log.info("完成任务: id={}", id);
        FeOaProjectTaskPO task = taskMapper.selectById(id);
        if (task == null) {
            throw new ServiceException("任务不存在");
        }
        if (STATUS_COMPLETED.equals(task.getStatus())) {
            throw new ServiceException("任务已完成");
        }
        taskMapper.updateTaskStatus(id, STATUS_COMPLETED, "system");
        taskMapper.updateTaskProgress(id, 100, "system");
        log.info("任务已完成: id={}", id);
    }

    public List<Map<String, String>> getStatusDict() {
        List<Map<String, String>> dict = new ArrayList<>();
        addDictItem(dict, "未开始", STATUS_NOT_STARTED);
        addDictItem(dict, "进行中", STATUS_ONGOING);
        addDictItem(dict, "已完成", STATUS_COMPLETED);
        addDictItem(dict, "已暂停", STATUS_SUSPENDED);
        return dict;
    }

    public List<Map<String, String>> getPriorityDict() {
        List<Map<String, String>> dict = new ArrayList<>();
        addDictItem(dict, "低", "1");
        addDictItem(dict, "中", "2");
        addDictItem(dict, "高", "3");
        addDictItem(dict, "紧急", "4");
        return dict;
    }

    private void addDictItem(List<Map<String, String>> dict, String label, String value) {
        Map<String, String> item = new HashMap<>();
        item.put("label", label);
        item.put("value", value);
        dict.add(item);
    }

    private String generateTaskNo() {
        return "TSK" + System.currentTimeMillis();
    }

    private ProjectTaskItemDTO convertToItemDTO(FeOaProjectTaskPO po) {
        ProjectTaskItemDTO dto = new ProjectTaskItemDTO();
        dto.setId(po.getId());
        dto.setProjectId(po.getProjectId());
        dto.setMilestoneId(po.getMilestoneId());
        dto.setMilestoneName(po.getStageName());
        dto.setTaskNo(po.getTaskNo());
        dto.setName(po.getName());
        dto.setDescription(po.getDescription());
        dto.setStatus(Integer.parseInt(po.getStatus()));
        dto.setStatusName(getStatusName(po.getStatus()));
        dto.setPriority(po.getPriority());
        dto.setPriorityName(getPriorityName(po.getPriority()));
        dto.setProgress(po.getProgress());
        dto.setAssigneeId(po.getAssigneeId());
        dto.setAssigneeName(po.getAssigneeName());
        dto.setAssigneeImage(po.getAssigneeImage());
        dto.setSubtaskCount(po.getSubtaskCount() != null ? po.getSubtaskCount() : 0);
        dto.setCompletedSubtaskCount(po.getCompletedSubtaskCount() != null ? po.getCompletedSubtaskCount() : 0);
        dto.setSort(po.getSort());
        if (po.getBeginDate() != null) {
            dto.setBeginDate(po.getBeginDate().format(DATE_FORMATTER));
        }
        if (po.getEndDate() != null) {
            dto.setEndDate(po.getEndDate().format(DATE_FORMATTER));
        }
        if (po.getCreateTime() != null) {
            dto.setCreateTime(po.getCreateTime().toString());
        }
        return dto;
    }

    private ProjectTaskDetailDTO convertToDetailDTO(FeOaProjectTaskPO po) {
        ProjectTaskDetailDTO dto = new ProjectTaskDetailDTO();
        dto.setId(po.getId());
        dto.setProjectId(po.getProjectId());
        dto.setMilestoneId(po.getMilestoneId());
        dto.setMilestoneName(po.getStageName());
        dto.setTaskNo(po.getTaskNo());
        dto.setName(po.getName());
        dto.setDescription(po.getDescription());
        dto.setStatus(Integer.parseInt(po.getStatus()));
        dto.setStatusName(getStatusName(po.getStatus()));
        dto.setPriority(po.getPriority());
        dto.setPriorityName(getPriorityName(po.getPriority()));
        dto.setProgress(po.getProgress());
        dto.setEstimatedTime(po.getEstimatedTime());
        dto.setActualTime(po.getActualTime());
        dto.setAssigneeId(po.getAssigneeId());
        dto.setAssigneeName(po.getAssigneeName());
        dto.setAssigneeImage(po.getAssigneeImage());
        dto.setSubtaskCount(po.getSubtaskCount() != null ? po.getSubtaskCount() : 0);
        dto.setCompletedSubtaskCount(po.getCompletedSubtaskCount() != null ? po.getCompletedSubtaskCount() : 0);
        dto.setSort(po.getSort());
        dto.setCreateBy(po.getCreateBy());
        if (po.getBeginDate() != null) {
            dto.setBeginDate(po.getBeginDate().format(DATE_FORMATTER));
        }
        if (po.getEndDate() != null) {
            dto.setEndDate(po.getEndDate().format(DATE_FORMATTER));
        }
        if (po.getActualBeginDate() != null) {
            dto.setActualBeginDate(po.getActualBeginDate().format(DATE_FORMATTER));
        }
        if (po.getActualEndDate() != null) {
            dto.setActualEndDate(po.getActualEndDate().format(DATE_FORMATTER));
        }
        if (po.getCreateTime() != null) {
            dto.setCreateTime(po.getCreateTime().toString());
        }
        if (po.getUpdateTime() != null) {
            dto.setUpdateTime(po.getUpdateTime().toString());
        }
        return dto;
    }

    private String getStatusName(String status) {
        return switch (status) {
            case STATUS_NOT_STARTED -> "未开始";
            case STATUS_ONGOING -> "进行中";
            case STATUS_COMPLETED -> "已完成";
            case STATUS_SUSPENDED -> "已暂停";
            default -> "未知";
        };
    }

    private String getPriorityName(Integer priority) {
        if (priority == null) return "中";
        return switch (priority) {
            case 1 -> "低";
            case 2 -> "中";
            case 3 -> "高";
            case 4 -> "紧急";
            default -> "中";
        };
    }
}
