package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.crm.domain.entity.FeCrmBizChangeLog;
import org.flowengine.crm.domain.query.BizChangeLogQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmBizChangeLogMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmBizChangeLogPO;
import org.flowengine.domain.model.common.PageResult;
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
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link FeCrmBizChangeLogRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：keyword 三列 OR LIKE 包在 AND 括号里、LIMIT 500、
 * create_time DESC + id DESC 双倒序、insert null 语义、分页透传。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmBizChangeLogRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmBizChangeLogRepositoryImplTest {

    @Mock
    private FeCrmBizChangeLogMapper mapper;

    @InjectMocks
    private FeCrmBizChangeLogRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmBizChangeLogPO.class);
    }

    @Test
    @DisplayName("insert：null 实体返回 null 不触库；正常插入回填 id")
    void insert空参与回填() {
        assertThat(repository.insert(null)).isNull();
        verifyNoInteractions(mapper);

        when(mapper.insert(any(FeCrmBizChangeLogPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmBizChangeLogPO.class).setId(55L);
            return 1;
        });
        FeCrmBizChangeLog entity = new FeCrmBizChangeLog();
        entity.setBizType("customer");
        entity.setBizId(3L);
        assertThat(repository.insert(entity)).isEqualTo(55L);
        assertThat(entity.getId()).isEqualTo(55L);
    }

    @Test
    @DisplayName("selectPage：全条件 + keyword 三列 OR LIKE + 双倒序 + 分页四元组")
    @SuppressWarnings("unchecked")
    void selectPage全条件() {
        FeCrmBizChangeLogPO po = new FeCrmBizChangeLogPO();
        po.setId(1L);
        Page<FeCrmBizChangeLogPO> page = new Page<>(2, 10);
        page.setRecords(List.of(po));
        page.setTotal(77L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        LocalDateTime start = LocalDateTime.of(2026, 12, 1, 0, 0);
        LocalDateTime end = LocalDateTime.of(2026, 12, 12, 0, 0);
        BizChangeLogQuery query = new BizChangeLogQuery();
        query.setBizType("customer");
        query.setBizId(3L);
        query.setChangeType("update");
        query.setTimeStart(start);
        query.setTimeEnd(end);
        query.setKeyword("张三");

        PageResult<FeCrmBizChangeLog> result = repository.selectPage(2, 10, query);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(77L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmBizChangeLogPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("biz_type =").contains("biz_id =")
                .contains("change_type =").contains("create_time >=").contains("create_time <=")
                .contains("AND (biz_name LIKE").contains("OR change_field LIKE").contains("OR reason LIKE")
                .contains("create_time DESC").contains("id DESC");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("0", "customer", 3L, "update", start, end, "%张三%");
    }

    @Test
    @DisplayName("selectPage：null query 只保留软删 + 双倒序，keyword 空白不追加括号条件")
    @SuppressWarnings("unchecked")
    void selectPage空query() {
        Page<FeCrmBizChangeLogPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        repository.selectPage(1, 20, null);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmBizChangeLogPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("del_flag =").doesNotContain("biz_type =").doesNotContain("LIKE")
                .contains("create_time DESC").contains("id DESC");
    }

    @Test
    @DisplayName("selectList：LIMIT 500 兜底 + 双倒序；异常原样上抛")
    @SuppressWarnings("unchecked")
    void selectList上限与异常() {
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        assertThat(repository.selectList(null)).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper<FeCrmBizChangeLogPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("LIMIT 500")
                .contains("create_time DESC").contains("id DESC");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.selectList(null))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }
}