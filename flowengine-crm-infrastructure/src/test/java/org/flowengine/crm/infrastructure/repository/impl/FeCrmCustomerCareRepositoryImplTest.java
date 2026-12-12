package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.executor.BatchResult;
import org.flowengine.crm.domain.entity.FeCrmCustomerCare;
import org.flowengine.crm.domain.query.CustomerCareQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmCustomerCareMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmCustomerCarePO;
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

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link FeCrmCustomerCareRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：「已过期」是查询期翻译（生日类型 + 未处理 + 本月 + 已过生日，EXTRACT 占位符绑参），
 * 「未处理」必须排除过期候选（四分支 OR），其它状态原样等值；
 * 日期区间落 birthday、birthday ASC + id ASC、LIMIT 1000、updateBatch 求和。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmCustomerCareRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmCustomerCareRepositoryImplTest {

    @Mock
    private FeCrmCustomerCareMapper mapper;

    @InjectMocks
    private FeCrmCustomerCareRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmCustomerCarePO.class);
    }

    private static FeCrmCustomerCarePO po(long id) {
        FeCrmCustomerCarePO po = new FeCrmCustomerCarePO();
        po.setId(id);
        po.setDelFlag("0");
        return po;
    }

    @SuppressWarnings("unchecked")
    private LambdaQueryWrapper<FeCrmCustomerCarePO> lastPageWrapper(CustomerCareQuery query) {
        Page<FeCrmCustomerCarePO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, query);
        return (LambdaQueryWrapper<FeCrmCustomerCarePO>) mockingDetails(mapper).getInvocations().stream()
                .filter(inv -> "selectPage".equals(inv.getMethod().getName()))
                .reduce((first, second) -> second).orElseThrow().getArgument(1);
    }

    @Test
    @DisplayName("selectById：id + del_flag='0' + LIMIT 1；null 入参不查库")
    @SuppressWarnings("unchecked")
    void selectById条件与空参() {
        assertThat(repository.selectById(null)).isNull();
        verifyNoInteractions(mapper);

        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(po(7L));
        assertThat(repository.selectById(7L).getId()).isEqualTo(7L);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmCustomerCarePO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectOne(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("id =").contains("del_flag =").contains("LIMIT 1");
    }

    @Test
    @DisplayName("selectByIds：null/空返回空集；按入参顺序回填，缺失跳过")
    @SuppressWarnings("unchecked")
    void selectByIds顺序() {
        assertThat(repository.selectByIds(null)).isEmpty();
        assertThat(repository.selectByIds(List.of())).isEmpty();
        verifyNoInteractions(mapper);

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(po(2L), po(1L)));
        assertThat(repository.selectByIds(List.of(1L, 9L, 2L)))
                .extracting(FeCrmCustomerCare::getId).containsExactly(1L, 2L);
    }

    @Test
    @DisplayName("selectPage：四 id 等值 + 三文本等值 + 生日区间直传 + keyword 双列 OR + birthday/id 双升序")
    @SuppressWarnings("unchecked")
    void selectPage全条件() {
        Page<FeCrmCustomerCarePO> page = new Page<>(2, 10);
        page.setRecords(List.of(po(1L)));
        page.setTotal(22L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        CustomerCareQuery query = new CustomerCareQuery();
        query.setOwnerId(1001L);
        query.setDeptId(10L);
        query.setCustomerId(3L);
        query.setContactId(4L);
        query.setCareType("birthday");
        query.setSendChannel("sms");
        query.setSendStatus("sent");
        query.setDateStart(LocalDate.of(2026, 12, 1));
        query.setDateEnd(LocalDate.of(2026, 12, 31));
        query.setKeyword("张");

        PageResult<FeCrmCustomerCare> result = repository.selectPage(2, 10, query);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(22L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmCustomerCarePO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("owner_id =").contains("dept_id =")
                .contains("customer_id =").contains("contact_id =").contains("care_type =")
                .contains("send_channel =").contains("send_status =")
                .contains("birthday >=").contains("birthday <=")
                .contains("AND (customer_name LIKE").contains("OR contact_name LIKE")
                .contains("birthday ASC").contains("id ASC");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("0", 1001L, 10L, 3L, 4L, "birthday", "sms", "sent",
                        LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), "%张%");
    }

    @Test
    @DisplayName("status=expired：翻译为生日类型+未处理+生日非空+本月+已过生日（EXTRACT 占位符绑参）")
    void expired查询期翻译() {
        CustomerCareQuery query = new CustomerCareQuery();
        query.setStatus("expired");
        LambdaQueryWrapper<FeCrmCustomerCarePO> wrapper = lastPageWrapper(query);
        String sql = wrapper.getSqlSegment();
        assertThat(sql).contains("care_type =").contains("status =").contains("birthday IS NOT NULL")
                .contains("EXTRACT(MONTH FROM birthday) =").contains("EXTRACT(DAY FROM birthday) <=");
        LocalDate today = LocalDate.now();
        assertThat(wrapper.getParamNameValuePairs().values())
                .contains("birthday", "unhandled", today.getMonthValue(), today.getDayOfMonth());
    }

    @Test
    @DisplayName("status=unhandled：等值未处理 + 四分支 OR 排除过期候选（非生日/生日空/非本月/未过生日）")
    void unhandled排除过期候选() {
        CustomerCareQuery query = new CustomerCareQuery();
        query.setStatus("unhandled");
        LambdaQueryWrapper<FeCrmCustomerCarePO> wrapper = lastPageWrapper(query);
        String sql = wrapper.getSqlSegment();
        assertThat(sql).contains("status =")
                .contains("AND (care_type <>").contains("OR birthday IS NULL")
                .contains("OR EXTRACT(MONTH FROM birthday) <>").contains("OR EXTRACT(DAY FROM birthday) >");
        assertThat(wrapper.getParamNameValuePairs().values()).contains("unhandled", "birthday");
    }

    @Test
    @DisplayName("其它 status：原样等值，不做过期翻译；空白 status 不追加")
    void 其它状态原样等值() {
        CustomerCareQuery query = new CustomerCareQuery();
        query.setStatus("handled");
        LambdaQueryWrapper<FeCrmCustomerCarePO> wrapper = lastPageWrapper(query);
        assertThat(wrapper.getSqlSegment()).contains("status =").doesNotContain("EXTRACT");
        assertThat(wrapper.getParamNameValuePairs().values()).contains("handled");

        CustomerCareQuery blank = new CustomerCareQuery();
        blank.setStatus(" ");
        assertThat(lastPageWrapper(blank).getSqlSegment()).doesNotContain("status =");
    }

    @Test
    @DisplayName("selectPage：null query 只保留软删 + 双升序；selectList LIMIT 1000")
    @SuppressWarnings("unchecked")
    void 空query与列表上限() {
        assertThat(lastPageWrapper(null).getSqlSegment())
                .contains("del_flag =").doesNotContain("owner_id =").doesNotContain("LIKE")
                .contains("birthday ASC").contains("id ASC");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        assertThat(repository.selectList(null)).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper<FeCrmCustomerCarePO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("LIMIT 1000");
    }

    @Test
    @DisplayName("insert：回填 id；update：透传；updateBatch 求和（null 计 0）；异常不吞")
    void 写路径透传() {
        when(mapper.insert(any(FeCrmCustomerCarePO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmCustomerCarePO.class).setId(88L);
            return 1;
        });
        FeCrmCustomerCare entity = new FeCrmCustomerCare();
        entity.setDelFlag("0");
        assertThat(repository.insert(entity)).isEqualTo(88L);
        assertThat(entity.getId()).isEqualTo(88L);

        when(mapper.updateById(any(FeCrmCustomerCarePO.class))).thenReturn(2);
        assertThat(repository.update(entity)).isEqualTo(2);

        assertThat(repository.updateBatch(null)).isZero();
        assertThat(repository.updateBatch(List.of())).isZero();
        BatchResult withCounts = new BatchResult(null, null);
        withCounts.setUpdateCounts(new int[]{1, 2});
        BatchResult nullCounts = new BatchResult(null, null);
        when(mapper.updateById(anyList())).thenReturn(List.of(withCounts, nullCounts));
        assertThat(repository.updateBatch(List.of(entity))).isEqualTo(3);

        BatchResult noInfo = new BatchResult(null, null);
        noInfo.setUpdateCounts(new int[]{-2, 2, -2});
        when(mapper.updateById(anyList())).thenReturn(List.of(noInfo));
        assertThat(repository.updateBatch(List.of(entity))).isEqualTo(4);

        when(mapper.updateById(any(FeCrmCustomerCarePO.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.update(entity))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }

    @Test
    @DisplayName("deleteById：set del_flag='1'+update_time，where id+del_flag='0'")
    @SuppressWarnings("unchecked")
    void deleteById逻辑删除() {
        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        assertThat(repository.deleteById(7L)).isEqualTo(1);
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmCustomerCarePO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet()).contains("del_flag=").contains("update_time=");
        assertThat(captor.getValue().getSqlSegment()).contains("id =").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(7L, "0", "1");
    }
}