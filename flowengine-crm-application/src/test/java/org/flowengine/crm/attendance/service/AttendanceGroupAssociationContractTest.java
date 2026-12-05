package org.flowengine.crm.attendance.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.crm.attendance.domain.entity.AttendanceGroup;
import org.flowengine.crm.attendance.domain.entity.AttendanceGroupUser;
import org.flowengine.crm.attendance.domain.repository.AttendanceGroupRepository;
import org.flowengine.crm.attendance.domain.repository.AttendanceGroupUserRepository;
import org.flowengine.crm.attendance.domain.repository.AttendanceRuleRepository;
import org.flowengine.crm.attendance.dto.AttendanceGroupRequestDTO;
import org.flowengine.crm.attendance.service.impl.AttendanceGroupApplicationServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 考勤组「关联用户」这条写路径的契约测试。
 *
 * <p>存在的理由不是补覆盖率，而是给一次分层整改上锁：
 * {@code AttendanceGroupApplicationServiceImpl} 原先绕过领域端口，直接注入
 * {@code AttendanceGroupUserMapper} 并在应用层手搭 {@code AttendanceGroupUserPO} 落库，
 * 导致 CI 全绿却真实违反 §2.1（该类包名缺 {@code .application.} 段，R4 的包谓词匹配不到它）。
 * 整改把它改回走 {@link AttendanceGroupUserRepository}，行为等价性只存在于
 * {@code AttendanceGroupUserRepositoryImpl.convertToPO} 的字段映射里——
 * 一旦有人为了「少一层」再把 uuid / delFlag / createBy 中任一项弄丢，
 * 关联数据会静默写错，且没有任何测试会红。这里钉的就是那几项。
 *
 * <p>刻意不断言「不得引用 Mapper」：那条由
 * {@code ModuleBoundaryRulesTests}（M1，按 Maven 模块归属）在生产代码上强制，
 * 比反射查字段类型可靠，也不该在本类的关注点里重复一遍。
 */
@ExtendWith(MockitoExtension.class)
class AttendanceGroupAssociationContractTest {

    @Mock
    private AttendanceGroupRepository groupRepository;
    @Mock
    private AttendanceRuleRepository ruleRepository;
    @Mock
    private AttendanceGroupUserRepository groupUserRepository;

    private AttendanceGroupApplicationServiceImpl newService() {
        return new AttendanceGroupApplicationServiceImpl(
                groupRepository, ruleRepository, groupUserRepository);
    }

    private AttendanceGroupRequestDTO requestWithUsers(List<Long> userIds) {
        AttendanceGroupRequestDTO request = new AttendanceGroupRequestDTO();
        request.setGroupName("研发考勤组");
        request.setStartTime("09:00");
        request.setEndTime("18:00");
        request.setUserIds(userIds);
        return request;
    }

    @Test
    @Tag("dev")
    @Tag("local")
    @DisplayName("关联用户必须逐条经领域端口落库，且 uuid/delFlag/createBy 齐全")
    void createGroup_persists_associations_through_repository_port() {
        when(groupRepository.existsTimeConflict("09:00", "18:00", null)).thenReturn(false);

        newService().createGroup(requestWithUsers(List.of(1001L, 1002L)), "tester");

        ArgumentCaptor<AttendanceGroup> savedGroup = ArgumentCaptor.forClass(AttendanceGroup.class);
        verify(groupRepository).save(savedGroup.capture());
        ArgumentCaptor<AttendanceGroupUser> savedLink = ArgumentCaptor.forClass(AttendanceGroupUser.class);
        verify(groupUserRepository, times(2)).save(savedLink.capture());

        List<AttendanceGroupUser> links = savedLink.getAllValues();
        assertEquals(2, links.size());
        for (AttendanceGroupUser link : links) {
            // uuid 必须与考勤组同一个值，否则关联查不回来
            assertEquals(savedGroup.getValue().getUuid(), link.getUuid(),
                    "关联表 uuid 必须等于考勤组 uuid");
            assertEquals("0", link.getDelFlag(),
                    "delFlag 缺失会让逻辑删除语义失效，必须显式为 0");
            assertEquals("tester", link.getCreateBy());
        }
        assertEquals(List.of(1001L, 1002L), links.stream().map(AttendanceGroupUser::getUserId).toList());
    }

    @Test
    @Tag("dev")
    @Tag("local")
    @DisplayName("时间冲突时必须整体不写：组和关联都不落库")
    void createGroup_rejects_time_conflict_without_writing() {
        when(groupRepository.existsTimeConflict("09:00", "18:00", null)).thenReturn(true);

        assertThrows(ServiceException.class,
                () -> newService().createGroup(requestWithUsers(List.of(1001L)), "tester"));

        verify(groupRepository, never()).save(any(AttendanceGroup.class));
        verify(groupUserRepository, never()).save(any(AttendanceGroupUser.class));
    }

    @Test
    @Tag("dev")
    @Tag("local")
    @DisplayName("未选用户时只建组，不产生空关联写入")
    void createGroup_without_users_skips_associations() {
        when(groupRepository.existsTimeConflict(any(), any(), any())).thenReturn(false);

        newService().createGroup(requestWithUsers(List.of()), "tester");

        verify(groupRepository).save(any(AttendanceGroup.class));
        verify(groupUserRepository, never()).save(any(AttendanceGroupUser.class));
    }
}
