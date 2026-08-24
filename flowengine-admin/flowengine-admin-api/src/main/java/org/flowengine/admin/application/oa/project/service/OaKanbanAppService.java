package org.flowengine.admin.application.oa.project.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.oa.project.dto.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * OA看板应用服务
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class OaKanbanAppService {

    public KanbanBoardDTO getBoard(String projectId) {
        log.info("获取看板数据: projectId={}", projectId);
        KanbanBoardDTO board = new KanbanBoardDTO();
        board.setProjectId(projectId);
        board.setColumns(new ArrayList<>());
        return board;
    }

    public List<KanbanColumnDTO> getColumns() {
        log.info("获取看板列配置");
        List<KanbanColumnDTO> columns = new ArrayList<>();
        // 默认列
        KanbanColumnDTO todo = new KanbanColumnDTO();
        todo.setId("todo");
        todo.setName("待办");
        todo.setType("todo");
        todo.setSort(1);
        columns.add(todo);

        KanbanColumnDTO inProgress = new KanbanColumnDTO();
        inProgress.setId("in_progress");
        inProgress.setName("进行中");
        inProgress.setType("in_progress");
        inProgress.setSort(2);
        columns.add(inProgress);

        KanbanColumnDTO done = new KanbanColumnDTO();
        done.setId("done");
        done.setName("已完成");
        done.setType("done");
        done.setSort(3);
        columns.add(done);

        return columns;
    }

    public void moveTaskToColumn(String taskId, String columnId) {
        log.info("移动任务到指定列: taskId={}, columnId={}", taskId, columnId);
    }

    public String createColumn(KanbanColumnCreateDTO dto) {
        log.info("创建看板列: name={}", dto.getName());
        return UUID.randomUUID().toString();
    }

    public void updateColumn(String id, KanbanColumnCreateDTO dto) {
        log.info("更新看板列: id={}", id);
    }

    public void deleteColumn(String id) {
        log.info("删除看板列: id={}", id);
    }

    public void updateColumnSort(List<String> columnIds) {
        log.info("更新看板列排序: columnIds={}", columnIds);
    }
}
