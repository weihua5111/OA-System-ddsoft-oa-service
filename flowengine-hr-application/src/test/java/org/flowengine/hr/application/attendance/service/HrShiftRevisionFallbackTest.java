package org.flowengine.hr.application.attendance.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.attendance.cmd.HrShiftCmd;
import org.flowengine.hr.application.attendance.service.impl.HrShiftApplicationServiceImpl;
import org.flowengine.hr.domain.attendance.entity.HrShift;
import org.flowengine.hr.domain.attendance.repository.HrShiftRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua B4-T4：考勤域 revision 回退先读值钉死（照 core HrHeadcount/payroll HrSalaryStructure 同构）。
 * 冻结 DTO 无 revision 字段——cmd 无 revision 回退先读值更新成功；
 * mock updateById 返 0 仍抛冲突（两并发同读 rev N，先提交者 N+1，后者 WHERE N 失败）——乐观锁并发语义不削弱。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrShiftRevisionFallbackTest {

    private static final Long SHIFT = 600L;
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    @Mock
    private HrShiftRepository shiftRepository;

    @InjectMocks
    private HrShiftApplicationServiceImpl service;

    private HrShift exist() {
        HrShift exist = new HrShift();
        exist.setId(SHIFT);
        exist.setName("标准班");
        exist.setWorkStart("09:00");
        exist.setWorkEnd("18:00");
        exist.setRevision(3);
        return exist;
    }

    @Test
    void update_cmd无revision_回退先读值更新成功() {
        when(shiftRepository.selectById(SHIFT)).thenReturn(exist());
        when(shiftRepository.updateById(any())).thenReturn(1);
        HrShiftCmd cmd = new HrShiftCmd();
        cmd.setId(SHIFT);
        cmd.setRemark("新备注");

        service.update(cmd);

        ArgumentCaptor<HrShift> sc = ArgumentCaptor.forClass(HrShift.class);
        verify(shiftRepository).updateById(sc.capture());
        assertEquals(3, sc.getValue().getRevision(), "cmd 无 revision 用先读值作乐观锁基数");
        assertEquals("新备注", sc.getValue().getRemark());
        assertEquals("标准班", sc.getValue().getName(), "未携带字段保持原值");
    }

    @Test
    void update_写回0行_冲突文案仍抛_回退不削弱并发语义() {
        when(shiftRepository.selectById(SHIFT)).thenReturn(exist());
        when(shiftRepository.updateById(any())).thenReturn(0);
        HrShiftCmd cmd = new HrShiftCmd();
        cmd.setId(SHIFT);
        cmd.setRemark("新备注");

        assertEquals(CONFLICT_MSG,
                assertThrows(ServiceException.class, () -> service.update(cmd)).getMessage());
    }
}