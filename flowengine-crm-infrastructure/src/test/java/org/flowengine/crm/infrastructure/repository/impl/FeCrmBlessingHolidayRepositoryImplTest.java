package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.crm.domain.entity.FeCrmBlessingHoliday;
import org.flowengine.crm.domain.query.BlessingHolidayQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmBlessingHolidayMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmBlessingHolidayPO;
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

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link FeCrmBlessingHolidayRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：sort_order ASC + id ASC 排序、keyword 只模糊 holiday_name、
 * LIMIT 1000、逻辑删除 UPDATE 拼装、null 语义与异常不吞。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmBlessingHolidayRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmBlessingHolidayRepositoryImplTest {

    @Mock
    private FeCrmBlessingHolidayMapper mapper;

    @InjectMocks
    private FeCrmBlessingHolidayRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmBlessingHolidayPO.class);
    }

    @Test
    @DisplayName("selectById：id + del_flag='0' + LIMIT 1；null 入参不查库；未命中返回 null")
    @SuppressWarnings("unchecked")
    void selectById条件与空参() {
        assertThat(repository.selectById(null)).isNull();
        verifyNoInteractions(mapper);

        FeCrmBlessingHolidayPO po = new FeCrmBlessingHolidayPO();
        po.setId(7L);
        po.setDelFlag("0");
        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(po);
        FeCrmBlessingHoliday domain = repository.selectById(7L);
        assertThat(domain.getId()).isEqualTo(7L);
        assertThat(domain.getDelFlag()).isEqualTo("0");

        ArgumentCaptor<LambdaQueryWrapper<FeCrmBlessingHolidayPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectOne(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("id =").contains("del_flag =").contains("LIMIT 1");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(7L, "0");

        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);
        assertThat(repository.selectById(8L)).isNull();
    }

    @Test
    @DisplayName("selectPage：三开关等值 + keyword 模糊 holiday_name + sort_order/id 双升序 + 分页透传")
    @SuppressWarnings("unchecked")
    void selectPage全条件() {
        FeCrmBlessingHolidayPO po = new FeCrmBlessingHolidayPO();
        po.setId(1L);
        Page<FeCrmBlessingHolidayPO> page = new Page<>(2, 10);
        page.setRecords(List.of(po));
        page.setTotal(31L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        BlessingHolidayQuery query = new BlessingHolidayQuery();
        query.setDateType("holiday");
        query.setSmsEnabled("1");
        query.setEmailEnabled("0");
        query.setKeyword("春节");

        PageResult<FeCrmBlessingHoliday> result = repository.selectPage(2, 10, query);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(31L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<Page<FeCrmBlessingHolidayPO>> pageCaptor = ArgumentCaptor.forClass(Page.class);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmBlessingHolidayPO>> wrapperCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(pageCaptor.capture(), wrapperCaptor.capture());
        assertThat(pageCaptor.getValue().getCurrent()).isEqualTo(2);
        assertThat(pageCaptor.getValue().getSize()).isEqualTo(10);
        String sql = wrapperCaptor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("date_type =").contains("sms_enabled =")
                .contains("email_enabled =").contains("holiday_name LIKE")
                .contains("sort_order ASC").contains("id ASC");
        assertThat(wrapperCaptor.getValue().getParamNameValuePairs().values())
                .contains("0", "holiday", "1", "%春节%");
    }

    @Test
    @DisplayName("selectPage：null query 只保留软删 + 双升序；空白条件不追加")
    @SuppressWarnings("unchecked")
    void selectPage空query() {
        Page<FeCrmBlessingHolidayPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        BlessingHolidayQuery query = new BlessingHolidayQuery();
        query.setDateType(" ");
        query.setKeyword("");
        repository.selectPage(1, 20, query);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmBlessingHolidayPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("del_flag =").doesNotContain("date_type =").doesNotContain("LIKE")
                .contains("sort_order ASC").contains("id ASC");
    }

    @Test
    @DisplayName("selectList：同一份条件 + LIMIT 1000")
    @SuppressWarnings("unchecked")
    void selectList上限1000() {
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        assertThat(repository.selectList(null)).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper<FeCrmBlessingHolidayPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("LIMIT 1000")
                .contains("sort_order ASC").contains("id ASC");
    }

    @Test
    @DisplayName("insert：回填 id；update：影响行数透传；异常原样上抛")
    void insert与update透传() {
        when(mapper.insert(any(FeCrmBlessingHolidayPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmBlessingHolidayPO.class).setId(88L);
            return 1;
        });
        FeCrmBlessingHoliday entity = new FeCrmBlessingHoliday();
        entity.setDelFlag("0");
        assertThat(repository.insert(entity)).isEqualTo(88L);
        assertThat(entity.getId()).isEqualTo(88L);

        when(mapper.updateById(any(FeCrmBlessingHolidayPO.class))).thenReturn(3);
        assertThat(repository.update(entity)).isEqualTo(3);

        when(mapper.updateById(any(FeCrmBlessingHolidayPO.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.update(entity))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }

    @Test
    @DisplayName("deleteById：set del_flag='1'+update_time，where id+del_flag='0'，entity 传 null")
    @SuppressWarnings("unchecked")
    void deleteById逻辑删除() {
        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        assertThat(repository.deleteById(7L)).isEqualTo(1);
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmBlessingHolidayPO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet()).contains("del_flag=").contains("update_time=");
        assertThat(captor.getValue().getSqlSegment()).contains("id =").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(7L, "0", "1");
    }
}