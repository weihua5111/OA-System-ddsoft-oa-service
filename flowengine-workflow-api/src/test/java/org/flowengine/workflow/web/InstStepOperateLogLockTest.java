package org.flowengine.workflow.web;

import org.flowengine.common.core.domain.R;
import org.flowengine.common.result.PageResult;
import org.flowengine.workflow.application.workflow.dto.OperateLogQueryDTO;
import org.flowengine.workflow.application.workflow.dto.OperateLogVO;
import org.flowengine.workflow.application.workflow.service.ProcessOperateLogService;
import org.flowengine.workflow.application.workflow.service.TaskFrontendCompatQueryService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * InstStepController.getInstOperateLogList 行为锁定（wfapi1 重构前先写先绿）。
 *
 * <p>锁点：Map→VO 全字段映射（含 Long/Integer 兼容与 operatorName 兜底）、
 * 分页参数双口径解析——删除零调用死方法 convertToOperateLogVO(ProcessOperateLogPO)
 * 及其私有助手后断言一字不改复验（活路径走 convertMapToOperateLogVO，不受影响）。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("InstStepController 操作日志列表映射")
@Tag("dev")
class InstStepOperateLogLockTest {

    @Mock
    private ProcessOperateLogService processOperateLogService;
    @Mock
    private TaskFrontendCompatQueryService taskFrontendCompatQueryService;

    @InjectMocks
    private InstStepController controller;

    private static Map<String, Object> row() {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", 123);
        row.put("logId", "log-1");
        row.put("processInstanceId", "pi-1");
        row.put("stepInstanceId", "si-1");
        row.put("taskId", "t-1");
        row.put("operator", "77");
        row.put("operateType", "submit");
        row.put("operateContent", "提交");
        row.put("action", "submit");
        row.put("comment", "同意");
        row.put("approvalResult", "1");
        row.put("beforeStatus", "draft");
        row.put("afterStatus", "running");
        row.put("operateTime", LocalDateTime.of(2026, 12, 12, 10, 0, 0));
        row.put("ipAddress", "127.0.0.1");
        row.put("userAgent", "ua");
        row.put("extraData", "{\"userName\":\"张三\"}");
        return row;
    }

    private void stubPage(List<Map<String, Object>> rows, long total) {
        Map<String, Object> page = new LinkedHashMap<>();
        page.put("data", rows);
        page.put("totalCount", total);
        when(processOperateLogService.queryPage(any(OperateLogQueryDTO.class))).thenReturn(page);
    }

    @Test
    @DisplayName("Map 行全字段映射为 VO，operator 批量翻译为姓名")
    void 全字段映射与姓名翻译() {
        stubPage(List.of(row()), 1L);
        when(taskFrontendCompatQueryService.findRealNames(List.of("77"))).thenReturn(Map.of("77", "张三"));

        R<PageResult<OperateLogVO>> r = controller.getInstOperateLogList(
                "pi-1", "si-1", "t-1", "77", "submit", 2, null, 10, null);
        OperateLogVO vo = r.getData().getList().get(0);
        assertThat(vo.getId()).isEqualTo(123L);
        assertThat(vo.getLogId()).isEqualTo("log-1");
        assertThat(vo.getProcessInstanceId()).isEqualTo("pi-1");
        assertThat(vo.getStepInstanceId()).isEqualTo("si-1");
        assertThat(vo.getTaskId()).isEqualTo("t-1");
        assertThat(vo.getOperator()).isEqualTo("77");
        assertThat(vo.getOperatorName()).isEqualTo("张三");
        assertThat(vo.getOperateType()).isEqualTo("submit");
        assertThat(vo.getOperateContent()).isEqualTo("提交");
        assertThat(vo.getAction()).isEqualTo("submit");
        assertThat(vo.getComment()).isEqualTo("同意");
        assertThat(vo.getApprovalResult()).isEqualTo("1");
        assertThat(vo.getBeforeStatus()).isEqualTo("draft");
        assertThat(vo.getAfterStatus()).isEqualTo("running");
        assertThat(vo.getOperateTime()).isEqualTo(LocalDateTime.of(2026, 12, 12, 10, 0, 0));
        assertThat(vo.getIpAddress()).isEqualTo("127.0.0.1");
        assertThat(vo.getUserAgent()).isEqualTo("ua");
        assertThat(vo.getExtraData()).isEqualTo("{\"userName\":\"张三\"}");
        assertThat(r.getData().getTotal()).isEqualTo(1L);

        ArgumentCaptor<OperateLogQueryDTO> captor = ArgumentCaptor.forClass(OperateLogQueryDTO.class);
        verify(processOperateLogService).queryPage(captor.capture());
        assertThat(captor.getValue().getPageNum()).isEqualTo(2);
        assertThat(captor.getValue().getPageSize()).isEqualTo(10);
        assertThat(captor.getValue().getInstId()).isEqualTo("pi-1");
    }

    @Test
    @DisplayName("姓名未命中时退回原始 operator；无 operator 时不触发批量翻译")
    void 姓名兜底与空operator() {
        Map<String, Object> row = row();
        row.put("operator", "88");
        stubPage(List.of(row), 1L);
        when(taskFrontendCompatQueryService.findRealNames(List.of("88"))).thenReturn(Map.of());
        R<PageResult<OperateLogVO>> r = controller.getInstOperateLogList(
                null, null, null, null, null, null, null, null, null);
        assertThat(r.getData().getList().get(0).getOperatorName()).isEqualTo("88");

        Map<String, Object> blank = row();
        blank.put("operator", " ");
        stubPage(List.of(blank), 1L);
        org.mockito.Mockito.clearInvocations(taskFrontendCompatQueryService);
        controller.getInstOperateLogList(null, null, null, null, null, null, null, null, null);
        verify(taskFrontendCompatQueryService, never()).findRealNames(anyList());
    }

    @Test
    @DisplayName("分页双口径：pageNum/page 与 pageSize/size 回退，缺省 1/20")
    void 分页双口径解析() {
        stubPage(List.of(), 0L);
        controller.getInstOperateLogList(null, null, null, null, null, null, 3, null, 15);
        ArgumentCaptor<OperateLogQueryDTO> captor = ArgumentCaptor.forClass(OperateLogQueryDTO.class);
        verify(processOperateLogService).queryPage(captor.capture());
        assertThat(captor.getValue().getPageNum()).isEqualTo(3);
        assertThat(captor.getValue().getPageSize()).isEqualTo(15);

        controller.getInstOperateLogList(null, null, null, null, null, null, null, null, null);
        verify(processOperateLogService, org.mockito.Mockito.times(2)).queryPage(captor.capture());
        assertThat(captor.getValue().getPageNum()).isEqualTo(1);
        assertThat(captor.getValue().getPageSize()).isEqualTo(20);
    }
}