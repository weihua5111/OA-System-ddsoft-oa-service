package org.flowengine.pm.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.pm.domain.model.entity.PmStage;
import org.flowengine.pm.domain.repository.PmProjectRepository;
import org.flowengine.pm.domain.repository.PmStageRepository;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * 阶段与关口应用服务行为锁定（M4 pm P1 剥离前置）：
 * 关口结论白名单、未勾完不给 Go、推进只认上一阶段 Go、乐观锁 409、计划日期顺序。
 * 剥离 MP 注解后本测试原样复跑。
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PmStageApplicationServiceTest extends PmApplicationTestSupport {

    @Mock
    private PmStageRepository stageRepository;
    @Mock
    private PmProjectRepository projectRepository;

    @InjectMocks
    private PmStageApplicationService service;

    private static PmStage stage(long id, int sortNo, String gateResult) {
        PmStage s = new PmStage();
        s.setId(id);
        s.setProjectId(PROJECT_ID);
        s.setName("阶段" + id);
        s.setSortNo(sortNo);
        s.setGateResult(gateResult);
        s.setVersion(1);
        return s;
    }

    @Test
    void gate_结论白名单外拒绝() {
        when(stageRepository.selectById(20L)).thenReturn(stage(20L, 1, null));
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.gate(20L, null, "maybe", null));
        assertEquals("关口结论只能是 go/kill/hold/recycle", e.getMessage());
    }

    @Test
    void gate_检查项未勾完不能给Go() {
        when(stageRepository.selectById(20L)).thenReturn(stage(20L, 1, null));
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.gate(20L, "[{\"item\":\"立项书\",\"done\":false}]", "go", null));
        assertEquals("关口检查项未全部完成，不能给出 Go 结论", e.getMessage());
    }

    @Test
    void gate_版本冲突409文案() {
        when(stageRepository.selectById(20L)).thenReturn(stage(20L, 1, null));
        when(stageRepository.updateWithVersion(any(), eq(1))).thenReturn(0);
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.gate(20L, null, "hold", null));
        assertEquals("阶段已被其他人修改，请刷新后重试", e.getMessage());
        assertEquals(409, e.getCode());
    }

    @Test
    void advance_已处于该阶段拒绝() {
        when(stageRepository.selectById(20L)).thenReturn(stage(20L, 1, "go"));
        PmProject p = project("active");
        p.setCurrentStageId(20L);
        when(permission.requireProject(PROJECT_ID)).thenReturn(p);
        ServiceException e = assertThrows(ServiceException.class, () -> service.advance(20L));
        assertEquals("项目已处于该阶段，无需推进", e.getMessage());
    }

    @Test
    void advance_上一阶段未Go拒绝且文案带阶段名() {
        PmStage target = stage(20L, 2, null);
        when(stageRepository.selectById(20L)).thenReturn(target);
        when(permission.requireProject(PROJECT_ID)).thenReturn(project("active"));
        when(stageRepository.selectByProjectId(PROJECT_ID))
                .thenReturn(List.of(stage(21L, 1, "hold"), target));
        ServiceException e = assertThrows(ServiceException.class, () -> service.advance(20L));
        assertEquals("上一阶段「阶段21」关口评审未通过（Go），不能推进", e.getMessage());
    }

    @Test
    void update_计划结束早于开始拒绝() {
        when(stageRepository.selectById(20L)).thenReturn(stage(20L, 1, null));
        PmStage cmd = new PmStage();
        cmd.setId(20L);
        cmd.setPlannedStart(LocalDate.of(2026, 2, 2));
        cmd.setPlannedEnd(LocalDate.of(2026, 2, 1));
        ServiceException e = assertThrows(ServiceException.class, () -> service.update(cmd));
        assertEquals("计划结束日期不能早于开始日期", e.getMessage());
    }

    @Test
    void 阶段不存在时文案逐字不变() {
        when(stageRepository.selectById(20L)).thenReturn(null);
        ServiceException e = assertThrows(ServiceException.class, () -> service.gate(20L, null, "go", null));
        assertEquals("阶段不存在或已被删除", e.getMessage());
    }
}