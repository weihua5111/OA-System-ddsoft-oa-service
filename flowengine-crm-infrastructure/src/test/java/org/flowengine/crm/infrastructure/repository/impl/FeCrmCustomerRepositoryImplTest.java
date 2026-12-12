package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.executor.BatchResult;
import org.flowengine.crm.domain.entity.FeCrmCustomer;
import org.flowengine.crm.domain.query.CustomerQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmCustomerMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmCustomerPO;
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
import java.time.LocalDateTime;
import java.time.LocalTime;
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
 * {@link FeCrmCustomerRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：垃圾池默认排除（isTrash 未指定 ne '1'，指定则等值）、布尔旗标转 char(1)、
 * 置顶 is_top DESC 先于用户排序、customerName 专用 like 与 keyword 独立叠加、
 * 最后跟进区间独立于创建区间、判重计数、updateTopFlag 只改一列、
 * updateBatch 的 -2 按 1 计。
 *
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmCustomerRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmCustomerRepositoryImplTest {

    @Mock
    private FeCrmCustomerMapper mapper;

    @InjectMocks
    private FeCrmCustomerRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmCustomerPO.class);
    }

    private static FeCrmCustomerPO po(long id) {
        FeCrmCustomerPO po = new FeCrmCustomerPO();
        po.setId(id);
        po.setDelFlag("0");
        return po;
    }

    @SuppressWarnings("unchecked")
    private LambdaQueryWrapper<FeCrmCustomerPO> lastPageWrapper(CustomerQuery query) {
        Page<FeCrmCustomerPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, query);
        return (LambdaQueryWrapper<FeCrmCustomerPO>) mockingDetails(mapper).getInvocations().stream()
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
        ArgumentCaptor<LambdaQueryWrapper<FeCrmCustomerPO>> captor =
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
                .extracting(FeCrmCustomer::getId).containsExactly(1L, 2L);
    }

    @Test
    @DisplayName("selectPage：旗标转 char(1) + 垃圾池默认排除 + 双名称条件独立 + 双区间 + 置顶先于默认排序")
    @SuppressWarnings("unchecked")
    void selectPage全条件() {
        Page<FeCrmCustomerPO> page = new Page<>(2, 10);
        page.setRecords(List.of(po(1L)));
        page.setTotal(30L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        CustomerQuery query = new CustomerQuery();
        query.setStatus("active");
        query.setSource("web");
        query.setCustomerType("enterprise");
        query.setLevel(3);
        query.setIndustry("软件");
        query.setCity("杭州");
        query.setIsPublic(true);
        query.setIsKey(false);
        query.setProtectFlag(true);
        query.setOwnerId(1001L);
        query.setDeptId(10L);
        query.setKeyword("张");
        query.setCustomerName("张三公司");
        query.setDateStart(LocalDate.of(2026, 12, 1));
        query.setDateEnd(LocalDate.of(2026, 12, 12));
        query.setLastFollowupStart(LocalDateTime.of(2026, 12, 1, 0, 0));
        query.setLastFollowupEnd(LocalDateTime.of(2026, 12, 12, 0, 0));

        PageResult<FeCrmCustomer> result = repository.selectPage(2, 10, query);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(30L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmCustomerPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("status =").contains("source =")
                .contains("customer_type =").contains("level =").contains("industry =").contains("city =")
                .contains("is_public =").contains("is_key =").contains("protect_flag =")
                .contains("is_trash <>").contains("owner_id =").contains("dept_id =")
                .contains("AND (customer_name LIKE").contains("OR customer_no LIKE")
                .contains("create_time >=").contains("create_time <=")
                .contains("last_followup_time >=").contains("last_followup_time <=")
                .contains("is_top DESC").contains("create_time DESC").contains("id ASC");
        // 置顶排序必须在用户排序之前
        assertThat(sql.indexOf("is_top DESC")).isLessThan(sql.indexOf("create_time DESC"));
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("0", "active", "web", "enterprise", 3, "软件", "杭州", "1",
                        1001L, 10L, "%张%", "%张三公司%",
                        LocalDate.of(2026, 12, 1).atStartOfDay(),
                        LocalDateTime.of(LocalDate.of(2026, 12, 12), LocalTime.MAX));
    }

    @Test
    @DisplayName("垃圾池页签：显式 isTrash=true 时等值 '1'，不再追加 ne")
    void 垃圾池显式等值() {
        CustomerQuery query = new CustomerQuery();
        query.setIsTrash(true);
        LambdaQueryWrapper<FeCrmCustomerPO> wrapper = lastPageWrapper(query);
        assertThat(wrapper.getSqlSegment()).contains("is_trash =").doesNotContain("is_trash <>");
        assertThat(wrapper.getParamNameValuePairs().values()).contains("1");
    }

    @Test
    @DisplayName("排序白名单：lastFollowupTime asc 命中；白名单外回落 create_time DESC（置顶仍最先）")
    void 排序白名单口径() {
        CustomerQuery sorted = new CustomerQuery();
        sorted.setOrderBy("lastFollowupTime");
        sorted.setOrderDirection("asc");
        String sql = lastPageWrapper(sorted).getSqlSegment();
        assertThat(sql).contains("is_top DESC").contains("last_followup_time ASC").contains("id ASC");

        CustomerQuery illegal = new CustomerQuery();
        illegal.setOrderBy("hack");
        assertThat(lastPageWrapper(illegal).getSqlSegment())
                .contains("is_top DESC").contains("create_time DESC").contains("id ASC");
    }

    @Test
    @DisplayName("null query：selectPage/selectList 走默认条件与默认排序，不再抛 NPE")
    @SuppressWarnings("unchecked")
    void nullQuery走默认口径() {
        Page<FeCrmCustomerPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmCustomerPO>> pageCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), pageCaptor.capture());
        assertThat(pageCaptor.getValue().getSqlSegment())
                .contains("del_flag =").contains("is_top DESC").contains("create_time DESC").contains("id ASC");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        repository.selectList(null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmCustomerPO>> listCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(listCaptor.capture());
        assertThat(listCaptor.getValue().getSqlSegment())
                .contains("del_flag =").contains("is_top DESC").contains("create_time DESC").contains("id ASC").contains("LIMIT 1000");
    }

    @Test
    @DisplayName("selectByCustomerName：空白返回 null 不触库；trim 等值 + id ASC + LIMIT 1；未命中 null")
    @SuppressWarnings("unchecked")
    void selectByCustomerName口径() {
        assertThat(repository.selectByCustomerName(" ")).isNull();
        verifyNoInteractions(mapper);

        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(po(3L));
        assertThat(repository.selectByCustomerName(" 张三公司 ").getId()).isEqualTo(3L);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmCustomerPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectOne(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("customer_name =").contains("del_flag =").contains("id ASC").contains("LIMIT 1");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains("张三公司", "0");

        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);
        assertThat(repository.selectByCustomerName("张三公司")).isNull();
    }

    @Test
    @DisplayName("countByCustomerName：空白不触库计 0；excludeId ne；null 计数兜底 0")
    @SuppressWarnings("unchecked")
    void countByCustomerName口径() {
        assertThat(repository.countByCustomerName("", 1L)).isZero();
        verifyNoInteractions(mapper);

        when(mapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(2L);
        assertThat(repository.countByCustomerName("张三公司", 7L)).isEqualTo(2L);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmCustomerPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectCount(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("customer_name =").contains("del_flag =").contains("id <>");

        when(mapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(null);
        assertThat(repository.countByCustomerName("张三公司", null)).isZero();
    }

    @Test
    @DisplayName("selectList：LIMIT 1000；insert 回填 id；update 透传")
    @SuppressWarnings("unchecked")
    void 列表上限与写路径() {
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        assertThat(repository.selectList(new CustomerQuery())).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper<FeCrmCustomerPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("LIMIT 1000");

        when(mapper.insert(any(FeCrmCustomerPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmCustomerPO.class).setId(88L);
            return 1;
        });
        FeCrmCustomer entity = new FeCrmCustomer();
        entity.setDelFlag("0");
        assertThat(repository.insert(entity)).isEqualTo(88L);
        assertThat(entity.getId()).isEqualTo(88L);

        when(mapper.updateById(any(FeCrmCustomerPO.class))).thenReturn(2);
        assertThat(repository.update(entity)).isEqualTo(2);
    }

    @Test
    @DisplayName("updateBatch：null/空计 0；-2 按 1 计；results 为 null 计 0")
    void updateBatch负数按1计() {
        assertThat(repository.updateBatch(null)).isZero();
        assertThat(repository.updateBatch(List.of())).isZero();
        verifyNoInteractions(mapper);

        BatchResult mixed = new BatchResult(null, null);
        mixed.setUpdateCounts(new int[]{-2, 3});
        when(mapper.updateById(anyList())).thenReturn(List.of(mixed));
        FeCrmCustomer entity = new FeCrmCustomer();
        entity.setId(1L);
        assertThat(repository.updateBatch(List.of(entity))).isEqualTo(4);

        when(mapper.updateById(anyList())).thenReturn(null);
        assertThat(repository.updateBatch(List.of(entity))).isZero();
    }

    @Test
    @DisplayName("updateTopFlag：null/空计 0 不触库；只 set is_top 一列 + in ids + 软删")
    @SuppressWarnings("unchecked")
    void updateTopFlag单列口径() {
        assertThat(repository.updateTopFlag(null, "1")).isZero();
        assertThat(repository.updateTopFlag(List.of(), "1")).isZero();
        verifyNoInteractions(mapper);

        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(2);
        assertThat(repository.updateTopFlag(List.of(1L, 2L), "1")).isEqualTo(2);
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmCustomerPO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet()).contains("is_top=").doesNotContain("del_flag=");
        assertThat(captor.getValue().getSqlSegment()).contains("id IN").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains("1", 1L, 2L, "0");
    }

    @Test
    @DisplayName("deleteById：set del_flag='1'+update_time，where id+del_flag='0'；异常原样上抛")
    @SuppressWarnings("unchecked")
    void deleteById逻辑删除与异常() {
        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        assertThat(repository.deleteById(7L)).isEqualTo(1);
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmCustomerPO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet()).contains("del_flag=").contains("update_time=");
        assertThat(captor.getValue().getSqlSegment()).contains("id =").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(7L, "0", "1");

        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.deleteById(7L))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }
}