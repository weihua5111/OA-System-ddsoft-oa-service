package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.executor.BatchResult;
import org.flowengine.crm.domain.entity.FeCrmLead;
import org.flowengine.crm.domain.query.LeadQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmLeadMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmLeadPO;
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
 * {@link FeCrmLeadRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：名称/电话判重（trim + id ASC + LIMIT 1）、邮箱计数、
 * isPublic 旗标转换、角色/尊称筛选、置顶先于用户排序、keyword 双列 OR、
 * 最后跟进区间独立、updateBatch 的 -2 按 1 计、updateTopFlag 单列。
 *
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmLeadRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmLeadRepositoryImplTest {

    @Mock
    private FeCrmLeadMapper mapper;

    @InjectMocks
    private FeCrmLeadRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmLeadPO.class);
    }

    private static FeCrmLeadPO po(long id) {
        FeCrmLeadPO po = new FeCrmLeadPO();
        po.setId(id);
        po.setDelFlag("0");
        return po;
    }

    @SuppressWarnings("unchecked")
    private LambdaQueryWrapper<FeCrmLeadPO> lastPageWrapper(LeadQuery query) {
        Page<FeCrmLeadPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, query);
        return (LambdaQueryWrapper<FeCrmLeadPO>) mockingDetails(mapper).getInvocations().stream()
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
        ArgumentCaptor<LambdaQueryWrapper<FeCrmLeadPO>> captor =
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
                .extracting(FeCrmLead::getId).containsExactly(1L, 2L);
    }

    @Test
    @DisplayName("selectPage：isPublic 转 '1' + 角色/尊称等值 + 双区间 + keyword 双列 OR + 置顶先于默认排序")
    @SuppressWarnings("unchecked")
    void selectPage全条件() {
        Page<FeCrmLeadPO> page = new Page<>(2, 10);
        page.setRecords(List.of(po(1L)));
        page.setTotal(33L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        LeadQuery query = new LeadQuery();
        query.setStatus("following");
        query.setSource("web");
        query.setLevel(2);
        query.setIsPublic(true);
        query.setRole("决策人");
        query.setHonorific("先生");
        query.setOwnerId(1001L);
        query.setDeptId(10L);
        query.setKeyword("张");
        query.setDateStart(LocalDate.of(2026, 12, 1));
        query.setDateEnd(LocalDate.of(2026, 12, 12));
        query.setLastFollowupStart(LocalDateTime.of(2026, 12, 1, 0, 0));
        query.setLastFollowupEnd(LocalDateTime.of(2026, 12, 12, 0, 0));

        PageResult<FeCrmLead> result = repository.selectPage(2, 10, query);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(33L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmLeadPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("status =").contains("source =")
                .contains("level =").contains("is_public =").contains("role =").contains("honorific =")
                .contains("owner_id =").contains("dept_id =")
                .contains("AND (lead_name LIKE").contains("OR lead_no LIKE")
                .contains("create_time >=").contains("create_time <=")
                .contains("last_followup_time >=").contains("last_followup_time <=")
                .contains("is_top DESC").contains("create_time DESC").contains("id ASC");
        assertThat(sql.indexOf("is_top DESC")).isLessThan(sql.indexOf("create_time DESC"));
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("0", "following", "web", 2, "1", "决策人", "先生", 1001L, 10L, "%张%",
                        LocalDate.of(2026, 12, 1).atStartOfDay(),
                        LocalDateTime.of(LocalDate.of(2026, 12, 12), LocalTime.MAX));
    }

    @Test
    @DisplayName("排序白名单：nextFollowupTime desc 命中；白名单外回落 create_time DESC")
    void 排序白名单口径() {
        LeadQuery sorted = new LeadQuery();
        sorted.setOrderBy("nextFollowupTime");
        sorted.setOrderDirection("desc");
        assertThat(lastPageWrapper(sorted).getSqlSegment())
                .contains("next_followup_time DESC").contains("id ASC")
                .doesNotContain("create_time DESC");

        LeadQuery illegal = new LeadQuery();
        illegal.setOrderBy("hack");
        assertThat(lastPageWrapper(illegal).getSqlSegment())
                .contains("is_top DESC").contains("create_time DESC").contains("id ASC");
    }

    @Test
    @DisplayName("null query：selectPage/selectList 走默认条件与默认排序，不再抛 NPE")
    @SuppressWarnings("unchecked")
    void nullQuery走默认口径() {
        Page<FeCrmLeadPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmLeadPO>> pageCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), pageCaptor.capture());
        assertThat(pageCaptor.getValue().getSqlSegment())
                .contains("del_flag =").contains("is_top DESC").contains("create_time DESC").contains("id ASC");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        repository.selectList(null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmLeadPO>> listCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(listCaptor.capture());
        assertThat(listCaptor.getValue().getSqlSegment())
                .contains("del_flag =").contains("is_top DESC").contains("create_time DESC").contains("id ASC").contains("LIMIT 1000");
    }

    @Test
    @DisplayName("selectByLeadName / selectByContactPhone：空白不触库；trim 等值 + id ASC + LIMIT 1；未命中 null")
    @SuppressWarnings("unchecked")
    void 名称与电话判重查询() {
        assertThat(repository.selectByLeadName(" ")).isNull();
        assertThat(repository.selectByContactPhone("")).isNull();
        verifyNoInteractions(mapper);

        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(po(3L));
        assertThat(repository.selectByLeadName(" 线索A ").getId()).isEqualTo(3L);
        assertThat(repository.selectByContactPhone(" 13900139000 ").getId()).isEqualTo(3L);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmLeadPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper, org.mockito.Mockito.times(2)).selectOne(captor.capture());
        assertThat(captor.getAllValues().get(0).getSqlSegment())
                .contains("lead_name =").contains("del_flag =").contains("id ASC").contains("LIMIT 1");
        assertThat(captor.getAllValues().get(0).getParamNameValuePairs().values()).contains("线索A", "0");
        assertThat(captor.getAllValues().get(1).getSqlSegment()).contains("contact_phone =");
        assertThat(captor.getAllValues().get(1).getParamNameValuePairs().values()).contains("13900139000", "0");

        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);
        assertThat(repository.selectByLeadName("线索A")).isNull();
    }

    @Test
    @DisplayName("countByLeadName / countByContactPhone / countByContactEmail：空白计 0 不触库；excludeId ne；null 计 0")
    @SuppressWarnings("unchecked")
    void 三计数口径() {
        assertThat(repository.countByLeadName("", 1L)).isZero();
        assertThat(repository.countByContactPhone(" ", 1L)).isZero();
        assertThat(repository.countByContactEmail(null, 1L)).isZero();
        verifyNoInteractions(mapper);

        when(mapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(2L);
        assertThat(repository.countByLeadName("线索A", 7L)).isEqualTo(2L);
        assertThat(repository.countByContactPhone("13900139000", null)).isEqualTo(2L);
        assertThat(repository.countByContactEmail("a@b.c", 7L)).isEqualTo(2L);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmLeadPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper, org.mockito.Mockito.times(3)).selectCount(captor.capture());
        assertThat(captor.getAllValues().get(0).getSqlSegment()).contains("lead_name =").contains("id <>");
        assertThat(captor.getAllValues().get(1).getSqlSegment()).contains("contact_phone =").doesNotContain("id <>");
        assertThat(captor.getAllValues().get(2).getSqlSegment()).contains("contact_email =").contains("id <>");

        when(mapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(null);
        assertThat(repository.countByLeadName("线索A", null)).isZero();
    }

    @Test
    @DisplayName("selectList：LIMIT 1000；insert 回填 id；update 透传；异常不吞")
    @SuppressWarnings("unchecked")
    void 列表上限与写路径() {
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        assertThat(repository.selectList(new LeadQuery())).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper<FeCrmLeadPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("LIMIT 1000");

        when(mapper.insert(any(FeCrmLeadPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmLeadPO.class).setId(88L);
            return 1;
        });
        FeCrmLead entity = new FeCrmLead();
        entity.setDelFlag("0");
        assertThat(repository.insert(entity)).isEqualTo(88L);
        assertThat(entity.getId()).isEqualTo(88L);

        when(mapper.updateById(any(FeCrmLeadPO.class))).thenReturn(2);
        assertThat(repository.update(entity)).isEqualTo(2);

        when(mapper.updateById(any(FeCrmLeadPO.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.update(entity))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }

    @Test
    @DisplayName("updateBatch：-2 按 1 计；updateTopFlag 只 set is_top；deleteById 逻辑删除拼装")
    @SuppressWarnings("unchecked")
    void 批量与置顶与删除() {
        assertThat(repository.updateBatch(null)).isZero();
        assertThat(repository.updateBatch(List.of())).isZero();
        BatchResult mixed = new BatchResult(null, null);
        mixed.setUpdateCounts(new int[]{-2, 2});
        when(mapper.updateById(anyList())).thenReturn(List.of(mixed));
        FeCrmLead entity = new FeCrmLead();
        entity.setId(1L);
        assertThat(repository.updateBatch(List.of(entity))).isEqualTo(3);

        assertThat(repository.updateTopFlag(null, "1")).isZero();
        assertThat(repository.updateTopFlag(List.of(), "1")).isZero();
        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(2);
        assertThat(repository.updateTopFlag(List.of(1L, 2L), "1")).isEqualTo(2);
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmLeadPO>> topCaptor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), topCaptor.capture());
        assertThat(topCaptor.getValue().getSqlSet()).contains("is_top=").doesNotContain("del_flag=");
        assertThat(topCaptor.getValue().getSqlSegment()).contains("id IN").contains("del_flag =");

        assertThat(repository.deleteById(7L)).isEqualTo(2);
    }
}