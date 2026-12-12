package org.flowengine.crm.attendance.infrastructure.repository;

import org.flowengine.crm.attendance.domain.entity.AttendanceDailySummary;
import org.flowengine.crm.attendance.infrastructure.mapper.AttendanceDailySummaryMapper;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceDailySummaryPO;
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
 * {@link AttendanceDailySummaryRepositoryImpl} 适配器契约锁定（冻结区：只锁现状，不修口径）。
 *
 * <p>钉死：统计查询走 Mapper 的 SELECT * 版本（absent 保留字 workaround）且 limit 钳到 ≥1、
 * saveAll 逐条 save 并回填 id、null PO → null 实体、mapper 返回 null 列表 → NPE（现状）、异常上抛。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
@DisplayName("AttendanceDailySummaryRepositoryImpl 适配器契约锁定")
class AttendanceDailySummaryRepositoryImplTest {

    @Mock
    private AttendanceDailySummaryMapper summaryMapper;

    @InjectMocks
    private AttendanceDailySummaryRepositoryImpl repository;

    private static AttendanceDailySummaryPO fullPo() {
        AttendanceDailySummaryPO po = new AttendanceDailySummaryPO();
        po.setId(1L);
        po.setUserId(7L);
        po.setCheckDate("2026-12-01");
        po.setCheckInTime("09:00:00");
        po.setCheckOutTime("18:00:00");
        po.setCheckInStatus("正常");
        po.setCheckOutStatus("正常");
        po.setLocationId(2L);
        po.setGroupId(3L);
        po.setAbsent("0");
        po.setLateMinutes(0);
        po.setEarlyLeaveMinutes(0);
        po.setCompleteCheck("1");
        po.setCreateBy("admin");
        po.setCreateTime(LocalDateTime.of(2026, 12, 1, 9, 0));
        po.setUpdateBy("admin2");
        po.setUpdateTime(LocalDateTime.of(2026, 12, 2, 9, 0));
        po.setDelFlag("0");
        return po;
    }

    private static void assertMapped(AttendanceDailySummary entity, AttendanceDailySummaryPO po) {
        assertThat(entity.getId()).isEqualTo(po.getId());
        assertThat(entity.getUserId()).isEqualTo(po.getUserId());
        assertThat(entity.getCheckDate()).isEqualTo(po.getCheckDate());
        assertThat(entity.getCheckInTime()).isEqualTo(po.getCheckInTime());
        assertThat(entity.getCheckOutTime()).isEqualTo(po.getCheckOutTime());
        assertThat(entity.getCheckInStatus()).isEqualTo(po.getCheckInStatus());
        assertThat(entity.getCheckOutStatus()).isEqualTo(po.getCheckOutStatus());
        assertThat(entity.getLocationId()).isEqualTo(po.getLocationId());
        assertThat(entity.getGroupId()).isEqualTo(po.getGroupId());
        assertThat(entity.getAbsent()).isEqualTo(po.getAbsent());
        assertThat(entity.getLateMinutes()).isEqualTo(po.getLateMinutes());
        assertThat(entity.getEarlyLeaveMinutes()).isEqualTo(po.getEarlyLeaveMinutes());
        assertThat(entity.getCompleteCheck()).isEqualTo(po.getCompleteCheck());
        assertThat(entity.getCreateBy()).isEqualTo(po.getCreateBy());
        assertThat(entity.getCreateTime()).isEqualTo(po.getCreateTime());
        assertThat(entity.getUpdateBy()).isEqualTo(po.getUpdateBy());
        assertThat(entity.getUpdateTime()).isEqualTo(po.getUpdateTime());
        assertThat(entity.getDelFlag()).isEqualTo(po.getDelFlag());
    }

    @Test
    @DisplayName("findById：透传 selectById，18 字段全量映射；无记录返回 null")
    void findById映射与null() {
        AttendanceDailySummaryPO po = fullPo();
        when(summaryMapper.selectById(1L)).thenReturn(po);
        assertMapped(repository.findById(1L), po);
        when(summaryMapper.selectById(2L)).thenReturn(null);
        assertThat(repository.findById(2L)).isNull();
    }

    @Test
    @DisplayName("findByUserIdAndDate：透传 mapper 同名方法，null → null")
    void findByUserIdAndDate透传() {
        AttendanceDailySummaryPO po = fullPo();
        when(summaryMapper.findByUserIdAndDate(7L, "2026-12-01")).thenReturn(po);
        assertMapped(repository.findByUserIdAndDate(7L, "2026-12-01"), po);
        when(summaryMapper.findByUserIdAndDate(8L, "2026-12-01")).thenReturn(null);
        assertThat(repository.findByUserIdAndDate(8L, "2026-12-01")).isNull();
    }

