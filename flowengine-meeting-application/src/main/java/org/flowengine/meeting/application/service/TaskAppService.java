package org.flowengine.meeting.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.meeting.application.dto.TaskSaveDTO;
import org.flowengine.meeting.application.dto.TaskStatusDTO;
import org.flowengine.meeting.application.vo.TaskVO;
import org.flowengine.meeting.domain.model.meeting.entity.MeetingTask;
import org.flowengine.meeting.domain.model.meeting.repository.MeetingTaskRepository;
import org.flowengine.meeting.domain.service.TaskStateMachine;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 会议任务应用服务。mt_task 是会议任务唯一真相源，通过 external_task_id 弱关联 collab-task，不双向同步。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class TaskAppService {

    private final MeetingTaskRepository taskRepository;
    private final MeetingGuard guard;
    private final MeetingLogWriter logWriter;
    private final MeetingAssembler assembler;

    /** 任务新建/编辑合一；字段原样落 mt_task，externalTaskId 有则保存。 */
    public TaskVO save(TaskSaveDTO dto) {
        guard.writable(dto.meetingId());
        if (dto.title() == null || dto.title().isBlank()) {
            throw new ServiceException("任务标题不能为空");
        }
        MeetingTask task = new MeetingTask();
        task.setMeetingId(dto.meetingId());
        task.setTitle(dto.title());
        task.setAssignee(dto.assignee());
        task.setDept(dto.dept());
        task.setDueDate(MeetingCodec.date(dto.due()));
        task.setStatus(dto.status() == null ? TaskStateMachine.TODO : dto.status());
        task.setPriority(dto.priority() == null ? "medium" : dto.priority());
        task.setSource(dto.source());
        task.setDescription(dto.description());
        task.setExternalTaskId(dto.externalTaskId());
        MeetingTask saved = taskRepository.save(task);
        logWriter.append(dto.meetingId(), "新建会议任务", "新建任务：" + dto.title());
        return assembler.task(saved);
    }

    /** 状态流转按矩阵收窄，置 done 时写 done_time。 */
    public TaskVO changeStatus(Long id, TaskStatusDTO dto) {
        MeetingTask task = taskRepository.findById(id)
                .orElseThrow(() -> new ServiceException("任务不存在或已被删除"));
        guard.writable(task.getMeetingId());
        String target = dto.status();
        if (target == null || target.isBlank()) {
            throw new ServiceException("目标状态不能为空");
        }
        TaskStateMachine.requireTransition(task.getStatus(), target);
        task.setStatus(target);
        if (TaskStateMachine.DONE.equals(target)) {
            task.setDoneTime(LocalDateTime.now());
        }
        MeetingTask saved = taskRepository.save(task);
        logWriter.append(task.getMeetingId(), "更新任务状态", "任务「" + task.getTitle() + "」→ " + target);
        return assembler.task(saved);
    }

    /** 催办占位端点：仅写日志留痕，不发通知、不建通知表。 */
    public void urge(Long id) {
        MeetingTask task = taskRepository.findById(id)
                .orElseThrow(() -> new ServiceException("任务不存在或已被删除"));
        guard.writable(task.getMeetingId());
        logWriter.append(task.getMeetingId(), "任务催办", "催办任务：" + task.getTitle());
    }

    public List<TaskVO> list(Long meetingId) {
        return taskRepository.findByMeetingId(meetingId).stream().map(assembler::task).toList();
    }
}
