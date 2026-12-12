package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.executor.BatchResult;
import org.flowengine.crm.domain.entity.FeCrmContact;
import org.flowengine.crm.domain.query.ContactQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmContactMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmContactPO;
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
 * {@link FeCrmContactRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：最后跟进区间走 fe_crm_customer 子查询（apply 占位符不拼值）、
 * isKey 布尔转 char(1)、判重三计数（blank 不触库 / excludeId ne / null 计 0）、
 * selectByPhone trim + id ASC + LIMIT 1、排序白名单回落、
 * updateBatch 的 SUCCESS_NO_INFO(-2) 按 1 计、逻辑删除拼装。
 *
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmContactRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmContactRepositoryImplTest {

    @Mock
    private FeCrmContactMapper mapper;

    @InjectMocks
    private FeCrmContactRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmContactPO.class);
    }

    private static FeCrmContactPO po(long id) {
        FeCrmContactPO po = new FeCrmContactPO();
        po.setId(id);
        po.setDelFlag("0");
        return po;
    }

    @SuppressWarnings("unchecked")
    private LambdaQueryWrapper<FeCrmContactPO> lastPageWrapper(ContactQuery query) {
        Page<FeCrmContactPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, query);
        return (LambdaQueryWrapper<FeCrmContactPO>) mockingDetails(mapper).getInvocations().stream()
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
        ArgumentCaptor<LambdaQueryWrapper<FeCrmContactPO>> captor =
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
                .extracting(FeCrmContact::getId).containsExactly(1L, 2L);
    }

    @Test
    @DisplayName("selectPage：isKey 转 '1' + 生日/最后联系/创建区间 + keyword 双列 OR + 默认排序 create_time DESC")
    @SuppressWarnings("unchecked")
    void selectPage全条件() {
        Page<FeCrmContactPO> page = new Page<>(2, 10);
        page.setRecords(List.of(po(1L)));
        page.setTotal(25L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        ContactQuery query = new ContactQuery();
        query.setCustomerId(3L);
        query.setOwnerId(1001L);
        query.setDeptId(10L);
        query.setIsKey(true);
        query.setRole("决策人");
        query.setKeyword("张");
        query.setBirthdayStart(LocalDate.of(1990, 1, 1));
        query.setBirthdayEnd(LocalDate.of(1999, 12, 31));
        query.setLastContactStart(LocalDateTime.of(2026, 12, 1, 0, 0));
        query.setLastContactEnd(LocalDateTime.of(2026, 12, 12, 0, 0));
        query.setDateStart(LocalDate.of(2026, 12, 1));
        query.setDateEnd(LocalDate.of(2026, 12, 12));

        PageResult<FeCrmContact> result = repository.selectPage(2, 10, query);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(25L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmContactPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("customer_id =").contains("owner_id =")
                .contains("dept_id =").contains("is_key =").contains("role =")
                .contains("AND (contact_name LIKE").contains("OR phone LIKE")
                .contains("birthday >=").contains("birthday <=")
                .contains("last_contact_time >=").contains("last_contact_time <=")
                .contains("create_time >=").contains("create_time <=")
                .contains("create_time DESC").contains("id ASC");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("0", 3L, 1001L, 10L, "1", "决策人", "%张%",
                        LocalDate.of(1990, 1, 1), LocalDate.of(1999, 12, 31),
                        LocalDate.of(2026, 12, 1).atStartOfDay(),
                        LocalDateTime.of(LocalDate.of(2026, 12, 12), LocalTime.MAX));
    }

    @Test
    @DisplayName("最后跟进区间：走 fe_crm_customer 子查询 apply，占位符绑参不拼值；只给 start 也只一段")
    void 最后跟进子查询口径() {
        ContactQuery query = new ContactQuery();
        LocalDateTime start = LocalDateTime.of(2026, 12, 1, 0, 0);
        LocalDateTime end = LocalDateTime.of(2026, 12, 12, 0, 0);
        query.setLastFollowupStart(start);
        query.setLastFollowupEnd(end);
        LambdaQueryWrapper<FeCrmContactPO> wrapper = lastPageWrapper(query);
        assertThat(wrapper.getSqlSegment())
                .contains("customer_id IN (SELECT id FROM fe_crm_customer WHERE del_flag = '0'")
                .contains("last_followup_time >=").contains("last_followup_time <=");
        assertThat(wrapper.getParamNameValuePairs().values()).contains(start, end);

        ContactQuery startOnly = new ContactQuery();
        startOnly.setLastFollowupStart(start);
        LambdaQueryWrapper<FeCrmContactPO> startWrapper = lastPageWrapper(startOnly);
        assertThat(startWrapper.getSqlSegment()).contains("last_followup_time >=")
                .doesNotContain("last_followup_time <=");
    }

    @Test
    @DisplayName("排序白名单：contactName desc 命中白名单；白名单外回落 create_time DESC + id ASC")
    void 排序白名单口径() {
        ContactQuery sorted = new ContactQuery();
        sorted.setOrderBy("contactName");
        sorted.setOrderDirection("desc");
        assertThat(lastPageWrapper(sorted).getSqlSegment())
                .contains("contact_name DESC").contains("id ASC").doesNotContain("create_time DESC");

        ContactQuery illegal = new ContactQuery();
        illegal.setOrderBy("notInWhitelist");
        assertThat(lastPageWrapper(illegal).getSqlSegment())
                .contains("create_time DESC").contains("id ASC");
    }

    @Test
    @DisplayName("null query：selectPage/selectList 走默认条件与默认排序，不再抛 NPE")
    @SuppressWarnings("unchecked")
    void nullQuery走默认口径() {
        Page<FeCrmContactPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmContactPO>> pageCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), pageCaptor.capture());
        assertThat(pageCaptor.getValue().getSqlSegment())
                .contains("del_flag =").contains("create_time DESC").contains("id ASC");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        repository.selectList(null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmContactPO>> listCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(listCaptor.capture());
        assertThat(listCaptor.getValue().getSqlSegment())
                .contains("del_flag =").contains("create_time DESC").contains("id ASC").contains("LIMIT 1000");
    }

    @Test
    @DisplayName("selectByCustomerId：null 返回空集不触库；customer_id + 软删 + id ASC + LIMIT 1000")
    @SuppressWarnings("unchecked")
    void selectByCustomerId口径() {
        assertThat(repository.selectByCustomerId(null)).isEmpty();
        verifyNoInteractions(mapper);

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(po(1L)));
        assertThat(repository.selectByCustomerId(3L)).hasSize(1);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmContactPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("customer_id =").contains("del_flag =").contains("id ASC").contains("LIMIT 1000");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(3L, "0");
    }

    @Test
    @DisplayName("countByPhone：空白不触库计 0；excludeId 追加 ne；selectCount 返回 null 计 0")
    @SuppressWarnings("unchecked")
    void countByPhone口径() {
        assertThat(repository.countByPhone(" ", 1L)).isZero();
        verifyNoInteractions(mapper);

        when(mapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(2L);
        assertThat(repository.countByPhone("13900139000", 7L)).isEqualTo(2L);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmContactPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectCount(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("phone =").contains("del_flag =").contains("id <>");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains("13900139000", "0", 7L);

        when(mapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(null);
        assertThat(repository.countByPhone("13900139000", null)).isZero();
    }

    @Test
    @DisplayName("countByEmail / countByWechat：空白不触库计 0；等值 + 软删 + excludeId ne")
    @SuppressWarnings("unchecked")
    void countByEmail与Wechat口径() {
        assertThat(repository.countByEmail(null, 1L)).isZero();
        assertThat(repository.countByWechat("", 1L)).isZero();
        verifyNoInteractions(mapper);

        when(mapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(1L);
        assertThat(repository.countByEmail("a@b.c", 7L)).isEqualTo(1L);
        assertThat(repository.countByWechat("wx-1", null)).isEqualTo(1L);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmContactPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper, org.mockito.Mockito.times(2)).selectCount(captor.capture());
        assertThat(captor.getAllValues().get(0).getSqlSegment()).contains("email =").contains("id <>");
        assertThat(captor.getAllValues().get(1).getSqlSegment()).contains("wechat =").doesNotContain("id <>");
    }

    @Test
    @DisplayName("selectByPhone：空白返回 null 不触库；入参 trim 后等值 + id ASC + LIMIT 1；未命中 null")
    @SuppressWarnings("unchecked")
    void selectByPhone口径() {
        assertThat(repository.selectByPhone(" ")).isNull();
        verifyNoInteractions(mapper);

        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(po(3L));
        assertThat(repository.selectByPhone(" 13900139000 ").getId()).isEqualTo(3L);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmContactPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectOne(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("phone =").contains("del_flag =").contains("id ASC").contains("LIMIT 1");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains("13900139000", "0");

        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);
        assertThat(repository.selectByPhone("13900139000")).isNull();
    }

    @Test
    @DisplayName("selectList：LIMIT 1000；insert 回填 id；update 透传")
    @SuppressWarnings("unchecked")
    void 列表上限与写路径() {
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        assertThat(repository.selectList(new ContactQuery())).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper<FeCrmContactPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("LIMIT 1000");

        when(mapper.insert(any(FeCrmContactPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmContactPO.class).setId(88L);
            return 1;
        });
        FeCrmContact entity = new FeCrmContact();
        entity.setDelFlag("0");
        assertThat(repository.insert(entity)).isEqualTo(88L);
        assertThat(entity.getId()).isEqualTo(88L);

        when(mapper.updateById(any(FeCrmContactPO.class))).thenReturn(2);
        assertThat(repository.update(entity)).isEqualTo(2);
    }

    @Test
    @DisplayName("updateBatch：null/空计 0；SUCCESS_NO_INFO(-2) 按 1 计，正常行数照加；results 为 null 计 0")
    void updateBatch负数按1计() {
        assertThat(repository.updateBatch(null)).isZero();
        assertThat(repository.updateBatch(List.of())).isZero();
        verifyNoInteractions(mapper);

        BatchResult mixed = new BatchResult(null, null);
        mixed.setUpdateCounts(new int[]{-2, 2, -2});
        when(mapper.updateById(anyList())).thenReturn(List.of(mixed));
        FeCrmContact entity = new FeCrmContact();
        entity.setId(1L);
        assertThat(repository.updateBatch(List.of(entity))).isEqualTo(4);

        when(mapper.updateById(anyList())).thenReturn(null);
        assertThat(repository.updateBatch(List.of(entity))).isZero();
    }

    @Test
    @DisplayName("deleteById：set del_flag='1'+update_time，where id+del_flag='0'；异常原样上抛")
    @SuppressWarnings("unchecked")
    void deleteById逻辑删除与异常() {
        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        assertThat(repository.deleteById(7L)).isEqualTo(1);
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmContactPO>> captor =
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