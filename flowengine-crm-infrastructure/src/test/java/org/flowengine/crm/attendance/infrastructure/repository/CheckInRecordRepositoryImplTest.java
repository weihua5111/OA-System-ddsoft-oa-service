package org.flowengine.crm.attendance.infrastructure.repository;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.crm.attendance.domain.entity.CheckInRecord;
import org.flowengine.crm.attendance.infrastructure.mapper.CheckInRecordMapper;
import org.flowengine.crm.attendance.infrastructure.persistence.CheckInRecordPO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link CheckInRecordRepositoryImpl} 适配器契约锁定（冻结区：只锁现状，不修口径）。
 *
 * <p>钉死统计查询的条件构造器口径：可选条件（null/blank 跳过）、人员优先三级升序、
 * Page(1, max(limit,1)) 承载 LIMIT 且关 count；findAll 传 null Wrapper（依赖 @TableLogic）；
 * #29 裁决后更新：saveAll 逐条 insert 并回填 id（旧 quirk「不回填」已修，对齐 DailySummary）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
@DisplayName("CheckInRecordRepositoryImpl 适配器契约锁定")
class CheckInRecordRepositoryImplTest {

    @Mock
    private CheckInRecordMapper checkInMapper;

    @InjectMocks
    private CheckInRecordRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.setGlobalConfig(configuration, GlobalConfigUtils.defaults());
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace(CheckInRecordPO.class.getName());
        TableInfoHelper.initTableInfo(assistant, CheckInRecordPO.class);
    }

    private static CheckInRecordPO fullPo() {
        CheckInRecordPO po = new CheckInRecordPO();
        po.setId(1L);
        po.setLocationId(2L);
        po.setRuleId(3L);
        po.setGroupId(4L);
        po.setUserId(7L);
        po.setUserName("张三");
        po.setDeptId(9L);
        po.setDeptName("研发部");
        po.setCheckInDate("2026-12-01");
        po.setCheckInTime("09:00:00");
        po.setCheckInType("1");
        po.setCheckInTypeName("上班打卡");
        po.setStatus("正常");
        po.setShiftName("早班");
        po.setAbnormalMinutes(0);
        po.setDevice("1");
        po.setDeviceName("PC-01");
        po.setIpAddress("127.0.0.1");
        po.setActualAddress("园区路 1 号");
        po.setActualLongitude(120.1);
        po.setActualLatitude(30.2);
        po.setCreateBy("admin");
        po.setCreateTime(LocalDateTime.of(2026, 12, 1, 9, 0));
        po.setUpdateBy("admin2");
        po.setUpdateTime(LocalDateTime.of(2026, 12, 2, 9, 0));
        po.setDelFlag("0");
        po.setRemark("备注");
        return po;
    }

    private static void assertMapped(CheckInRecord entity, CheckInRecordPO po) {
        assertThat(entity.getId()).isEqualTo(po.getId());
        assertThat(entity.getLocationId()).isEqualTo(po.getLocationId());
        assertThat(entity.getRuleId()).isEqualTo(po.getRuleId());
        assertThat(entity.getGroupId()).isEqualTo(po.getGroupId());
        assertThat(entity.getUserId()).isEqualTo(po.getUserId());
        assertThat(entity.getUserName()).isEqualTo(po.getUserName());
        assertThat(entity.getDeptId()).isEqualTo(po.getDeptId());
        assertThat(entity.getDeptName()).isEqualTo(po.getDeptName());
        assertThat(entity.getCheckInDate()).isEqualTo(po.getCheckInDate());
        assertThat(entity.getCheckInTime()).isEqualTo(po.getCheckInTime());
        assertThat(entity.getCheckInType()).isEqualTo(po.getCheckInType());
        assertThat(entity.getCheckInTypeName()).isEqualTo(po.getCheckInTypeName());
        assertThat(entity.getStatus()).isEqualTo(po.getStatus());
        assertThat(entity.getShiftName()).isEqualTo(po.getShiftName());
        assertThat(entity.getAbnormalMinutes()).isEqualTo(po.getAbnormalMinutes());
        assertThat(entity.getDevice()).isEqualTo(po.getDevice());
        assertThat(entity.getDeviceName()).isEqualTo(po.getDeviceName());
        assertThat(entity.getIpAddress()).isEqualTo(po.getIpAddress());
        assertThat(entity.getActualAddress()).isEqualTo(po.getActualAddress());
        assertThat(entity.getActualLongitude()).isEqualTo(po.getActualLongitude());
        assertThat(entity.getActualLatitude()).isEqualTo(po.getActualLatitude());
        assertThat(entity.getCreateBy()).isEqualTo(po.getCreateBy());
        assertThat(entity.getCreateTime()).isEqualTo(po.getCreateTime());
        assertThat(entity.getUpdateBy()).isEqualTo(po.getUpdateBy());
        assertThat(entity.getUpdateTime()).isEqualTo(po.getUpdateTime());
        assertThat(entity.getDelFlag()).isEqualTo(po.getDelFlag());
        assertThat(entity.getRemark()).isEqualTo(po.getRemark());
    }

    @SuppressWarnings("unchecked")
    private void stubSelectPage(List<CheckInRecordPO> records) {
        when(checkInMapper.selectPage(any(Page.class), any())).thenAnswer(inv -> {
            Page<CheckInRecordPO> page = inv.getArgument(0);
            page.setRecords(records);
            return page;
        });
    }

    @Test
    @DisplayName("findById：透传 selectById，27 字段全量映射；无记录返回 null")
    void findById映射与null() {
        CheckInRecordPO po = fullPo();
        when(checkInMapper.selectById(1L)).thenReturn(po);
        assertMapped(repository.findById(1L), po);
        when(checkInMapper.selectById(2L)).thenReturn(null);
        assertThat(repository.findById(2L)).isNull();
    }

    @Test
    @DisplayName("四个明细查询：原样透传 mapper 同名方法并逐条映射")
    void 明细查询透传() {
        CheckInRecordPO po = fullPo();
        when(checkInMapper.findByUserIdAndDate(7L, "2026-12-01")).thenReturn(List.of(po));
        assertMapped(repository.findByUserIdAndDate(7L, "2026-12-01").get(0), po);

        when(checkInMapper.findTodayCheckIn(7L, "2026-12-01")).thenReturn(po);
        assertMapped(repository.findTodayCheckIn(7L, "2026-12-01"), po);

        when(checkInMapper.findTodayCheckInByType(7L, "2026-12-01", "1")).thenReturn(po);
        assertMapped(repository.findTodayCheckInByType(7L, "2026-12-01", "1"), po);

        when(checkInMapper.findByUserIdAndDateRange(7L, "2026-12-01", "2026-12-31"))
                .thenReturn(List.of(po));
        assertMapped(repository.findByUserIdAndDateRange(7L, "2026-12-01", "2026-12-31").get(0), po);

        when(checkInMapper.findByDeptIdAndDateRange(9L, "2026-12-01", "2026-12-31"))
                .thenReturn(List.of(po));
        assertMapped(repository.findByDeptIdAndDateRange(9L, "2026-12-01", "2026-12-31").get(0), po);
    }

    @Test
    @DisplayName("统计查询：四条件全给时 ge/le 日期 + eq 部门/人员，人员优先三级升序，Page 承载 limit 且关 count")
    void 统计查询全条件Wrapper与分页() {
        stubSelectPage(List.of(fullPo()));
        List<CheckInRecord> list =
                repository.findByDateRangeForStatistics(9L, 7L, "2026-12-01", "2026-12-31", 500);
        assertThat(list).hasSize(1);

        ArgumentCaptor<Page<CheckInRecordPO>> pageCaptor = ArgumentCaptor.forClass(Page.class);
        ArgumentCaptor<LambdaQueryWrapper<CheckInRecordPO>> wrapperCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(checkInMapper).selectPage(pageCaptor.capture(), wrapperCaptor.capture());
        Page<CheckInRecordPO> page = pageCaptor.getValue();
        assertThat(page.getCurrent()).isEqualTo(1);
        assertThat(page.getSize()).isEqualTo(500);
        assertThat(page.searchCount()).isFalse();

        String sql = wrapperCaptor.getValue().getSqlSegment();
        assertThat(sql).contains("check_in_date >=", "check_in_date <=", "dept_id =", "user_id =");
        assertThat(sql).contains("ORDER BY");
        assertThat(sql).contains("user_id ASC", "check_in_date ASC", "check_in_time ASC");
        assertThat(wrapperCaptor.getValue().getParamNameValuePairs().values())
                .containsExactlyInAnyOrder("2026-12-01", "2026-12-31", 9L, 7L);
    }

    @Test
    @DisplayName("统计查询：null/空白入参跳过对应条件（不限部门/人员/日期），排序仍保留")
    void 统计查询空参跳过条件() {
        stubSelectPage(List.of());
        repository.findByDateRangeForStatistics(null, null, " ", "", 10);
        ArgumentCaptor<LambdaQueryWrapper<CheckInRecordPO>> wrapperCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(checkInMapper).selectPage(any(Page.class), wrapperCaptor.capture());
        String sql = wrapperCaptor.getValue().getSqlSegment();
        assertThat(sql).doesNotContain("check_in_date >=", "check_in_date <=", "dept_id =", "user_id =");
        assertThat(sql).contains("ORDER BY");
        assertThat(wrapperCaptor.getValue().getParamNameValuePairs()).isEmpty();
    }

    @Test
    @DisplayName("统计查询：limit ≤ 0 时 Page size 钳到 1（Math.max 现状口径）")
    void 统计查询limit钳到1() {
        stubSelectPage(List.of());
        repository.findByDateRangeForStatistics(null, null, null, null, 0);
        repository.findByDateRangeForStatistics(null, null, null, null, -3);
        ArgumentCaptor<Page<CheckInRecordPO>> pageCaptor = ArgumentCaptor.forClass(Page.class);
        verify(checkInMapper, times(2)).selectPage(pageCaptor.capture(), any());
        assertThat(pageCaptor.getAllValues()).allSatisfy(p -> assertThat(p.getSize()).isEqualTo(1));
    }

    @Test
    @DisplayName("现状口径：findAll 传 null Wrapper（逻辑删除过滤完全依赖 @TableLogic）")
    void findAll传nullWrapper() {
        when(checkInMapper.selectList(isNull())).thenReturn(List.of(fullPo()));
        assertThat(repository.findAll()).hasSize(1);
        verify(checkInMapper).selectList(isNull());
    }

    @Test
    @DisplayName("save：转 PO 交 insert 并回填 id；update/deleteById/exists 透传")
    void save回填与其余透传() {
        when(checkInMapper.insert(any(CheckInRecordPO.class))).thenAnswer(inv -> {
            CheckInRecordPO po = inv.getArgument(0);
            po.setId(99L);
            return 1;
        });
        CheckInRecord entity = new CheckInRecord();
        entity.setUserId(7L);
        entity.setCheckInDate("2026-12-01");
        repository.save(entity);
        assertThat(entity.getId()).isEqualTo(99L);

        when(checkInMapper.updateById(any(CheckInRecordPO.class))).thenReturn(1);
        repository.update(entity);
        verify(checkInMapper).updateById(any(CheckInRecordPO.class));

        when(checkInMapper.deleteById(99L)).thenReturn(1);
        repository.deleteById(99L);
        verify(checkInMapper).deleteById(99L);

        when(checkInMapper.existsByUserIdAndDate(7L, "2026-12-01")).thenReturn(true);
        assertThat(repository.existsByUserIdAndDate(7L, "2026-12-01")).isTrue();
    }

    @Test
    @DisplayName("#29 修复后：saveAll 逐条 insert 并回填 id 到领域对象（与 save/DailySummary 对称）")
    void saveAll逐条insert并回填id() {
        when(checkInMapper.insert(any(CheckInRecordPO.class))).thenAnswer(inv -> {
            CheckInRecordPO po = inv.getArgument(0);
            po.setId(99L);
            return 1;
        });
        CheckInRecord a = new CheckInRecord();
        a.setUserId(7L);
        CheckInRecord b = new CheckInRecord();
        b.setUserId(8L);
        repository.saveAll(List.of(a, b));
        assertThat(a.getId()).isEqualTo(99L);
        assertThat(b.getId()).isEqualTo(99L);
        verify(checkInMapper, times(2)).insert(any(CheckInRecordPO.class));
    }

    @Test
    @DisplayName("mapper 异常原样上抛，不吞不包装")
    void 异常原样上抛() {
        IllegalStateException boom = new IllegalStateException("db down");
        when(checkInMapper.selectById(1L)).thenThrow(boom);
        assertThatThrownBy(() -> repository.findById(1L)).isSameAs(boom);
    }
}