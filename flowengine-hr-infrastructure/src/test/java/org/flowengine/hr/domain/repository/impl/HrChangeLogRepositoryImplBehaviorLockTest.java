package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrChangeLog;
import org.flowengine.infrastructure.hr.mapper.HrChangeLogMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;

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
 * H2 行为锁定：人事变更留痕仓储（剥离前基线，剥离后原样复跑证明等价）。
 * 只写不改：钉死 selectById 的 del_flag 过滤 + LIMIT 1、分页条件
 * （entity/entity_id/entity_name LIKE/field/source_doc/operator）与稳定排序、
 * append 默认值补齐（含业务「变更时间」createTime）与主键回填。
 */
@Tag("dev")
class HrChangeLogRepositoryImplBehaviorLockTest {

    private final AtomicReference<Object> inserted = new AtomicReference<>();
    private HrChangeLogMapper mapper;
    private HrChangeLogRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        mapper = recordingMapper(HrChangeLogMapper.class, inserted);
        repository = new HrChangeLogRepositoryImpl(mapper);
    }

    @BeforeAll
    static void init() {
        initTableInfo(HrChangeLogMapper.class);
    }

    @Test
    void selectById_只查未删除_LIMIT1_null短路() {
        AtomicReference<Object> wrapperRef = new AtomicReference<>();
        doAnswer(inv -> {
            wrapperRef.set(inv.getArgument(0));
            return newRecord(HrChangeLogMapper.class, "id", 7L, "entity", "contract", "operator", "op-user");
        }).when(mapper).selectOne(any());

        HrChangeLog result = repository.selectById(7L);
        assertEquals(7L, result.getId());
        assertEquals("contract", result.getEntity());
        assertEquals("op-user", result.getOperator());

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
            page.setRecords(List.of(newRecord(HrChangeLogMapper.class, "id", 7L)));
            page.setTotal(1L);
            return page;
        });

        PageResult<HrChangeLog> result = repository.selectPage(2, 10,
                new HrChangeLog().setEntity("employee").setEntityId(100L).setEntityName("张三")
                        .setField("phone").setSourceDoc("HR-2026").setOperator("op-user"));
        assertEquals(1, result.getRows().size());
        assertEquals(7L, result.getRows().get(0).getId());
        assertEquals(1L, result.getTotal());
        assertEquals(2, result.getPageNum());
        assertEquals(10, result.getPageSize());

        LambdaQueryWrapper<?> w = (LambdaQueryWrapper<?>) wrapperRef.get();
        for (String frag : new String[]{"del_flag =", "entity =", "entity_id =", "entity_name LIKE",
                "field =", "source_doc =", "operator ="}) {
            assertTrue(w.getSqlSegment().contains(frag), frag + " -> " + w.getSqlSegment());
        }
        assertTrue(w.getSqlSegment().contains("ORDER BY create_time DESC,id DESC"), w.getSqlSegment());

        repository.selectPage(1, 10, null);
        LambdaQueryWrapper<?> bare = (LambdaQueryWrapper<?>) wrapperRef.get();
        assertTrue(bare.getSqlSegment().contains("del_flag ="), bare.getSqlSegment());
        assertTrue(!bare.getSqlSegment().contains("field ="), bare.getSqlSegment());
    }

    @Test
    void append_默认值补齐_主键回填() {
        HrChangeLog entity = new HrChangeLog().setEntity("onboarding").setEntityId(100L);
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
    void append_预设变更时间不覆盖() {
        LocalDateTime fixed = LocalDateTime.of(2026, 1, 1, 8, 0);
        repository.append(new HrChangeLog().setDelFlag("0").setRevision(5).setCreateTime(fixed));

        assertEquals("0", get(inserted.get(), "delFlag"));
        assertEquals(5, get(inserted.get(), "revision"));
        assertEquals(fixed, get(inserted.get(), "createTime"));
    }
}
