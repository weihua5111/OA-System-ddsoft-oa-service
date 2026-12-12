package org.flowengine.crm.attendance.infrastructure.repository;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.crm.attendance.domain.entity.AttendanceGroup;
import org.flowengine.crm.attendance.infrastructure.mapper.AttendanceGroupMapper;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceGroupPO;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link AttendanceGroupRepositoryImpl} 适配器契约锁定（冻结区：只锁现状，不修口径）。
 *
 * <p>#25 裁决后更新：findByTimeRange(startTime, endTime) 双参真正透传（旧 quirk「忽略 endTime」已修）。
 * 现状 quirk 仍锁住（待 #26）：findByUserId(userId) 忽略 userId，
 * 返回全部启用考勤组（源码注释自认「简化实现」）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
@DisplayName("AttendanceGroupRepositoryImpl 适配器契约锁定")
class AttendanceGroupRepositoryImplTest {

    @Mock
    private AttendanceGroupMapper groupMapper;

    @InjectMocks
    private AttendanceGroupRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.setGlobalConfig(configuration, GlobalConfigUtils.defaults());
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace(AttendanceGroupPO.class.getName());
        TableInfoHelper.initTableInfo(assistant, AttendanceGroupPO.class);
    }

    private static AttendanceGroupPO fullPo() {
        AttendanceGroupPO po = new AttendanceGroupPO();
        po.setId(1L);
        po.setGroupName("早班");
        po.setUuid("g-001");
        po.setStartTime("09:00:00");
        po.setEndTime("18:00:00");
        po.setEnable("1");
        po.setCreateBy("admin");
        po.setCreateTime(LocalDateTime.of(2026, 12, 1, 9, 0));
        po.setUpdateBy("admin2");
        po.setUpdateTime(LocalDateTime.of(2026, 12, 2, 9, 0));
        po.setDelFlag("0");
        return po;
    }

    private static void assertMapped(AttendanceGroup entity, AttendanceGroupPO po) {
        assertThat(entity.getId()).isEqualTo(po.getId());
        assertThat(entity.getGroupName()).isEqualTo(po.getGroupName());
        assertThat(entity.getUuid()).isEqualTo(po.getUuid());
        assertThat(entity.getStartTime()).isEqualTo(po.getStartTime());
        assertThat(entity.getEndTime()).isEqualTo(po.getEndTime());
        assertThat(entity.getEnable()).isEqualTo(po.getEnable());
        assertThat(entity.getCreateBy()).isEqualTo(po.getCreateBy());
        assertThat(entity.getCreateTime()).isEqualTo(po.getCreateTime());
        assertThat(entity.getUpdateBy()).isEqualTo(po.getUpdateBy());
        assertThat(entity.getUpdateTime()).isEqualTo(po.getUpdateTime());
        assertThat(entity.getDelFlag()).isEqualTo(po.getDelFlag());
    }

    @Test
    @DisplayName("findById：透传 selectById 全字段映射；无记录返回 null")
    void findById映射与null() {
        AttendanceGroupPO po = fullPo();
        when(groupMapper.selectById(1L)).thenReturn(po);
        assertMapped(repository.findById(1L), po);
        when(groupMapper.selectById(2L)).thenReturn(null);
        assertThat(repository.findById(2L)).isNull();
    }

    @Test
    @DisplayName("findByUuid：Wrapper 锁 uuid + del_flag='0' 两条件，走 selectOne")
    void findByUuidWrapper条件() {
        AttendanceGroupPO po = fullPo();
        when(groupMapper.selectOne(any())).thenReturn(po);
        assertMapped(repository.findByUuid("g-001"), po);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaQueryWrapper<AttendanceGroupPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(groupMapper).selectOne(captor.capture());
        LambdaQueryWrapper<AttendanceGroupPO> wrapper = captor.getValue();
        assertThat(wrapper.getSqlSegment()).contains("uuid =", "del_flag =");
        assertThat(wrapper.getParamNameValuePairs().values()).containsExactlyInAnyOrder("g-001", "0");
    }

    @Test
    @DisplayName("现状 quirk：findByUserId 忽略 userId，只按 del_flag='0' + enable='1' 查全部启用组")
    void findByUserId忽略入参() {
        AttendanceGroupPO po = fullPo();
        when(groupMapper.selectList(any())).thenReturn(List.of(po));
        List<AttendanceGroup> list = repository.findByUserId(12345L);
        assertThat(list).hasSize(1);
        assertMapped(list.get(0), po);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaQueryWrapper<AttendanceGroupPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(groupMapper).selectList(captor.capture());
        LambdaQueryWrapper<AttendanceGroupPO> wrapper = captor.getValue();
        assertThat(wrapper.getSqlSegment()).contains("del_flag =", "enable =");
        assertThat(wrapper.getSqlSegment()).doesNotContain("user_id");
        assertThat(wrapper.getParamNameValuePairs().values()).containsExactlyInAnyOrder("0", "1");
        verifyNoMoreInteractions(groupMapper);
    }

    @Test
    @DisplayName("#25 修复后：findByTimeRange(startTime, endTime) 双参原样透传 mapper，endTime 真正参与过滤")
    void findByTimeRange双参透传() {
        AttendanceGroupPO po = fullPo();
        when(groupMapper.findByTimeRange("09:30:00", "17:30:00")).thenReturn(po);
        assertMapped(repository.findByTimeRange("09:30:00", "17:30:00"), po);
        verify(groupMapper).findByTimeRange("09:30:00", "17:30:00");
        verifyNoMoreInteractions(groupMapper);
    }

    @Test
    @DisplayName("findAll：Wrapper 只锁 del_flag='0'，列表逐条映射")
    void findAll只过滤delFlag() {
        when(groupMapper.selectList(any())).thenReturn(List.of(fullPo()));
        assertThat(repository.findAll()).hasSize(1);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaQueryWrapper<AttendanceGroupPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(groupMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).containsExactly("0");
    }

    @Test
    @DisplayName("save：转 PO 交 insert 并回填 id；update/deleteById 透传")
    void save回填与updateDelete透传() {
        when(groupMapper.insert(any(AttendanceGroupPO.class))).thenAnswer(inv -> {
            AttendanceGroupPO po = inv.getArgument(0);
            po.setId(99L);
            return 1;
        });
        AttendanceGroup entity = new AttendanceGroup();
        entity.setGroupName("早班");
        entity.setUuid("g-001");
        entity.setStartTime("09:00:00");
        entity.setEndTime("18:00:00");
        entity.setEnable("1");
        repository.save(entity);
        assertThat(entity.getId()).isEqualTo(99L);

        when(groupMapper.updateById(any(AttendanceGroupPO.class))).thenReturn(1);
        repository.update(entity);
        verify(groupMapper).updateById(any(AttendanceGroupPO.class));

        when(groupMapper.deleteById(99L)).thenReturn(1);
        repository.deleteById(99L);
        verify(groupMapper).deleteById(99L);
    }

    @Test
    @DisplayName("existsTimeConflict：三参原样透传 mapper，布尔结果不加工")
    void existsTimeConflict透传() {
        when(groupMapper.existsTimeConflict("09:00:00", "18:00:00", 5L)).thenReturn(true);
        assertThat(repository.existsTimeConflict("09:00:00", "18:00:00", 5L)).isTrue();
        when(groupMapper.existsTimeConflict("09:00:00", "18:00:00", null)).thenReturn(false);
        assertThat(repository.existsTimeConflict("09:00:00", "18:00:00", null)).isFalse();
    }

    @Test
    @DisplayName("mapper 异常原样上抛，不吞不包装")
    void 异常原样上抛() {
        IllegalStateException boom = new IllegalStateException("db down");
        when(groupMapper.selectById(1L)).thenThrow(boom);
        assertThatThrownBy(() -> repository.findById(1L)).isSameAs(boom);
    }
}