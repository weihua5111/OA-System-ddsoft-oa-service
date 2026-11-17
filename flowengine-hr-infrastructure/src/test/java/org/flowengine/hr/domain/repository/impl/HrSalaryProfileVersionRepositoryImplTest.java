package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.hr.domain.payroll.entity.HrSalaryProfileVersion;
import org.flowengine.infrastructure.hr.mapper.HrSalaryProfileVersionMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B2-T3 修复轮 R1（Important-2，兑现 T2 Minor-2 承诺）定薪版本仓储行为级单测。
 * 照 B1 口径纯单测无 Spring/无库：@BeforeAll 灌 TableInfo（lambda 缓存坑），mock Mapper 捕获 wrapper，
 * 断言真实渲染出的 SQL 条件与参数。钉死：乐观锁 WHERE revision=? AND del_flag='0' + SET revision+1
 * （mapper 返 0 仓储必须透传 0，调用方据此报版本冲突）；selectByProfileId 版本链推导前提
 * ORDER BY effect_date DESC, id DESC（T5 versionOf 取 effectDate≤月末最新一条依赖此排序）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrSalaryProfileVersionRepositoryImplTest {

    @Mock
    private HrSalaryProfileVersionMapper mapper;

    @InjectMocks
    private HrSalaryProfileVersionRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.setGlobalConfig(configuration, GlobalConfigUtils.defaults());
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace(HrSalaryProfileVersion.class.getName());
        TableInfoHelper.initTableInfo(assistant, HrSalaryProfileVersion.class);
    }

    private HrSalaryProfileVersion entity(Long id, Integer revision) {
        HrSalaryProfileVersion entity = new HrSalaryProfileVersion();
        entity.setId(id);
        entity.setRevision(revision);
        entity.setUpdateBy("9001");
        return entity;
    }

    @Test
    @SuppressWarnings("unchecked")
    void updateById_显式乐观锁_WHERE旧revision与del_flag_SET递增一() {
        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);

        assertEquals(1, repository.updateById(entity(55L, 4)));

        ArgumentCaptor<LambdaUpdateWrapper<HrSalaryProfileVersion>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        LambdaUpdateWrapper<HrSalaryProfileVersion> wrapper = captor.getValue();
        String where = wrapper.getSqlSegment();
        assertTrue(where.contains("revision ="), "WHERE 必须钉旧版本：" + where);
        assertTrue(where.contains("del_flag ="), "WHERE 必须带逻辑删守卫：" + where);
        assertTrue(wrapper.getSqlSet().contains("revision="), "SET 必须递增版本：" + wrapper.getSqlSet());
        Collection<Object> params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(4), "WHERE 旧 revision=4");
        assertTrue(params.contains(5), "SET 新 revision=5");
        assertTrue(params.contains("0"), "del_flag='0' 只改未删除行");
        assertTrue(params.contains("9001"), "update_by 透传");
    }

    @Test
    @SuppressWarnings("unchecked")
    void updateById_mapper返0_仓储透传0不吞冲突() {
        // 版本冲突或已删除时 mapper.update 影响 0 行，仓储必须原样返 0（调用方据此抛冲突异常）
        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(0);

        assertEquals(0, repository.updateById(entity(55L, 4)));
    }

    @Test
    void updateById_id或revision缺失_直接0行不打库() {
        assertEquals(0, repository.updateById(null));
        assertEquals(0, repository.updateById(entity(null, 4)));
        assertEquals(0, repository.updateById(entity(55L, null)));
        verifyNoInteractions(mapper);
    }

    @Test
    @SuppressWarnings("unchecked")
    void selectByProfileId_版本链排序_effect_date_DESC_id_DESC() {
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());

        repository.selectByProfileId(3L);

        ArgumentCaptor<LambdaQueryWrapper<HrSalaryProfileVersion>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertTrue(sql.contains("profile_id ="), "按档案 id 取版本链：" + sql);
        assertTrue(sql.contains("del_flag ="), "必须带逻辑删过滤：" + sql);
        assertTrue(sql.contains("ORDER BY effect_date DESC,id DESC"),
                "版本链推导前提：生效日降序+同日 id 降序（T5 versionOf 取最新依赖）：" + sql);
        Collection<Object> params = captor.getValue().getParamNameValuePairs().values();
        assertTrue(params.contains(3L), "profile_id 参数透传");
        assertTrue(params.contains("0"), "del_flag='0' 只查未删除");
    }

    @Test
    void selectByProfileId_null_短路空列表不打库() {
        assertEquals(List.of(), repository.selectByProfileId(null));
        verifyNoInteractions(mapper);
    }
}
