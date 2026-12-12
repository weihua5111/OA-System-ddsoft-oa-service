package org.flowengine.pm.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.pm.domain.model.entity.PmProgram;
import org.flowengine.pm.domain.repository.PmProgramRepository;
import org.flowengine.pm.domain.repository.PmProjectRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 项目集应用服务行为锁定（M4 pm P1 剥离前置）：
 * 既有规则/异常文案/null 语义逐字钉死——名称必填、乐观锁 409/500 双分支、
 * patch 仅非 null 字段写库、删除前子项目门禁。剥离 MP 注解后本测试原样复跑。
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PmProgramApplicationServiceTest extends PmApplicationTestSupport {

    @Mock
    private PmProgramRepository programRepository;
    @Mock
    private PmProjectRepository projectRepository;

    @InjectMocks
    private PmProgramApplicationService service;

    private static PmProgram existing(int version) {
        PmProgram p = new PmProgram();
        p.setId(9L);
        p.setName("既有项目集");
        p.setProgramCode("PRO-1");
        p.setVersion(version);
        return p;
    }

    @Test
    void get_不存在时文案逐字不变() {
        when(programRepository.selectById(9L)).thenReturn(null);
        ServiceException e = assertThrows(ServiceException.class, () -> service.get(9L));
        assertEquals("项目集不存在或已被删除", e.getMessage());
    }

    @Test
    void insert_名称空白拒绝且不触库() {
        PmProgram entity = new PmProgram();
        entity.setName("  ");
        ServiceException e = assertThrows(ServiceException.class, () -> service.insert(entity));
        assertEquals("项目集名称不能为空", e.getMessage());
        verify(programRepository, never()).insert(any());
    }

    @Test
    void update_版本冲突返回409与刷新文案() {
        when(programRepository.selectById(9L)).thenReturn(existing(2));
        when(programRepository.updateWithVersion(any(), eq(2))).thenReturn(0);
        PmProgram cmd = new PmProgram();
        cmd.setId(9L);
        cmd.setVersion(2);
        ServiceException e = assertThrows(ServiceException.class, () -> service.update(cmd));
        assertEquals("项目集已被其他人修改，请刷新后重试", e.getMessage());
        assertEquals(409, e.getCode());
    }

    @Test
    void update_未带版本号命中0行按不存在处理() {
        when(programRepository.selectById(9L)).thenReturn(existing(2));
        when(programRepository.updateWithVersion(any(), eq(null))).thenReturn(0);
        PmProgram cmd = new PmProgram();
        cmd.setId(9L);
        ServiceException e = assertThrows(ServiceException.class, () -> service.update(cmd));
        assertEquals("项目集不存在或已被删除", e.getMessage());
        assertEquals(500, e.getCode());
    }

    @Test
    void update_patch仅非null字段写库且返回版本加一() {
        when(programRepository.selectById(9L)).thenReturn(existing(2));
        when(programRepository.updateWithVersion(any(), eq(2))).thenReturn(1);
        PmProgram cmd = new PmProgram();
        cmd.setId(9L);
        cmd.setVersion(2);
        cmd.setName("新名字");
        Integer next = service.update(cmd);
        assertEquals(3, next);
        ArgumentCaptor<PmProgram> captor = ArgumentCaptor.forClass(PmProgram.class);
        verify(programRepository).updateWithVersion(captor.capture(), eq(2));
        PmProgram patch = captor.getValue();
        assertEquals("新名字", patch.getName());
        assertNull(patch.getDescription());
        assertNull(patch.getStatus());
        assertNull(patch.getProgramCode());
        assertEquals("1", patch.getUpdateBy());
        assertNotNull(patch.getUpdateTime());
    }

    @Test
    void delete_空清单拒绝() {
        ServiceException e = assertThrows(ServiceException.class, () -> service.delete(List.of()));
        assertEquals("请选择要删除的项目集", e.getMessage());
    }

    @Test
    void delete_仍有子项目时拒绝且文案逐字不变() {
        when(projectRepository.selectCount(any())).thenReturn(1L);
        ServiceException e = assertThrows(ServiceException.class, () -> service.delete(List.of(9L)));
        assertEquals("项目集下仍有项目，请先移除或迁移项目", e.getMessage());
        verify(programRepository, never()).deleteByIds(any());
    }
}