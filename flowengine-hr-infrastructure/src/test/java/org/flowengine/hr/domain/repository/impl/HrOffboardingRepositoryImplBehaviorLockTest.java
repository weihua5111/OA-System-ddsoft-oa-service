package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrOffboarding;
import org.flowengine.infrastructure.hr.mapper.HrOffboardingMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.flowengine.hr.domain.repository.impl.HrH1MapperAgnosticTestSupport.get;
import static org.flowengine.hr.domain.repository.impl.HrH1MapperAgnosticTestSupport.initTableInfo;
import static org.flowengine.hr.domain.repository.impl.HrH1MapperAgnosticTestSupport.newRecord;
import static org.flowengine.hr.domain.repository.impl.HrH1MapperAgnosticTestSupport.recordingMapper;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * H2 行为锁定：离职单仓储（剥离前基线，剥离后原样复跑证明等价）。
 * 钉死：del_flag 过滤 + LIMIT 1、分页条件（user_id/type/last_work_date/approval_status）与稳定排序、
 * insert 默认值补齐与主键回填、显式 revision 乐观锁 +1 与整行 SET（null 覆盖，含 handover/attachments JSON 整块）、
 * 显式逻辑删记录操作人。
 */
@Tag("dev")
class HrOffboardingRepositoryImplBehaviorLockTest {

