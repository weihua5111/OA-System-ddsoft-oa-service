package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.hr.domain.payroll.entity.HrSalaryProfile;
import org.flowengine.infrastructure.hr.mapper.HrSalaryProfileMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collection;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B2-T3 修复轮 R1（Important-2）定薪档案仓储行为级单测。
 * 照 B1 口径纯单测无 Spring/无库：灌 TableInfo + mock Mapper 捕获 wrapper 断言渲染结构。
 * 钉死：selectByUserId（一人一档案）del_flag='0' + LIMIT 1——selectOne 多行会炸，
 * LIMIT 1 是历史脏数据下不炸读接口的兜底。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrSalaryProfileRepositoryImplTest {

    @Mock
    private HrSalaryProfileMapper mapper;

    @InjectMocks
    private HrSalaryProfileRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.setGlobalConfig(configuration, GlobalConfigUtils.defaults());
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace(HrSalaryProfile.class.getName());
        TableInfoHelper.initTableInfo(assistant, HrSalaryProfile.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    void selectByUserId_del_flag守卫_LIMIT1() {
        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);

        repository.selectByUserId(7L);

        ArgumentCaptor<LambdaQueryWrapper<HrSalaryProfile>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectOne(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertTrue(sql.contains("user_id ="), "按员工 id 取档案：" + sql);
        assertTrue(sql.contains("del_flag ="), "必须带逻辑删过滤：" + sql);
        assertTrue(sql.contains("LIMIT 1"), "一人一档案 LIMIT 1 兜底防 selectOne 多行炸：" + sql);
        Collection<Object> params = captor.getValue().getParamNameValuePairs().values();
        assertTrue(params.contains(7L), "user_id 参数透传");
        assertTrue(params.contains("0"), "del_flag='0' 只查未删除");
    }

    @Test
    void selectByUserId_null_短路返null不打库() {
        assertNull(repository.selectByUserId(null));
        verifyNoInteractions(mapper);
    }
}
