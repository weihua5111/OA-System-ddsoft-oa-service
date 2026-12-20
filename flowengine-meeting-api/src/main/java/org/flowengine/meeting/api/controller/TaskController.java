package org.flowengine.meeting.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.meeting.application.dto.TaskSaveDTO;
import org.flowengine.meeting.application.dto.TaskStatusDTO;
import org.flowengine.meeting.application.service.TaskAppService;
import org.flowengine.meeting.application.vo.TaskVO;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 会议任务接口：任务增删改状态、催办占位端点、列表。
 */
@SaCheckLogin
@RestController("meetingTaskController")
@RequestMapping("/api/meeting")
@RequiredArgsConstructor
public class TaskController {

    private final TaskAppService taskAppService;

    @PostMapping("/task/save")
    public R<TaskVO> save(@RequestBody TaskSaveDTO dto) {
        return R.ok(taskAppService.save(dto));
    }

    @PostMapping("/task/{id}/status")
    public R<TaskVO> changeStatus(@PathVariable Long id, @RequestBody TaskStatusDTO dto) {
        return R.ok(taskAppService.changeStatus(id, dto));
    }

    @PostMapping("/task/{id}/urge")
    public R<Void> urge(@PathVariable Long id) {
        taskAppService.urge(id);
        return R.ok();
    }

    @GetMapping("/{id}/tasks")
    public R<List<TaskVO>> list(@PathVariable Long id) {
        return R.ok(taskAppService.list(id));
    }
}
