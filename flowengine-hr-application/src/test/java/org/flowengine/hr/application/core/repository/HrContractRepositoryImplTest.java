package org.flowengine.hr.application.core.repository;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.hr.domain.core.entity.HrContract;
import org.flowengine.hr.domain.repository.impl.HrContractRepositoryImpl;
import org.flowengine.infrastructure.hr.mapper.HrContractMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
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
 * 20261117-chenweihua：B0-T7 合同仓储 wrapper 真跑单测（覆盖清单 #4 selectExpiring 区间口径
 * + #10 乐观锁显式 revision + Minor#5 逻辑删审计）。
 * 纯单测无 Spring/无库：@BeforeAll 灌 HrContract 的 TableInfo（lambda 缓存坑，技能 §7.6），
 * mock Mapper 捕获 wrapper，断言真实渲染出的 SQL 条件与参数 —— 不是「被调用一次」的空断言。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrContractRepositoryImplTest {

    @Mock
    private HrContractMapper mapper;

    @InjectMocks
    private HrContractRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.setGlobalConfig(configuration, GlobalConfigUtils.defaults());
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace(HrContract.class.getName());
        TableInfoHelper.initTableInfo(assistant, HrContract.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    void selectExpiring_闭区间BETWEEN_状态active与expiring_带del_flag_按到期升序() {
        LocalDate from = LocalDate.of(2026, 11, 17);
        LocalDate to = LocalDate.of(2026, 12, 17);
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());

        repository.selectExpiring(from, to);

        ArgumentCaptor<LambdaQueryWrapper<HrContract>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertTrue(sql.contains("end_date BETWEEN"), "到期窗口必须是 BETWEEN 闭区间：" + sql);
        assertTrue(sql.contains("contract_status IN"), "状态限定 IN 集合：" + sql);
        assertTrue(sql.contains("del_flag ="), "必须带逻辑删过滤：" + sql);
        assertTrue(sql.contains("ORDER BY end_date ASC"), "按到期日升序：" + sql);
        Collection<Object> params = captor.getValue().getParamNameValuePairs().values();
        assertTrue(params.contains(from), "BETWEEN 下界=窗口起点（含当日）");
        assertTrue(params.contains(to), "BETWEEN 上界=窗口终点（含当日）");
        assertTrue(params.contains("active"));
        assertTrue(params.contains("expiring"));
        assertTrue(params.contains("0"), "del_flag='0' 只查未删除");
    }

    @Test
    void selectExpiring_窗口边界为null_直接空列表不打库() {
        assertEquals(List.of(), repository.selectExpiring(null, LocalDate.of(2026, 12, 17)));
        assertEquals(List.of(), repository.selectExpiring(LocalDate.of(2026, 11, 17), null));
        verifyNoInteractions(mapper);
    }

    @Test
    @SuppressWarnings("unchecked")
    void deleteByIds_逻辑删SET审计_operator落update_by() {
        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(2);

        int rows = repository.deleteByIds(List.of(51L, 52L), "9001");

        assertEquals(2, rows);
        ArgumentCaptor<LambdaUpdateWrapper<HrContract>> captor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        LambdaUpdateWrapper<HrContract> wrapper = captor.getValue();
        String sqlSet = wrapper.getSqlSet();
        assertTrue(sqlSet.contains("del_flag="), "显式逻辑删：" + sqlSet);
        assertTrue(sqlSet.contains("update_by="), "逻辑删必须留删除人（T3 Minor#5）：" + sqlSet);
        assertTrue(sqlSet.contains("update_time="));
        Collection<Object> params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains("9001"), "update_by 必须是透传的操作人 id 字符串（SET 参数）");
        assertTrue(params.contains("1"), "del_flag 置 '1'（SET 参数）");
        // WHERE 段：id IN 两个占位 + del_flag 守卫一个占位（IN 的 id 值由 wrapper 内部持有，
        // 不经 getParamNameValuePairs 暴露，故按渲染结构钉住批量范围与逻辑删守卫）
        String where = wrapper.getSqlSegment();
        assertTrue(where.contains("id IN"), "按 id IN 批量删：" + where);
        assertTrue(where.contains("del_flag ="), "只删未删除行：" + where);
        assertEquals(3, where.split("MPGENVAL", -1).length - 1,
                "WHERE 恰 3 个占位：2 个 id + 1 个 del_flag：" + where);
    }

    @Test
    void deleteByIds_空列表_零行不打库() {
        assertEquals(0, repository.deleteByIds(List.of(), "9001"));
        assertEquals(0, repository.deleteByIds(null, "9001"));
        verifyNoInteractions(mapper);
    }

    @Test
    @SuppressWarnings("unchecked")
    void updateById_显式乐观锁_WHERE旧revision_SET新revision加一() {
        HrContract entity = new HrContract();
        entity.setId(55L);
        entity.setRevision(4);
        entity.setUpdateBy("9001");
        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);

        assertEquals(1, repository.updateById(entity));

        ArgumentCaptor<LambdaUpdateWrapper<HrContract>> captor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        LambdaUpdateWrapper<HrContract> wrapper = captor.getValue();
        assertTrue(wrapper.getSqlSegment().contains("revision ="), "WHERE 必须钉旧版本：" + wrapper.getSqlSegment());
        assertTrue(wrapper.getSqlSet().contains("revision="), "SET 必须递增版本：" + wrapper.getSqlSet());
        Collection<Object> params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(4), "WHERE 旧 revision=4");
        assertTrue(params.contains(5), "SET 新 revision=5");
        assertTrue(params.contains("9001"), "update_by 透传");
    }

    @Test
    void updateById_id或revision缺失_直接0行不打库() {
        HrContract noRev = new HrContract();
        noRev.setId(55L);
        assertEquals(0, repository.updateById(noRev));
        assertEquals(0, repository.updateById(null));
        verifyNoInteractions(mapper);
    }
}