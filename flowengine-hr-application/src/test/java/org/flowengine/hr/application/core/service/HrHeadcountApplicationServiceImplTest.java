package org.flowengine.hr.application.core.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.core.cmd.HrHeadcountCmd;
import org.flowengine.hr.application.core.service.impl.HrHeadcountApplicationServiceImpl;
import org.flowengine.hr.domain.core.entity.HrHeadcount;
import org.flowengine.hr.domain.core.repository.HrHeadcountRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B0-T7 编制校验单测（覆盖清单 #3 + #10 先读后改/乐观锁 + Minor#5 删除审计）。
 * 钉住：部门×岗位×年度是编制身份 —— 重复 create 拒绝、不同 year 放行、update 不迁移身份字段；
 * update 读整行合并只改 count/reason/remark；B4-T4：cmd 无 revision 回退先读值更新成功，updateById=0 仍按冲突文案拒绝；
 * remove 透传登录操作人（deleteByIds 二参签名）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrHeadcountApplicationServiceImplTest {

    private static final Long DEPT = 201L;
    private static final Long POST = 301L;
    private static final String OPERATOR = "9001";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    @Mock
    private HrHeadcountRepository headcountRepository;

    @InjectMocks
    private HrHeadcountApplicationServiceImpl service;

    private MockedStatic<LoginHelper> login() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class, org.mockito.Mockito.withSettings().strictness(org.mockito.quality.Strictness.LENIENT));
        login.when(LoginHelper::getUserIdStr).thenReturn(OPERATOR);
        return login;
    }

    private HrHeadcountCmd cmd(Integer year) {
        HrHeadcountCmd cmd = new HrHeadcountCmd();
        cmd.setDeptId(DEPT);
        cmd.setPostId(POST);
        cmd.setYear(year);
        cmd.setCount(12);
        cmd.setReason("扩编");
        return cmd;
    }

    private HrHeadcount exist() {
        HrHeadcount entity = new HrHeadcount();
        entity.setId(71L);
        entity.setDeptId(DEPT);
        entity.setPostId(POST);
        entity.setYear(2026);
        entity.setCount(10);
        entity.setReason("旧理由");
        entity.setRemark("旧备注");
        entity.setRevision(3);
        return entity;
    }

    @Test
    void 新建_无重复_落库审计与初始版本() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(headcountRepository.selectByDeptPostYear(DEPT, POST, 2026)).thenReturn(null);
            when(headcountRepository.insert(any(HrHeadcount.class))).thenReturn(71L);

            assertEquals(71L, service.create(cmd(2026)));

            ArgumentCaptor<HrHeadcount> saved = ArgumentCaptor.forClass(HrHeadcount.class);
            verify(headcountRepository).insert(saved.capture());
            assertEquals(DEPT, saved.getValue().getDeptId());
            assertEquals(POST, saved.getValue().getPostId());
            assertEquals(2026, saved.getValue().getYear());
            assertEquals(12, saved.getValue().getCount());
            assertEquals(OPERATOR, saved.getValue().getCreateBy());
            assertEquals(OPERATOR, saved.getValue().getUpdateBy());
            assertEquals(0, saved.getValue().getRevision());
            assertEquals("0", saved.getValue().getDelFlag());
        }
    }

    @Test
    void 新建_同部门岗位年度重复_拒绝零写入() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(headcountRepository.selectByDeptPostYear(DEPT, POST, 2026)).thenReturn(exist());

            assertEquals("该部门×岗位×年度已有编制记录，请直接修改",
                    assertThrows(ServiceException.class, () -> service.create(cmd(2026))).getMessage());
            verify(headcountRepository, never()).insert(any());
        }
    }

    @Test
    void 新建_不同年度_放行() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(headcountRepository.selectByDeptPostYear(DEPT, POST, 2027)).thenReturn(null);
            when(headcountRepository.insert(any(HrHeadcount.class))).thenReturn(72L);

            assertEquals(72L, service.create(cmd(2027)));
            verify(headcountRepository).selectByDeptPostYear(DEPT, POST, 2027);
        }
    }

    @Test
    void 新建_必填缺失与负数_逐项中文拒绝() {
        HrHeadcountCmd noDept = cmd(2026);
        noDept.setDeptId(null);
        assertEquals("请选择部门", assertThrows(ServiceException.class, () -> service.create(noDept)).getMessage());

        HrHeadcountCmd noPost = cmd(2026);
        noPost.setPostId(null);
        assertEquals("请选择岗位", assertThrows(ServiceException.class, () -> service.create(noPost)).getMessage());

        HrHeadcountCmd noYear = cmd(null);
        assertEquals("请填写编制年度", assertThrows(ServiceException.class, () -> service.create(noYear)).getMessage());

        HrHeadcountCmd negative = cmd(2026);
        negative.setCount(-1);
        assertEquals("编制人数不能为负数",
                assertThrows(ServiceException.class, () -> service.create(negative)).getMessage());
        verify(headcountRepository, never()).insert(any());
    }

    @Test
    void 修改_先读后改_只改count_身份字段与未携带字段保持原值() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrHeadcount exist = exist();
            when(headcountRepository.selectById(71L)).thenReturn(exist);
            when(headcountRepository.updateById(exist)).thenReturn(1);

            HrHeadcountCmd cmd = new HrHeadcountCmd();
            cmd.setId(71L);
            cmd.setCount(15);
            cmd.setRevision(3);
            // 故意携带不同的身份字段，验证 update 不迁移
            cmd.setDeptId(999L);
            cmd.setPostId(999L);
            cmd.setYear(2099);
            service.update(cmd);

            ArgumentCaptor<HrHeadcount> saved = ArgumentCaptor.forClass(HrHeadcount.class);
            verify(headcountRepository).updateById(saved.capture());
            assertEquals(15, saved.getValue().getCount());
            assertEquals("旧理由", saved.getValue().getReason(), "未携带字段保持库中原值");
            assertEquals("旧备注", saved.getValue().getRemark());
            assertEquals(DEPT, saved.getValue().getDeptId(), "deptId 是身份字段不迁移");
            assertEquals(POST, saved.getValue().getPostId());
            assertEquals(2026, saved.getValue().getYear());
            assertEquals(3, saved.getValue().getRevision(), "显式携带客户端 revision 作乐观锁基数");
            assertEquals(OPERATOR, saved.getValue().getUpdateBy());
        }
    }

    @Test
    void 修改_cmd无revision_回退先读值更新成功() {
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段——后台态编辑 payload 不带 revision，
        // 回退先读值作乐观锁基数，不再前置拒绝
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrHeadcount exist = exist();
            when(headcountRepository.selectById(71L)).thenReturn(exist);
            when(headcountRepository.updateById(exist)).thenReturn(1);

            HrHeadcountCmd noRev = new HrHeadcountCmd();
            noRev.setId(71L);
            noRev.setCount(15);
            service.update(noRev);

            ArgumentCaptor<HrHeadcount> saved = ArgumentCaptor.forClass(HrHeadcount.class);
            verify(headcountRepository).updateById(saved.capture());
            assertEquals(3, saved.getValue().getRevision(), "cmd 无 revision 用先读值作乐观锁基数");
            assertEquals(15, saved.getValue().getCount());
        }
    }

    @Test
    void 修改_写回0行_冲突文案仍抛() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            HrHeadcount exist = exist();
            when(headcountRepository.selectById(71L)).thenReturn(exist);
            when(headcountRepository.updateById(exist)).thenReturn(0);

            HrHeadcountCmd stale = new HrHeadcountCmd();
            stale.setId(71L);
            stale.setCount(15);
            stale.setRevision(1);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(stale)).getMessage());

            // B4-T4：回退先读值不削弱并发语义——两并发同读 rev N，先提交者 N+1，后者 WHERE N 返 0 仍抛
            HrHeadcountCmd noRev = new HrHeadcountCmd();
            noRev.setId(71L);
            noRev.setCount(15);
            assertEquals(CONFLICT_MSG,
                    assertThrows(ServiceException.class, () -> service.update(noRev)).getMessage());
        }
    }

    @Test
    void 删除_透传登录操作人_空列表拒绝() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            service.remove(List.of(71L, 72L));
            verify(headcountRepository).deleteByIds(List.of(71L, 72L), OPERATOR);
        }
        assertEquals("请选择要删除的编制记录",
                assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
        org.mockito.Mockito.verifyNoMoreInteractions(headcountRepository);
    }
}