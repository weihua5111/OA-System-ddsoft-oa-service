package org.flowengine.pm.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.pm.domain.model.entity.PmAttachment;
import org.flowengine.pm.domain.model.entity.PmCalendar;
import org.flowengine.pm.domain.model.entity.PmComment;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.pm.domain.repository.PmAttachmentRepository;
import org.flowengine.pm.domain.repository.PmCalendarRepository;
import org.flowengine.pm.domain.repository.PmCommentRepository;
import org.flowengine.pm.domain.repository.PmTaskRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * M4 pm P2a 纯化后端口行为锁定（Comment/Attachment/Calendar）：
 * 对象列表透传、非法 target_type 文案逐字、级联查询入参归位、年度日历区间口径。
 * 与纯化前的差异仅在 Wrapper 下沉为命名方法——此处锁定服务层语义不变。
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("PM P2a 端口行为锁定")
class PmM4P2aPortBehaviorTest extends PmApplicationTestSupport {

    @Mock
    private PmCommentRepository commentRepository;
    @Mock
    private PmAttachmentRepository attachmentRepository;
    @Mock
    private PmCalendarRepository calendarRepository;
    @Mock
    private PmTaskRepository taskRepository;

    @InjectMocks
    private PmCommentApplicationService commentService;
    @InjectMocks
    private PmAttachmentApplicationService attachmentService;
    @InjectMocks
    private PmResourceApplicationService resourceService;

    private void stubProject() {
        PmProject p = new PmProject();
        p.setId(PROJECT_ID);
        when(permission.requireProject(PROJECT_ID)).thenReturn(p);
    }

    @Test
    @DisplayName("comment list：project 目标解析后按命名端口透传仓储结果")
    void comment_列表透传() {
        stubProject();
        PmComment c = new PmComment();
        when(commentRepository.selectByTarget("project", PROJECT_ID)).thenReturn(List.of(c));
        assertSame(c, commentService.list("project", PROJECT_ID).get(0));
        verify(permission).requireView(PROJECT_ID);
    }

    @Test
    @DisplayName("comment list：非法对象类型文案逐字且不再触库")
    void comment_非法类型文案() {
        ServiceException e = assertThrows(ServiceException.class, () -> commentService.list("wiki", 1L));
        assertEquals("对象类型只能是 task/risk/issue/change/milestone/document/project", e.getMessage());
        verify(commentRepository, never()).selectByTarget(any(), any());
    }

    @Test
    @DisplayName("comment list：对象不存在（selectById 返回 null）报「评论对象不存在或已被删除」")
    void comment_对象不存在() {
        when(taskRepository.selectById(404L)).thenReturn(null);
        ServiceException e = assertThrows(ServiceException.class, () -> commentService.list("task", 404L));
        assertEquals("评论对象不存在或已被删除", e.getMessage());
    }

    @Test
    @DisplayName("attachment list：project 目标按命名端口透传；targetId null 拒绝")
    void attachment_列表透传与空参() {
        stubProject();
        PmAttachment a = new PmAttachment();
        when(attachmentRepository.selectByTarget("project", PROJECT_ID)).thenReturn(List.of(a));
        assertSame(a, attachmentService.list("project", PROJECT_ID).get(0));

        ServiceException e = assertThrows(ServiceException.class, () -> attachmentService.list("project", null));
        assertEquals("targetId 不能为空", e.getMessage());
        verify(attachmentRepository, never()).selectByTarget(any(), org.mockito.ArgumentMatchers.isNull());
    }

    @Test
    @DisplayName("resource calendar：年份越界文案逐字；合法年份走 cal_date 区间命名端口")
    void resource_年度日历() {
        ServiceException e = assertThrows(ServiceException.class, () -> resourceService.calendar(1969));
        assertEquals("年份超出支持范围（1970–2100）", e.getMessage());
        verify(calendarRepository, never()).selectByCalDateRange(any(), any());

        PmCalendar row = new PmCalendar();
        when(calendarRepository.selectByCalDateRange(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(List.of(row));
        assertSame(row, resourceService.calendar(2026).get(0));
    }
}
