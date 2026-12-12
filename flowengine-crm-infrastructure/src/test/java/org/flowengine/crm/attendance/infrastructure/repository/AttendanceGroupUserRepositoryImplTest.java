package org.flowengine.crm.attendance.infrastructure.repository;

import org.flowengine.crm.attendance.domain.entity.AttendanceGroupUser;
import org.flowengine.crm.attendance.infrastructure.mapper.AttendanceGroupUserMapper;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceGroupUserPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link AttendanceGroupUserRepositoryImpl} 适配器契约锁定（冻结区：只锁现状，不修口径）。
 *
 * <p>#27 裁决后更新为新行为：findByUserId 透传 mapper 真实查询
 * （旧 quirk「恒返回空列表不触 mapper」已修）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
@DisplayName("AttendanceGroupUserRepositoryImpl 适配器契约锁定")
class AttendanceGroupUserRepositoryImplTest {

    @Mock
    private AttendanceGroupUserMapper groupUserMapper;

    @InjectMocks
    private AttendanceGroupUserRepositoryImpl repository;

    private static AttendanceGroupUserPO fullPo() {
        AttendanceGroupUserPO po = new AttendanceGroupUserPO();
        po.setId(1L);
        po.setUuid("g-001");
        po.setUserId(7L);
        po.setCreateBy("admin");
        po.setCreateTime(LocalDateTime.of(2026, 12, 1, 9, 0));
        po.setUpdateBy("admin2");
        po.setUpdateTime(LocalDateTime.of(2026, 12, 2, 9, 0));
        po.setDelFlag("0");
        return po;
    }

    private static void assertMapped(AttendanceGroupUser entity, AttendanceGroupUserPO po) {
        assertThat(entity.getId()).isEqualTo(po.getId());
        assertThat(entity.getUuid()).isEqualTo(po.getUuid());
        assertThat(entity.getUserId()).isEqualTo(po.getUserId());
        assertThat(entity.getCreateBy()).isEqualTo(po.getCreateBy());
        assertThat(entity.getCreateTime()).isEqualTo(po.getCreateTime());
        assertThat(entity.getUpdateBy()).isEqualTo(po.getUpdateBy());
        assertThat(entity.getUpdateTime()).isEqualTo(po.getUpdateTime());
        assertThat(entity.getDelFlag()).isEqualTo(po.getDelFlag());
    }

    @Test
    @DisplayName("findById：透传 selectById 全字段映射；无记录返回 null")
    void findById映射与null() {
        AttendanceGroupUserPO po = fullPo();
        when(groupUserMapper.selectById(1L)).thenReturn(po);
        assertMapped(repository.findById(1L), po);
        when(groupUserMapper.selectById(2L)).thenReturn(null);
        assertThat(repository.findById(2L)).isNull();
    }

    @Test
    @DisplayName("findByUuid：透传 mapper.findByUuid，列表逐条映射保持顺序")
    void findByUuid透传() {
        AttendanceGroupUserPO po = fullPo();
        when(groupUserMapper.findByUuid("g-001")).thenReturn(List.of(po));
        List<AttendanceGroupUser> list = repository.findByUuid("g-001");
        assertThat(list).hasSize(1);
        assertMapped(list.get(0), po);
    }

    @Test
    @DisplayName("#27 修复后：findByUserId 透传 mapper.findByUserId，逐条映射；无记录返回空列表")
    void findByUserId透传真实查询() {
        AttendanceGroupUserPO po = fullPo();
        when(groupUserMapper.findByUserId(7L)).thenReturn(List.of(po));
        List<AttendanceGroupUser> list = repository.findByUserId(7L);
        assertThat(list).hasSize(1);
        assertMapped(list.get(0), po);
        verify(groupUserMapper).findByUserId(7L);

        when(groupUserMapper.findByUserId(8L)).thenReturn(List.of());
        assertThat(repository.findByUserId(8L)).isEmpty();
    }

    @Test
    @DisplayName("save：转 PO 交 insert 并回填 id")
    void save回填id() {
        when(groupUserMapper.insert(any(AttendanceGroupUserPO.class))).thenAnswer(inv -> {
            AttendanceGroupUserPO po = inv.getArgument(0);
            po.setId(99L);
            return 1;
        });
        AttendanceGroupUser entity = new AttendanceGroupUser();
        entity.setUuid("g-001");
        entity.setUserId(7L);
        repository.save(entity);
        assertThat(entity.getId()).isEqualTo(99L);
        verify(groupUserMapper).insert(any(AttendanceGroupUserPO.class));
    }

    @Test
    @DisplayName("deleteById / existsByUserId：原样透传")
    void delete与exists透传() {
        when(groupUserMapper.deleteById(1L)).thenReturn(1);
        repository.deleteById(1L);
        verify(groupUserMapper).deleteById(1L);

        when(groupUserMapper.existsByUserId(7L)).thenReturn(true);
        assertThat(repository.existsByUserId(7L)).isTrue();
        when(groupUserMapper.existsByUserId(8L)).thenReturn(false);
        assertThat(repository.existsByUserId(8L)).isFalse();
    }

    @Test
    @DisplayName("mapper 异常原样上抛；null 列表直接 NPE（现状无防护）")
    void 异常上抛与null列表NPE() {
        IllegalStateException boom = new IllegalStateException("db down");
        when(groupUserMapper.selectById(1L)).thenThrow(boom);
        assertThatThrownBy(() -> repository.findById(1L)).isSameAs(boom);

        when(groupUserMapper.findByUuid("g-001")).thenReturn(null);
        assertThatThrownBy(() -> repository.findByUuid("g-001"))
                .isInstanceOf(NullPointerException.class);
    }
}