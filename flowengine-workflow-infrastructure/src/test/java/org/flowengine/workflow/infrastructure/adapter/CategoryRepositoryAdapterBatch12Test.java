package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.flowengine.workflow.infrastructure.workflow.mapper.CategoryMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.CategoryPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link CategoryRepositoryAdapter} 第十二批新增方法委托契约测试。
 *
 * <p>钉死表单设计统计两条 selectCount 的 Wrapper 条件与顺序逐字下沉：
 * countNotDeleted 仅 del_flag=0；countNotDeletedAndPublished 依 del_flag=0 → status=1
 * 顺序拼接（与迁移前 CategoryStatisticsApplicationService 直拼完全同形），
 * 返回值原样透传，「草稿数=差值」口径由调用方保持。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("CategoryRepositoryAdapter 第十二批新增委托契约")
@Tag("dev")
class CategoryRepositoryAdapterBatch12Test {

    @Mock
    private CategoryMapper categoryMapper;

    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        GlobalConfigUtils.setGlobalConfig(configuration, GlobalConfigUtils.defaults());
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace(CategoryPO.class.getName());
        TableInfoHelper.initTableInfo(assistant, CategoryPO.class);
    }

    @InjectMocks
    private CategoryRepositoryAdapter adapter;

    @Test
    @DisplayName("countNotDeleted：Wrapper 仅含 del_flag=0，返回值零加工")
    void 未删除计数条件() {
        when(categoryMapper.selectCount(any())).thenReturn(5L);
        assertThat(adapter.countNotDeleted()).isEqualTo(5L);

        ArgumentCaptor<Wrapper<CategoryPO>> captor = ArgumentCaptor.captor();
        verify(categoryMapper).selectCount(captor.capture());
        AbstractWrapper<CategoryPO, ?, ?> w0 = (AbstractWrapper<CategoryPO, ?, ?>) captor.getValue();
        Wrapper<CategoryPO> w = w0;
        assertThat(w.getSqlSegment()).contains("del_flag");
        assertThat(w.getSqlSegment().toLowerCase()).doesNotContain("status");
        Collection<Object> values = w0.getParamNameValuePairs().values();
        assertThat(values).containsExactly(0);
    }

    @Test
    @DisplayName("countNotDeletedAndPublished：del_flag=0 → status=1 顺序与取值逐字")
    void 已发布计数条件与顺序() {
        when(categoryMapper.selectCount(any())).thenReturn(2L);
        assertThat(adapter.countNotDeletedAndPublished()).isEqualTo(2L);

        ArgumentCaptor<Wrapper<CategoryPO>> captor = ArgumentCaptor.captor();
        verify(categoryMapper).selectCount(captor.capture());
        AbstractWrapper<CategoryPO, ?, ?> w = (AbstractWrapper<CategoryPO, ?, ?>) captor.getValue();
        String sql = w.getSqlSegment();
        assertThat(sql.indexOf("del_flag")).isLessThan(sql.indexOf("status"));
        assertThat(((AbstractWrapper<CategoryPO, ?, ?>) w).getParamNameValuePairs().values()).containsExactlyInAnyOrder(0, 1);
    }
}
