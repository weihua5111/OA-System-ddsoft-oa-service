package org.flowengine.crm.attendance.infrastructure.repository;

import org.flowengine.crm.attendance.domain.entity.AttendanceConfig;
import org.flowengine.crm.attendance.infrastructure.mapper.AttendanceConfigMapper;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceConfigPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link AttendanceConfigRepositoryImpl} 适配器契约锁定（冻结区：只锁现状，不修口径）。
 *
 * <p>钉死：findConfig 全字段映射与 null 语义、save 回填自增 id、update 不回填、
 * getLimitEnabled 的 null → "0" 兜底、mapper 异常原样上抛。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
@DisplayName("AttendanceConfigRepositoryImpl 适配器契约锁定")
class AttendanceConfigRepositoryImplTest {

    @Mock
    private AttendanceConfigMapper configMapper;

    @InjectMocks
    private AttendanceConfigRepositoryImpl repository;

    private static AttendanceConfigPO fullPo() {
        AttendanceConfigPO po = new AttendanceConfigPO();
        po.setId(1L);
        po.setLimitEnabled("1");
        po.setRemindMinutes(10);
        po.setRemindEnabled("1");
        po.setCreateBy("admin");
        po.setCreateTime(LocalDateTime.of(2026, 12, 1, 9, 0));
        po.setUpdateBy("admin2");
        po.setUpdateTime(LocalDateTime.of(2026, 12, 2, 9, 0));
        po.setDelFlag("0");
        return po;
    }

    private static AttendanceConfig fullEntity() {
        AttendanceConfig entity = new AttendanceConfig();
        entity.setId(1L);
        entity.setLimitEnabled("1");
        entity.setRemindMinutes(10);
        entity.setRemindEnabled("1");
        entity.setCreateBy("admin");
        entity.setCreateTime(LocalDateTime.of(2026, 12, 1, 9, 0));
        entity.setUpdateBy("admin2");
        entity.setUpdateTime(LocalDateTime.of(2026, 12, 2, 9, 0));
        entity.setDelFlag("0");
        return entity;
    }

    private static void assertSameConfig(AttendanceConfig actual, AttendanceConfig expected) {
        assertThat(actual.getId()).isEqualTo(expected.getId());
        assertThat(actual.getLimitEnabled()).isEqualTo(expected.getLimitEnabled());
        assertThat(actual.getRemindMinutes()).isEqualTo(expected.getRemindMinutes());
        assertThat(actual.getRemindEnabled()).isEqualTo(expected.getRemindEnabled());
        assertThat(actual.getCreateBy()).isEqualTo(expected.getCreateBy());
        assertThat(actual.getCreateTime()).isEqualTo(expected.getCreateTime());
        assertThat(actual.getUpdateBy()).isEqualTo(expected.getUpdateBy());
        assertThat(actual.getUpdateTime()).isEqualTo(expected.getUpdateTime());
        assertThat(actual.getDelFlag()).isEqualTo(expected.getDelFlag());
    }

    @Test
    @DisplayName("findConfig：透传 mapper.findConfig，9 字段全量映射不漂移")
    void findConfig全字段映射() {
        when(configMapper.findConfig()).thenReturn(fullPo());
        assertSameConfig(repository.findConfig(), fullEntity());
        verify(configMapper).findConfig();
        verifyNoMoreInteractions(configMapper);
    }

    @Test
    @DisplayName("findConfig：无记录时返回 null，不抛异常不造空对象")
    void findConfig无记录返回null() {
        when(configMapper.findConfig()).thenReturn(null);
        assertThat(repository.findConfig()).isNull();
    }

    @Test
    @DisplayName("save：全字段转 PO 交 insert，并把生成的 id 回填到领域对象")
    void save转PO并回填id() {
        when(configMapper.insert(any(AttendanceConfigPO.class))).thenAnswer(inv -> {
            AttendanceConfigPO po = inv.getArgument(0);
            po.setId(99L);
            return 1;
        });
        AttendanceConfig entity = fullEntity();
        entity.setId(null);
        repository.save(entity);
        assertThat(entity.getId()).isEqualTo(99L);
        ArgumentCaptor<AttendanceConfigPO> captor = ArgumentCaptor.forClass(AttendanceConfigPO.class);
        verify(configMapper).insert(captor.capture());
        AttendanceConfigPO po = captor.getValue();
        assertThat(po.getLimitEnabled()).isEqualTo("1");
        assertThat(po.getRemindMinutes()).isEqualTo(10);
        assertThat(po.getRemindEnabled()).isEqualTo("1");
        assertThat(po.getCreateBy()).isEqualTo("admin");
        assertThat(po.getCreateTime()).isEqualTo(LocalDateTime.of(2026, 12, 1, 9, 0));
        assertThat(po.getUpdateBy()).isEqualTo("admin2");
        assertThat(po.getUpdateTime()).isEqualTo(LocalDateTime.of(2026, 12, 2, 9, 0));
        assertThat(po.getDelFlag()).isEqualTo("0");
    }

    @Test
    @DisplayName("update：全字段转 PO 交 updateById，不回填 id")
    void update转PO不回填() {
        when(configMapper.updateById(any(AttendanceConfigPO.class))).thenReturn(1);
        AttendanceConfig entity = fullEntity();
        repository.update(entity);
        assertThat(entity.getId()).isEqualTo(1L);
        ArgumentCaptor<AttendanceConfigPO> captor = ArgumentCaptor.forClass(AttendanceConfigPO.class);
        verify(configMapper).updateById(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo(1L);
        assertThat(captor.getValue().getLimitEnabled()).isEqualTo("1");
    }

    @Test
    @DisplayName("getLimitEnabled：非 null 原样透传")
    void getLimitEnabled透传() {
        when(configMapper.getLimitEnabled()).thenReturn("1");
        assertThat(repository.getLimitEnabled()).isEqualTo("1");
    }

    @Test
    @DisplayName("getLimitEnabled：mapper 返回 null 时兜底为 \"0\"（现状口径）")
    void getLimitEnabled为null兜底0() {
        when(configMapper.getLimitEnabled()).thenReturn(null);
        assertThat(repository.getLimitEnabled()).isEqualTo("0");
    }

    @Test
    @DisplayName("mapper 异常原样上抛，不吞不包装")
    void 异常原样上抛() {
        IllegalStateException boom = new IllegalStateException("db down");
        when(configMapper.findConfig()).thenThrow(boom);
        assertThatThrownBy(() -> repository.findConfig()).isSameAs(boom);
    }
}