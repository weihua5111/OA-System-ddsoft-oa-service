package org.flowengine.pm.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.pm.application.support.PmResourceScope;
import org.flowengine.pm.domain.model.entity.PmCapacity;
import org.flowengine.pm.domain.model.entity.PmLeave;
import org.flowengine.pm.domain.model.entity.PmProgram;
import org.flowengine.pm.domain.repository.PmCalendarRepository;
import org.flowengine.pm.domain.repository.PmCapacityRepository;
import org.flowengine.pm.domain.repository.PmLeaveRepository;
import org.flowengine.pm.domain.repository.PmProgramRepository;
import org.flowengine.pm.domain.repository.PmProjectRepository;
import org.flowengine.pm.domain.repository.PmTaskRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * M4 pm P1 纯化后端口的行为补充锁定：编号判重/层级门禁、容量缺省 40h 不落库、请假当日判重。
 * 这些路径在纯化前经由 Wrapper 端口，无法用稳定签名先锁，故在端口纯化后补齐（文案与 null 语义与纯化前一致）。
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PmM4P1PortBehaviorTest extends PmApplicationTestSupport {

    @Mock
    private PmProgramRepository programRepository;
    @Mock
    private PmProjectRepository projectRepository;
    @Mock
    private PmTaskRepository taskRepository;
    @Mock
    private PmCapacityRepository capacityRepository;
    @Mock
    private PmLeaveRepository leaveRepository;
    @Mock
    private PmCalendarRepository calendarRepository;
    @Mock
    private PmResourceScope resourceScope;

    @InjectMocks
    private PmProgramApplicationService programService;
    @InjectMocks
    private PmResourceApplicationService resourceService;

    private static PmProgram program(long id, Long parentId) {
        PmProgram p = new PmProgram();
        p.setId(id);
        p.setName("项目集" + id);
        p.setProgramCode("PRO-" + id);
        p.setParentId(parentId);
        return p;
    }

    @Test
    void program_编号已存在拒绝且文案逐字不变() {
        when(programRepository.countByProgramCode("PRO-1")).thenReturn(1L);
        PmProgram entity = program(9L, null);
        entity.setProgramCode("PRO-1");
        ServiceException e = assertThrows(ServiceException.class, () -> programService.insert(entity));
        assertEquals("项目集编号已存在", e.getMessage());
        verify(programRepository, never()).insert(any());
    }

    @Test
    void program_上级不存在拒绝() {
        when(programRepository.countByProgramCode("PRO-9")).thenReturn(0L);
        when(programRepository.selectById(8L)).thenReturn(null);
        PmProgram entity = program(9L, 8L);
        ServiceException e = assertThrows(ServiceException.class, () -> programService.insert(entity));
        assertEquals("上级项目集不存在", e.getMessage());
    }

    @Test
    void program_层级最多3层() {
        when(programRepository.countByProgramCode("PRO-9")).thenReturn(0L);
        when(programRepository.selectById(8L)).thenReturn(program(8L, 7L));
        when(programRepository.selectById(7L)).thenReturn(program(7L, 6L));
        when(programRepository.selectById(6L)).thenReturn(program(6L, null));
        PmProgram entity = program(9L, 8L);
        ServiceException e = assertThrows(ServiceException.class, () -> programService.insert(entity));
        assertEquals("项目集层级最多 3 层", e.getMessage());
    }

    @Test
    void capacity_未设置返回缺省40h且不落库() {
        when(capacityRepository.selectByUserId(2L)).thenReturn(List.of());
        PmCapacity fallback = resourceService.capacityGet(2L);
        assertEquals(2L, fallback.getUserId());
        assertEquals(BigDecimal.valueOf(40), fallback.getWeeklyHours());
        assertNull(fallback.getId());
        verify(capacityRepository, never()).insert(any());
    }

    @Test
    void leave_当日已有记录拒绝且文案逐字不变() {
        when(leaveRepository.countByUserIdAndLeaveDate(2L, LocalDate.of(2026, 2, 1))).thenReturn(1L);
        PmLeave cmd = new PmLeave();
        cmd.setUserId(2L);
        cmd.setLeaveDate(LocalDate.of(2026, 2, 1));
        cmd.setHours(BigDecimal.ONE);
        ServiceException e = assertThrows(ServiceException.class, () -> resourceService.leavePost(cmd));
        assertEquals("该成员当日已有请假记录，请先删除后再登记", e.getMessage());
        verify(leaveRepository, never()).insert(any());
    }
}