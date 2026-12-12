package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrHeadcountLog;
import org.flowengine.hr.domain.core.repository.HrHeadcountLogRepository;
import org.flowengine.infrastructure.hr.mapper.HrHeadcountLogMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;

import java.lang.reflect.Method;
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
import static org.mockito.Mockito.when;

/**
 * H1 行为锁定：编制调整留痕仓储（剥离前基线，剥离后原样复跑证明等价）。
 * 钉死：del_flag 过滤 + LIMIT 1、分页稳定排序、append 默认值补齐与主键回填、端口只写不改。
 */
@Tag("dev")
class HrHeadcountLogRepositoryImplBehaviorLockTest {

    private final AtomicReference<Object> inserted = new AtomicReference<>();
    private HrHeadcountLogMapper mapper;
    private HrHeadcountLogRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        mapper = recordingMapper(HrHeadcountLogMapper.class, inserted);
        repository = new HrHeadcountLogRepositoryImpl(mapper);
    }

    @BeforeAll
    static void init() {
        initTableInfo(HrHeadcountLogMapper.class);
    }

    @Test
    void selectById_只查未删除_LIMIT1_null短路() {
        AtomicReference<Object> wrapperRef = new AtomicReference<>();
        doAnswer(inv -> {
            wrapperRef.set(inv.getArgument(0));
            return newRecord(HrHeadcountLogMapper.class, "id", 7L);
        }).when(mapper).selectOne(any());

        HrHeadcountLog result = repository.selectById(7L);
        assertEquals(7L, result.getId());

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
            page.setRecords(List.of(newRecord(HrHeadcountLogMapper.class, "id", 7L)));
            page.setTotal(1L);
            return page;
        });

        PageResult<HrHeadcountLog> result = repository.selectPage(2, 10,
                new HrHeadcountLog().setHeadcountId(20L).setYear(2026));
        assertEquals(1, result.getRows().size());
        assertEquals(7L, result.getRows().get(0).getId());
        assertEquals(1L, result.getTotal());
        assertEquals(2, result.getPageNum());
        assertEquals(10, result.getPageSize());

        LambdaQueryWrapper<?> w = (LambdaQueryWrapper<?>) wrapperRef.get();
        assertTrue(w.getSqlSegment().contains("del_flag ="), w.getSqlSegment());
        assertTrue(w.getSqlSegment().contains("headcount_id ="), w.getSqlSegment());
        assertTrue(w.getSqlSegment().contains("year ="), w.getSqlSegment());
        assertTrue(w.getSqlSegment().contains("ORDER BY create_time DESC,id DESC"), w.getSqlSegment());

        repository.selectPage(1, 10, null);
        LambdaQueryWrapper<?> bare = (LambdaQueryWrapper<?>) wrapperRef.get();
        assertTrue(bare.getSqlSegment().contains("del_flag ="), bare.getSqlSegment());
        assertTrue(!bare.getSqlSegment().contains("headcount_id ="), bare.getSqlSegment());
    }

    @Test
    void append_默认值补齐_主键回填() {
        HrHeadcountLog entity = new HrHeadcountLog().setHeadcountId(20L).setBeforeCount(3).setAfterCount(5);
        Long id = repository.append(entity);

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
    void append_预设调整时间不覆盖() {
        LocalDateTime fixed = LocalDateTime.of(2026, 1, 1, 8, 0);
        repository.append(new HrHeadcountLog().setDelFlag("0").setRevision(5).setCreateTime(fixed));

        assertEquals("0", get(inserted.get(), "delFlag"));
        assertEquals(5, get(inserted.get(), "revision"));
        assertEquals(fixed, get(inserted.get(), "createTime"));
    }

    @Test
    void 端口只写不改_不提供更新删除() {
        for (Method m : HrHeadcountLogRepository.class.getMethods()) {
            assertTrue(!m.getName().equals("updateById") && !m.getName().equals("deleteByIds"),
                    "只写不改端口不得出现更新/删除方法：" + m.getName());
        }
    }
}
