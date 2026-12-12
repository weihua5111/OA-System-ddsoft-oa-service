package org.flowengine.monitor.repository.impl;

import org.flowengine.monitor.infrastructure.persistence.mapper.FeOaDocSumDayMapper;
import org.flowengine.monitor.infrastructure.persistence.mapper.FeOaDocSumMonthMapper;
import org.flowengine.monitor.infrastructure.persistence.mapper.FeOaDocSumQuarterMapper;
import org.flowengine.monitor.infrastructure.persistence.mapper.FeOaDocSumWeekMapper;
import org.flowengine.monitor.infrastructure.persistence.po.FeOaDocSumDayPO;
import org.flowengine.monitor.infrastructure.persistence.po.FeOaDocSumMonthPO;
import org.flowengine.monitor.infrastructure.persistence.po.FeOaDocSumQuarterPO;
import org.flowengine.monitor.infrastructure.persistence.po.FeOaDocSumWeekPO;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 文档统计仓储实现行为锁定测试。
 * 锁定：新增生成 UUID 主键与创建/更新审计时间、更新只刷新更新时间不动主键与创建时间、
 * PO 与 Map 的双向转换口径（查无返回 null 而非空 Map）。
 */
@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class DocSumRepositoryImplTest {

    @Mock
    private FeOaDocSumDayMapper dayMapper;
    @Mock
    private FeOaDocSumWeekMapper weekMapper;
    @Mock
    private FeOaDocSumMonthMapper monthMapper;
    @Mock
    private FeOaDocSumQuarterMapper quarterMapper;

    @InjectMocks
    private DocSumRepositoryImpl repository;

    @Test
    void 新增日统计_生成UUID主键与审计时间且字段映射() {
        LocalDateTime before = LocalDateTime.now();
        Map<String, Object> data = new HashMap<>();
        data.put("userName", "张三");
        data.put("status", 1);
        repository.insertDay(data);
        LocalDateTime after = LocalDateTime.now();

        ArgumentCaptor<FeOaDocSumDayPO> captor = ArgumentCaptor.forClass(FeOaDocSumDayPO.class);
        verify(dayMapper).insert(captor.capture());
        FeOaDocSumDayPO po = captor.getValue();
        assertDoesNotThrow(() -> UUID.fromString(po.getId()));
        assertEquals("张三", po.getUserName());
        assertEquals(1, po.getStatus());
        assertNotNull(po.getCreateTime());
        assertNotNull(po.getUpdateTime());
        assertTrue(!po.getCreateTime().isBefore(before) && !po.getCreateTime().isAfter(after));
    }

    @Test
    void 按ID查日统计_查无返回null() {
        when(dayMapper.selectById("missing")).thenReturn(null);
        assertNull(repository.selectDayById("missing"));
    }

    @Test
    void 按ID查日统计_PO转Map保留字段() {
        FeOaDocSumDayPO po = new FeOaDocSumDayPO();
        po.setId("id-1");
        po.setUserName("张三");
        when(dayMapper.selectById("id-1")).thenReturn(po);

        Map<String, Object> map = repository.selectDayById("id-1");
        assertEquals("id-1", map.get("id"));
        assertEquals("张三", map.get("userName"));
    }

    @Test
    void 更新日统计_只刷新更新时间不动主键与创建时间() {
        Map<String, Object> data = new HashMap<>();
        data.put("id", "id-1");
        data.put("status", 2);
        repository.updateDayById(data);

        ArgumentCaptor<FeOaDocSumDayPO> captor = ArgumentCaptor.forClass(FeOaDocSumDayPO.class);
        verify(dayMapper).updateById(captor.capture());
        FeOaDocSumDayPO po = captor.getValue();
        assertEquals("id-1", po.getId());
        assertEquals(2, po.getStatus());
        assertNotNull(po.getUpdateTime());
        assertNull(po.getCreateTime());
    }

    @Test
    void 日统计列表_PO列表转Map列表() {
        FeOaDocSumDayPO po = new FeOaDocSumDayPO();
        po.setUserName("张三");
        when(dayMapper.selectList(null, null, null, null, null, null)).thenReturn(List.of(po));

        List<Map<String, Object>> list = repository.selectDayList(null, null, null, null, null, null);
        assertEquals(1, list.size());
        assertEquals("张三", list.get(0).get("userName"));
    }

    @Test
    void 新增周统计_生成UUID主键与审计时间() {
        repository.insertWeek(new HashMap<>());
        ArgumentCaptor<FeOaDocSumWeekPO> captor = ArgumentCaptor.forClass(FeOaDocSumWeekPO.class);
        verify(weekMapper).insert(captor.capture());
        assertDoesNotThrow(() -> UUID.fromString(captor.getValue().getId()));
        assertNotNull(captor.getValue().getCreateTime());
        assertNotNull(captor.getValue().getUpdateTime());
    }

    @Test
    void 新增月统计_生成UUID主键与审计时间() {
        repository.insertMonth(new HashMap<>());
        ArgumentCaptor<FeOaDocSumMonthPO> captor = ArgumentCaptor.forClass(FeOaDocSumMonthPO.class);
        verify(monthMapper).insert(captor.capture());
        assertDoesNotThrow(() -> UUID.fromString(captor.getValue().getId()));
        assertNotNull(captor.getValue().getCreateTime());
        assertNotNull(captor.getValue().getUpdateTime());
    }

    @Test
    void 新增季度统计_生成UUID主键与审计时间() {
        repository.insertQuarter(new HashMap<>());
        ArgumentCaptor<FeOaDocSumQuarterPO> captor = ArgumentCaptor.forClass(FeOaDocSumQuarterPO.class);
        verify(quarterMapper).insert(captor.capture());
        assertDoesNotThrow(() -> UUID.fromString(captor.getValue().getId()));
        assertNotNull(captor.getValue().getCreateTime());
        assertNotNull(captor.getValue().getUpdateTime());
    }
}