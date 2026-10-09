package org.flowengine.reservation.application.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.reservation.infrastructure.repository.impl.FeRsvMaintPlanRepositoryImpl;
import org.flowengine.reservation.infrastructure.mapper.FeRsvMaintPlanMapper;
import org.flowengine.reservation.infrastructure.persistence.FeRsvMaintPlanPO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 维保计划关键字检索条件回归测试。
 * 20261007-chenweihua：P3 原始设计里关键字同时匹配 code 与 name，
 * 但 code 列当时在实体/表中都不存在，联调期间临时退化为仅按 name 检索。
 * 现按最佳实践补齐 code 列（迁移 V20261007_01），恢复双字段检索，
 * 本用例把「关键字必须同时覆盖 code 与 name」钉死，防止再次退化。
 */
@Tag("dev")
@DisplayName("维保计划：关键字检索覆盖 code 与 name")
class MaintPlanKeywordSearchTest {

    private FeRsvMaintPlanMapper mapper;
    private FeRsvMaintPlanRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        // 单测没有 MyBatis 运行时，手动注册实体列缓存，让 LambdaQueryWrapper 能解析方法引用
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, FeRsvMaintPlanPO.class);
    }

    @BeforeEach
    void setUp() {
        mapper = mock(FeRsvMaintPlanMapper.class);
        repository = new FeRsvMaintPlanRepositoryImpl(mapper);
    }

    @Test
    @DisplayName("关键字检索条件应同时包含 code 与 name 的 like")
    void keywordCoversCodeAndName() {
        when(mapper.selectPage(any(), any())).thenReturn(new Page<FeRsvMaintPlanPO>());

        repository.selectPage(1, 20, "0", "关键词");

        ArgumentCaptor<LambdaQueryWrapper<FeRsvMaintPlanPO>> captor =
            ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(), captor.capture());
        String segment = captor.getValue().getSqlSegment();
        assertTrue(segment.contains("code"),
            "关键字检索应包含 code 列（P3 原始设计），实际条件：" + segment);
        assertTrue(segment.contains("name"),
            "关键字检索应包含 name 列，实际条件：" + segment);
    }
}