    private final AtomicReference<Object> inserted = new AtomicReference<>();
    private HrOffboardingMapper mapper;
    private HrOffboardingRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        mapper = recordingMapper(HrOffboardingMapper.class, inserted);
        repository = new HrOffboardingRepositoryImpl(mapper);
    }

    @BeforeAll
    static void init() {
        initTableInfo(HrOffboardingMapper.class);
    }

    @Test
    void selectById_只查未删除_LIMIT1_null短路() {
        AtomicReference<Object> wrapperRef = new AtomicReference<>();
        doAnswer(inv -> {
            wrapperRef.set(inv.getArgument(0));
            return newRecord(HrOffboardingMapper.class, "id", 7L, "userId", 100L,
                    "type", "主动辞职", "settlementDays", 21);
        }).when(mapper).selectOne(any());

        HrOffboarding result = repository.selectById(7L);
        assertEquals(7L, result.getId());
        assertEquals(100L, result.getUserId());
        assertEquals("主动辞职", result.getType());
        assertEquals(21, result.getSettlementDays());

        LambdaQueryWrapper<?> w = (LambdaQueryWrapper<?>) wrapperRef.get();
        assertTrue(w.getSqlSegment().contains("id ="), w.getSqlSegment());
        assertTrue(w.getSqlSegment().contains("del_flag ="), w.getSqlSegment());
        assertTrue(w.getSqlSegment().contains("LIMIT 1"), w.getSqlSegment());
        assertTrue(w.getParamNameValuePairs().containsValue(7L));
        assertTrue(w.getParamNameValuePairs().containsValue("0"));

        assertNull(repository.selectById(null));
        verify(mapper, times(1)).selectOne(any());
    }

    @Test
    void selectPage_条件过滤_稳定排序_记录转换() {
        AtomicReference<Object> wrapperRef = new AtomicReference<>();
        when(mapper.selectPage(any(), any())).thenAnswer(inv -> {
            wrapperRef.set(inv.getArgument(1));
            Page<Object> page = inv.getArgument(0);
            page.setRecords(List.of(newRecord(HrOffboardingMapper.class, "id", 7L)));
            page.setTotal(1L);
            return page;
        });

        PageResult<HrOffboarding> result = repository.selectPage(2, 10,
                new HrOffboarding().setUserId(100L).setType("退休").setLastWorkDate(LocalDate.of(2026, 1, 5))
                        .setApprovalStatus("effected"));
        assertEquals(1, result.getRows().size());
        assertEquals(7L, result.getRows().get(0).getId());
        assertEquals(1L, result.getTotal());
        assertEquals(2, result.getPageNum());
        assertEquals(10, result.getPageSize());

        LambdaQueryWrapper<?> w = (LambdaQueryWrapper<?>) wrapperRef.get();
        for (String frag : new String[]{"del_flag =", "user_id =", "type =", "last_work_date =", "approval_status ="}) {
            assertTrue(w.getSqlSegment().contains(frag), frag + " -> " + w.getSqlSegment());
        }
        assertTrue(w.getSqlSegment().contains("ORDER BY create_time DESC,id DESC"), w.getSqlSegment());

        repository.selectPage(1, 10, null);
        LambdaQueryWrapper<?> bare = (LambdaQueryWrapper<?>) wrapperRef.get();
        assertTrue(bare.getSqlSegment().contains("del_flag ="), bare.getSqlSegment());
        assertTrue(!bare.getSqlSegment().contains("approval_status ="), bare.getSqlSegment());
    }

    @Test
    void insert_默认值补齐_主键回填() {
        HrOffboarding entity = new HrOffboarding().setUserId(100L).setHandover("[{\"item\":\"电脑\"}]");
        Long id = repository.insert(entity);

        assertEquals(99L, id);
        assertEquals(99L, entity.getId());
        assertEquals("0", get(inserted.get(), "delFlag"));
        assertEquals(0, get(inserted.get(), "revision"));
        assertNotNull(get(inserted.get(), "createTime"));
        assertEquals("0", entity.getDelFlag());
        assertEquals(0, entity.getRevision());
        assertNotNull(entity.getCreateTime());
    }

    @Test
    void insert_预设值不覆盖() {
        LocalDateTime fixed = LocalDateTime.of(2026, 1, 1, 8, 0);
        repository.insert(new HrOffboarding().setDelFlag("0").setRevision(5).setCreateTime(fixed));

        assertEquals("0", get(inserted.get(), "delFlag"));
        assertEquals(5, get(inserted.get(), "revision"));
        assertEquals(fixed, get(inserted.get(), "createTime"));
    }

    @Test
    void updateById_乐观锁递增_全量SET_null覆盖() {
        AtomicReference<Object> wrapperRef = new AtomicReference<>();
        when(mapper.update(any(), any())).thenAnswer(inv -> {
            wrapperRef.set(inv.getArgument(1));
            return 1;
        });

        HrOffboarding entity = new HrOffboarding().setId(7L).setRevision(3).setApprovalStatus("approved");
        assertEquals(1, repository.updateById(entity));

        LambdaUpdateWrapper<?> w = (LambdaUpdateWrapper<?>) wrapperRef.get();
        String sqlSet = w.getSqlSet();
        for (String col : new String[]{"revision=", "update_time=", "user_id=", "type=", "last_work_date=",
                "reason=", "handover=", "settlement_days=", "attachments=", "approval_status=",
                "process_instance_id=", "approved_by=", "approved_time=", "approval_comment=",
                "remark=", "update_by="}) {
            assertTrue(sqlSet.contains(col), col + " -> " + sqlSet);
        }
        assertTrue(w.getSqlSegment().contains("id ="), w.getSqlSegment());
        assertTrue(w.getSqlSegment().contains("revision ="), w.getSqlSegment());
        assertTrue(w.getSqlSegment().contains("del_flag ="), w.getSqlSegment());
        assertTrue(w.getParamNameValuePairs().containsValue(3));
        assertTrue(w.getParamNameValuePairs().containsValue(4));
        assertTrue(w.getParamNameValuePairs().containsValue(null));
    }

    @Test
    void updateById_缺主键或版本_零交互() {
        assertEquals(0, repository.updateById(null));
        assertEquals(0, repository.updateById(new HrOffboarding().setRevision(1)));
        assertEquals(0, repository.updateById(new HrOffboarding().setId(7L)));
        verifyNoInteractions(mapper);
    }

    @Test
    void deleteByIds_逻辑删_记录操作人_空集短路() {
        AtomicReference<Object> wrapperRef = new AtomicReference<>();
        when(mapper.update(any(), any())).thenAnswer(inv -> {
            wrapperRef.set(inv.getArgument(1));
            return 2;
        });

        assertEquals(2, repository.deleteByIds(List.of(7L, 8L), "op-user"));
        LambdaUpdateWrapper<?> w = (LambdaUpdateWrapper<?>) wrapperRef.get();
        assertTrue(w.getSqlSet().contains("del_flag="), w.getSqlSet());
        assertTrue(w.getSqlSet().contains("update_by="), w.getSqlSet());
        assertTrue(w.getSqlSet().contains("update_time="), w.getSqlSet());
        assertTrue(w.getSqlSegment().contains("id IN"), w.getSqlSegment());
        assertTrue(w.getSqlSegment().contains("del_flag ="), w.getSqlSegment());
        assertTrue(w.getParamNameValuePairs().containsValue("1"));
        assertTrue(w.getParamNameValuePairs().containsValue("op-user"));

        assertEquals(0, repository.deleteByIds(List.of(), "op-user"));
        assertEquals(0, repository.deleteByIds(null, "op-user"));
        verify(mapper, times(1)).update(any(), any());
    }
}
