package org.flowengine.crm.attendance.infrastructure.repository;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.crm.attendance.domain.entity.AttendanceRule;
import org.flowengine.crm.attendance.infrastructure.mapper.AttendanceRuleMapper;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceRulePO;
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
import static org.mockito.Mockito.when;

/**
 * {@link AttendanceRuleRepositoryImpl} 适配器契约锁定（冻结区：只锁现状，不修口径）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
@DisplayName("AttendanceRuleRepositoryImpl 适配器契约锁定")
class AttendanceRuleRepositoryImplTest {

    @Mock
    private AttendanceRuleMapper ruleMapper;

    @InjectMocks
    private AttendanceRuleRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.setGlobalConfig(configuration, GlobalConfigUtils.defaults());
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace(AttendanceRulePO.class.getName());
        TableInfoHelper.initTableInfo(assistant, AttendanceRulePO.class);
    }

    private static AttendanceRulePO fullPo() {
        AttendanceRulePO po = new AttendanceRulePO();
        po.setId(1L);
        po.setRuleName("标准班");
        po.setWorkStartTime("09:00:00");
        po.setWorkEndTime("18:00:00");
        po.setLateAllowMinutes(5);
        po.setEarlyLeaveAllowMinutes(5);
        po.setEnable("1");
        po.setGroupId(3L);
        po.setCreateBy("admin");
        po.setCreateTime(LocalDateTime.of(2026, 12, 1, 9, 0));
        po.setUpdateBy("admin2");
        po.setUpdateTime(LocalDateTime.of(2026, 12, 2, 9, 0));
        po.setDelFlag("0");
        po.setRemark("备注");
        return po;
    }

    private static void assertMapped(AttendanceRule entity, AttendanceRulePO po) {
        assertThat(entity.getId()).isEqualTo(po.getId());
        assertThat(entity.getRuleName()).isEqualTo(po.getRuleName());
        assertThat(entity.getWorkStartTime()).isEqualTo(po.getWorkStartTime());
        assertThat(entity.getWorkEndTime()).isEqualTo(po.getWorkEndTime());
        assertThat(entity.getLateAllowMinutes()).isEqualTo(po.getLateAllowMinutes());
        assertThat(entity.getEarlyLeaveAllowMinutes()).isEqualTo(po.getEarlyLeaveAllowMinutes());
        assertThat(entity.getEnable()).isEqualTo(po.getEnable());
        assertThat(entity.getGroupId()).isEqualTo(po.getGroupId());
        assertThat(entity.getCreateBy()).isEqualTo(po.getCreateBy());
        assertThat(entity.getCreateTime()).isEqualTo(po.getCreateTime());
        assertThat(entity.getUpdateBy()).isEqualTo(po.getUpdateBy());
        assertThat(entity.getUpdateTime()).isEqualTo(po.getUpdateTime());
        assertThat(entity.getDelFlag()).isEqualTo(po.getDelFlag());
        assertThat(entity.getRemark()).isEqualTo(po.getRemark());
    }

    @Test
    @DisplayName("findById：透传 selectById 全字段映射（含 remark）；无记录返回 null")
    void findById映射与null() {
        AttendanceRulePO po = fullPo();
        when(ruleMapper.selectById(1L)).thenReturn(po);
        assertMapped(repository.findById(1L), po);
        when(ruleMapper.selectById(2L)).thenReturn(null);
        assertThat(repository.findById(2L)).isNull();
    }

    @Test
    @DisplayName("findByGroupId：Wrapper 锁 group_id + del_flag='0'，列表逐条映射")
    void findByGroupIdWrapper条件() {
        AttendanceRulePO po = fullPo();
        when(ruleMapper.selectList(any())).thenReturn(List.of(po));
        List<AttendanceRule> list = repository.findByGroupId(3L);
        assertThat(list).hasSize(1);
        assertMapped(list.get(0), po);
        ArgumentCaptor<LambdaQueryWrapper<AttendanceRulePO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(ruleMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("group_id =", "del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).containsExactlyInAnyOrder(3L, "0");
    }

    @Test
    @DisplayName("findAll：Wrapper 只锁 del_flag='0'")
    void findAll只过滤delFlag() {
        when(ruleMapper.selectList(any())).thenReturn(List.of(fullPo()));
        assertThat(repository.findAll()).hasSize(1);
        ArgumentCaptor<LambdaQueryWrapper<AttendanceRulePO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(ruleMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).containsExactly("0");
    }

    @Test
    @DisplayName("save：转 PO 交 insert 并回填 id；update/deleteById 透传")
    void save回填与updateDelete透传() {
        when(ruleMapper.insert(any(AttendanceRulePO.class))).thenAnswer(inv -> {
            AttendanceRulePO po = inv.getArgument(0);
            po.setId(99L);
            return 1;
        });
        AttendanceRule entity = new AttendanceRule();
        entity.setRuleName("标准班");
        entity.setWorkStartTime("09:00:00");
        entity.setWorkEndTime("18:00:00");
        entity.setLateAllowMinutes(5);
        entity.setEarlyLeaveAllowMinutes(5);
        entity.setEnable("1");
        entity.setGroupId(3L);
        entity.setRemark("备注");
        repository.save(entity);
        assertThat(entity.getId()).isEqualTo(99L);

        when(ruleMapper.updateById(any(AttendanceRulePO.class))).thenReturn(1);
        repository.update(entity);
        verify(ruleMapper).updateById(any(AttendanceRulePO.class));

        when(ruleMapper.deleteById(99L)).thenReturn(1);
        repository.deleteById(99L);
        verify(ruleMapper).deleteById(99L);
    }

    @Test
    @DisplayName("mapper 异常原样上抛；null 列表直接 NPE（现状无防护）")
    void 异常上抛与null列表NPE() {
        IllegalStateException boom = new IllegalStateException("db down");
        when(ruleMapper.selectById(1L)).thenThrow(boom);
        assertThatThrownBy(() -> repository.findById(1L)).isSameAs(boom);

        when(ruleMapper.selectList(any())).thenReturn(null);
        assertThatThrownBy(() -> repository.findAll()).isInstanceOf(NullPointerException.class);
    }
}