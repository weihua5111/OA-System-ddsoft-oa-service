package org.flowengine.crm.attendance.infrastructure.repository;

import org.flowengine.crm.attendance.domain.entity.AttendanceUser;
import org.flowengine.crm.attendance.infrastructure.mapper.AttendanceUserMapper;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceUserPO;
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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link AttendanceUserRepositoryImpl} 适配器契约锁定（冻结区：只锁现状，不修口径）。
 *
 * <p>#27/#29 裁决后更新为新行为：findByLocationId 透传 mapper 真实查询
 * （旧 quirk「恒返回空列表」已修）；saveAll 逐条 insert 并回填 id
 * （旧 quirk「不回填、与 save 不对称」已修，对齐 DailySummary）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
@DisplayName("AttendanceUserRepositoryImpl 适配器契约锁定")
class AttendanceUserRepositoryImplTest {

    @Mock
    private AttendanceUserMapper userMapper;

    @InjectMocks
    private AttendanceUserRepositoryImpl repository;

    private static AttendanceUserPO fullPo() {
        AttendanceUserPO po = new AttendanceUserPO();
        po.setId(1L);
        po.setUserId(7L);
        po.setLocationId(2L);
        po.setUserType("1");
        po.setCreateBy("admin");
        po.setCreateTime(LocalDateTime.of(2026, 12, 1, 9, 0));
        po.setUpdateBy("admin2");
        po.setUpdateTime(LocalDateTime.of(2026, 12, 2, 9, 0));
        po.setDelFlag("0");
        return po;
    }

    private static void assertMapped(AttendanceUser entity, AttendanceUserPO po) {
        assertThat(entity.getId()).isEqualTo(po.getId());
        assertThat(entity.getUserId()).isEqualTo(po.getUserId());
        assertThat(entity.getLocationId()).isEqualTo(po.getLocationId());
        assertThat(entity.getUserType()).isEqualTo(po.getUserType());
        assertThat(entity.getCreateBy()).isEqualTo(po.getCreateBy());
        assertThat(entity.getCreateTime()).isEqualTo(po.getCreateTime());
        assertThat(entity.getUpdateBy()).isEqualTo(po.getUpdateBy());
        assertThat(entity.getUpdateTime()).isEqualTo(po.getUpdateTime());
        assertThat(entity.getDelFlag()).isEqualTo(po.getDelFlag());
    }

    @Test
    @DisplayName("findById / findByUserId：透传全字段映射；无记录返回 null")
    void findById与findByUserId映射() {
        AttendanceUserPO po = fullPo();
        when(userMapper.selectById(1L)).thenReturn(po);
        assertMapped(repository.findById(1L), po);
        when(userMapper.selectById(2L)).thenReturn(null);
        assertThat(repository.findById(2L)).isNull();

        when(userMapper.findByUserId(7L)).thenReturn(po);
        assertMapped(repository.findByUserId(7L), po);
        when(userMapper.findByUserId(8L)).thenReturn(null);
        assertThat(repository.findByUserId(8L)).isNull();
    }

    @Test
    @DisplayName("findByUserType：透传 mapper 列表并逐条映射")
    void findByUserType透传() {
        AttendanceUserPO po = fullPo();
        when(userMapper.findByUserType("1")).thenReturn(List.of(po));
        List<AttendanceUser> list = repository.findByUserType("1");
        assertThat(list).hasSize(1);
        assertMapped(list.get(0), po);
    }

    @Test
    @DisplayName("#27 修复后：findByLocationId 透传 mapper.findByLocationId，逐条映射；无记录返回空列表")
    void findByLocationId透传真实查询() {
        AttendanceUserPO po = fullPo();
        when(userMapper.findByLocationId(2L)).thenReturn(List.of(po));
        List<AttendanceUser> list = repository.findByLocationId(2L);
        assertThat(list).hasSize(1);
        assertMapped(list.get(0), po);
        verify(userMapper).findByLocationId(2L);

        when(userMapper.findByLocationId(3L)).thenReturn(List.of());
        assertThat(repository.findByLocationId(3L)).isEmpty();
    }

    @Test
    @DisplayName("save：转 PO 交 insert 并回填 id")
    void save回填id() {
        when(userMapper.insert(any(AttendanceUserPO.class))).thenAnswer(inv -> {
            AttendanceUserPO po = inv.getArgument(0);
            po.setId(99L);
            return 1;
        });
        AttendanceUser entity = new AttendanceUser();
        entity.setUserId(7L);
        entity.setLocationId(2L);
        entity.setUserType("1");
        repository.save(entity);
        assertThat(entity.getId()).isEqualTo(99L);
    }

    @Test
    @DisplayName("#29 修复后：saveAll 逐条 insert 并回填 id 到领域对象（与 save/DailySummary 对称）")
    void saveAll逐条insert并回填id() {
        when(userMapper.insert(any(AttendanceUserPO.class))).thenAnswer(inv -> {
            AttendanceUserPO po = inv.getArgument(0);
            po.setId(99L);
            return 1;
        });
        AttendanceUser a = new AttendanceUser();
        a.setUserId(7L);
        AttendanceUser b = new AttendanceUser();
        b.setUserId(8L);
        repository.saveAll(List.of(a, b));
        assertThat(a.getId()).isEqualTo(99L);
        assertThat(b.getId()).isEqualTo(99L);
        verify(userMapper, times(2)).insert(any(AttendanceUserPO.class));
    }

    @Test
    @DisplayName("update / deleteById / exists 双方法：原样透传")
    void updateDeleteExists透传() {
        when(userMapper.updateById(any(AttendanceUserPO.class))).thenReturn(1);
        AttendanceUser entity = new AttendanceUser();
        entity.setId(1L);
        repository.update(entity);
        verify(userMapper).updateById(any(AttendanceUserPO.class));

        when(userMapper.deleteById(1L)).thenReturn(1);
        repository.deleteById(1L);
        verify(userMapper).deleteById(1L);

        when(userMapper.existsByUserId(7L)).thenReturn(true);
        assertThat(repository.existsByUserId(7L)).isTrue();
        when(userMapper.existsByUserIdAndLocationId(7L, 2L)).thenReturn(false);
        assertThat(repository.existsByUserIdAndLocationId(7L, 2L)).isFalse();
    }

    @Test
    @DisplayName("mapper 异常原样上抛，不吞不包装")
    void 异常原样上抛() {
        IllegalStateException boom = new IllegalStateException("db down");
        when(userMapper.findByUserId(7L)).thenThrow(boom);
        assertThatThrownBy(() -> repository.findByUserId(7L)).isSameAs(boom);
    }
}