    @Test
    @DisplayName("两个区间查询：透传 mapper 并逐条映射，保持顺序")
    void 区间查询列表映射() {
        AttendanceDailySummaryPO po = fullPo();
        when(summaryMapper.findByUserIdAndDateRange(7L, "2026-12-01", "2026-12-31"))
                .thenReturn(List.of(po));
        List<AttendanceDailySummary> byUser =
                repository.findByUserIdAndDateRange(7L, "2026-12-01", "2026-12-31");
        assertThat(byUser).hasSize(1);
        assertMapped(byUser.get(0), po);

        when(summaryMapper.findByDeptIdAndDateRange(9L, "2026-12-01", "2026-12-31"))
                .thenReturn(List.of(po));
        List<AttendanceDailySummary> byDept =
                repository.findByDeptIdAndDateRange(9L, "2026-12-01", "2026-12-31");
        assertThat(byDept).hasSize(1);
        assertMapped(byDept.get(0), po);
    }

    @Test
    @DisplayName("findByDateRangeForStatistics：透传 SELECT * 版 mapper，limit 原样传递（≥1 时）")
    void statistics透传与limit() {
        when(summaryMapper.findByDateRangeForStatistics(7L, "2026-12-01", "2026-12-31", 500))
                .thenReturn(List.of(fullPo()));
        List<AttendanceDailySummary> list =
                repository.findByDateRangeForStatistics(7L, "2026-12-01", "2026-12-31", 500);
        assertThat(list).hasSize(1);
        verify(summaryMapper).findByDateRangeForStatistics(7L, "2026-12-01", "2026-12-31", 500);
    }

    @Test
    @DisplayName("findByDateRangeForStatistics：limit ≤ 0 时钳到 1（Math.max 现状口径）")
    void statisticsLimit钳到1() {
        when(summaryMapper.findByDateRangeForStatistics(null, null, null, 1)).thenReturn(List.of());
        assertThat(repository.findByDateRangeForStatistics(null, null, null, 0)).isEmpty();
        assertThat(repository.findByDateRangeForStatistics(null, null, null, -5)).isEmpty();
        verify(summaryMapper, org.mockito.Mockito.times(2))
                .findByDateRangeForStatistics(null, null, null, 1);
    }

    @Test
    @DisplayName("save：转 PO 交 insert 并回填 id；update：转 PO 交 updateById")
    void save回填与update透传() {
        when(summaryMapper.insert(any(AttendanceDailySummaryPO.class))).thenAnswer(inv -> {
            AttendanceDailySummaryPO po = inv.getArgument(0);
            po.setId(99L);
            return 1;
        });
        AttendanceDailySummary entity = new AttendanceDailySummary();
        entity.setUserId(7L);
        entity.setCheckDate("2026-12-01");
        entity.setAbsent("1");
        repository.save(entity);
        assertThat(entity.getId()).isEqualTo(99L);

        when(summaryMapper.updateById(any(AttendanceDailySummaryPO.class))).thenReturn(1);
        repository.update(entity);
        verify(summaryMapper).updateById(any(AttendanceDailySummaryPO.class));
    }

    @Test
    @DisplayName("saveAll：逐条走 save（每条 insert 一次），每条都回填 id")
    void saveAll逐条save并回填() {
        when(summaryMapper.insert(any(AttendanceDailySummaryPO.class))).thenAnswer(inv -> {
            AttendanceDailySummaryPO po = inv.getArgument(0);
            po.setId(po.getUserId());
            return 1;
        });
        AttendanceDailySummary a = new AttendanceDailySummary();
        a.setUserId(7L);
        AttendanceDailySummary b = new AttendanceDailySummary();
        b.setUserId(8L);
        repository.saveAll(List.of(a, b));
        assertThat(a.getId()).isEqualTo(7L);
        assertThat(b.getId()).isEqualTo(8L);
        verify(summaryMapper, org.mockito.Mockito.times(2)).insert(any(AttendanceDailySummaryPO.class));
    }

    @Test
    @DisplayName("现状 quirk：mapper 返回 null 列表时直接 NPE（stream 无 null 防护），异常原样上抛")
    void null列表NPE与异常上抛() {
        when(summaryMapper.findByUserIdAndDateRange(7L, "a", "b")).thenReturn(null);
        assertThatThrownBy(() -> repository.findByUserIdAndDateRange(7L, "a", "b"))
                .isInstanceOf(NullPointerException.class);

        IllegalStateException boom = new IllegalStateException("db down");
        when(summaryMapper.selectById(1L)).thenThrow(boom);
        assertThatThrownBy(() -> repository.findById(1L)).isSameAs(boom);
    }
}