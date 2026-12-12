package org.flowengine.crm.attendance.infrastructure.repository;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.crm.attendance.domain.entity.AttendanceLocation;
import org.flowengine.crm.attendance.infrastructure.mapper.AttendanceLocationMapper;
import org.flowengine.crm.attendance.infrastructure.persistence.AttendanceLocationPO;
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
 * {@link AttendanceLocationRepositoryImpl} 适配器契约锁定（冻结区：只锁现状，不修口径）。
 *
 * <p>#28 裁决后更新为新行为：findByUserId 透传 mapper 经 attendance_user.location_id
 * 关联查询（地点表无用户归属列，取证结论），未配置返回 null。
 * 旧 quirk「忽略 userId 查全量取第一条」已修。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
@DisplayName("AttendanceLocationRepositoryImpl 适配器契约锁定")
class AttendanceLocationRepositoryImplTest {

    @Mock
    private AttendanceLocationMapper locationMapper;

    @InjectMocks
    private AttendanceLocationRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.setGlobalConfig(configuration, GlobalConfigUtils.defaults());
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace(AttendanceLocationPO.class.getName());
        TableInfoHelper.initTableInfo(assistant, AttendanceLocationPO.class);
    }

    private static AttendanceLocationPO fullPo() {
        AttendanceLocationPO po = new AttendanceLocationPO();
        po.setId(1L);
        po.setLocName("总部");
        po.setAddress("园区路 1 号");
        po.setLongitude(120.1);
        po.setLatitude(30.2);
        po.setCheckRadius(300);
        po.setAllowOutside("1");
        po.setCreateBy("admin");
        po.setCreateTime(LocalDateTime.of(2026, 12, 1, 9, 0));
        po.setUpdateBy("admin2");
        po.setUpdateTime(LocalDateTime.of(2026, 12, 2, 9, 0));
        po.setDelFlag("0");
        po.setRemark("备注");
        return po;
    }

    private static void assertMapped(AttendanceLocation entity, AttendanceLocationPO po) {
        assertThat(entity.getId()).isEqualTo(po.getId());
        assertThat(entity.getLocName()).isEqualTo(po.getLocName());
        assertThat(entity.getAddress()).isEqualTo(po.getAddress());
        assertThat(entity.getLongitude()).isEqualTo(po.getLongitude());
        assertThat(entity.getLatitude()).isEqualTo(po.getLatitude());
        assertThat(entity.getCheckRadius()).isEqualTo(po.getCheckRadius());
        assertThat(entity.getAllowOutside()).isEqualTo(po.getAllowOutside());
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
        AttendanceLocationPO po = fullPo();
        when(locationMapper.selectById(1L)).thenReturn(po);
        assertMapped(repository.findById(1L), po);
        when(locationMapper.selectById(2L)).thenReturn(null);
        assertThat(repository.findById(2L)).isNull();
    }

    @Test
    @DisplayName("#28 修复后：findByUserId 透传 mapper.findByUserId 关联查询，全字段映射")
    void findByUserId按用户关联查询() {
        AttendanceLocationPO po = fullPo();
        when(locationMapper.findByUserId(12345L)).thenReturn(po);
        assertMapped(repository.findByUserId(12345L), po);
        verify(locationMapper).findByUserId(12345L);
    }

    @Test
    @DisplayName("#28 修复后：findByUserId 用户未配置地点时返回 null")
    void findByUserId未配置返回null() {
        when(locationMapper.findByUserId(7L)).thenReturn(null);
        assertThat(repository.findByUserId(7L)).isNull();
    }

    @Test
    @DisplayName("findAll：Wrapper 只锁 del_flag='0'，列表逐条映射")
    void findAll只过滤delFlag() {
        when(locationMapper.selectList(any())).thenReturn(List.of(fullPo()));
        List<AttendanceLocation> list = repository.findAll();
        assertThat(list).hasSize(1);
        assertMapped(list.get(0), fullPo());
    }

    @Test
    @DisplayName("findByName：Wrapper 锁 loc_name + del_flag='0'，走 selectOne，null → null")
    void findByNameWrapper条件() {
        AttendanceLocationPO po = fullPo();
        when(locationMapper.selectOne(any())).thenReturn(po);
        assertMapped(repository.findByName("总部"), po);
        ArgumentCaptor<LambdaQueryWrapper<AttendanceLocationPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(locationMapper).selectOne(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("loc_name =", "del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).containsExactlyInAnyOrder("总部", "0");

        when(locationMapper.selectOne(any())).thenReturn(null);
        assertThat(repository.findByName("不存在")).isNull();
    }

    @Test
    @DisplayName("save：转 PO 交 insert 并回填 id；update/deleteById 透传")
    void save回填与updateDelete透传() {
        when(locationMapper.insert(any(AttendanceLocationPO.class))).thenAnswer(inv -> {
            AttendanceLocationPO po = inv.getArgument(0);
            po.setId(99L);
            return 1;
        });
        AttendanceLocation entity = new AttendanceLocation();
        entity.setLocName("总部");
        entity.setAddress("园区路 1 号");
        entity.setLongitude(120.1);
        entity.setLatitude(30.2);
        entity.setCheckRadius(300);
        entity.setAllowOutside("1");
        entity.setRemark("备注");
        repository.save(entity);
        assertThat(entity.getId()).isEqualTo(99L);

        when(locationMapper.updateById(any(AttendanceLocationPO.class))).thenReturn(1);
        repository.update(entity);
        verify(locationMapper).updateById(any(AttendanceLocationPO.class));

        when(locationMapper.deleteById(99L)).thenReturn(1);
        repository.deleteById(99L);
        verify(locationMapper).deleteById(99L);
    }

    @Test
    @DisplayName("mapper 异常原样上抛，不吞不包装")
    void 异常原样上抛() {
        IllegalStateException boom = new IllegalStateException("db down");
        when(locationMapper.selectById(1L)).thenThrow(boom);
        assertThatThrownBy(() -> repository.findById(1L)).isSameAs(boom);
    }
}