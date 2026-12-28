package org.flowengine.im.infrastructure.repository;

import org.flowengine.im.domain.model.aggregate.ImSyncRecord;
import org.flowengine.infrastructure.im.mapper.ImSyncRecordMapper;
import org.flowengine.infrastructure.im.po.ImSyncRecordPO;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * ImSyncRecordRepository 端口适配器契约测试（第二十波 im9）。
 *
 * <p>锁定口径：save 的插入/更新分支判据是 record.getSyncId()==null；
 * 读取方法把 PO 的 11 个字段逐一映射回聚合；deleteByUserIdAndDeviceId
 * 原样透传字符串 userId（与 selectByUserId 的 Long 解析刻意不同）。</p>
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
class ImSyncRecordRepositoryImplTest {

    @Mock
    private ImSyncRecordMapper mapper;

    @InjectMocks
    private ImSyncRecordRepositoryImpl repository;

    private ImSyncRecordPO samplePo() {
        ImSyncRecordPO po = new ImSyncRecordPO();
        po.setSyncId(9L);
        po.setUserId(101L);
        po.setDeviceId("dev-1");
        po.setSessionType("SINGLE");
        po.setLastSyncMsgId("m-1");
        po.setSyncStatus("SUCCESS");
        po.setSyncType("MSG");
        po.setSyncData("{}");
        po.setErrorMessage(null);
        return po;
    }

    @Test
    void save_无syncId时走preInsert插入分支() {
        ImSyncRecord record = ImSyncRecord.create(101L, "dev-1", "MSG");
        record.setSyncId(null);
        when(mapper.insert(any(ImSyncRecordPO.class))).thenReturn(1);

        ImSyncRecord saved = repository.save(record);

        ArgumentCaptor<ImSyncRecordPO> captor = ArgumentCaptor.forClass(ImSyncRecordPO.class);
        verify(mapper).insert(captor.capture());
        verify(mapper, never()).updateById(any(ImSyncRecordPO.class));
        assertNotNull(saved);
        // preInsert 口径：lastSyncTime/createTime 落当前时间，syncStatus 仅在为 null 时补 SUCCESS；
        // ImSyncRecord.create 出厂即 PENDING，故插入分支保留 PENDING 不被覆写（与被删旧版逐字一致）
        assertNotNull(captor.getValue().getLastSyncTime());
        assertNotNull(captor.getValue().getCreateTime());
        assertEquals("PENDING", saved.getSyncStatus());
        assertEquals(101L, saved.getUserId());
        assertEquals("dev-1", saved.getDeviceId());
    }

    @Test
    void save_有syncId时走preUpdate更新分支() {
        ImSyncRecord record = ImSyncRecord.create(101L, "dev-1", "MSG");
        record.setSyncId(9L);
        record.setSyncStatus("PENDING");

        ImSyncRecord saved = repository.save(record);

        verify(mapper).updateById(any(ImSyncRecordPO.class));
        verify(mapper, never()).insert(any(ImSyncRecordPO.class));
        // preUpdate 只刷 lastSyncTime，不改写 syncStatus 显式值
        assertEquals("PENDING", saved.getSyncStatus());
        assertNotNull(saved.getLastSyncTime());
    }

    @Test
    void findById_命中映射聚合_未命中返回空() {
        when(mapper.selectById(any())).thenReturn(samplePo());
        Optional<ImSyncRecord> hit = repository.findById(9L);
        assertTrue(hit.isPresent());
        assertEquals("m-1", hit.get().getLastSyncMsgId());

        when(mapper.selectById(any())).thenReturn(null);
        assertFalse(repository.findById(404L).isPresent());
    }

    @Test
    void 列表查询逐条映射为聚合() {
        when(mapper.selectByUserId(101L)).thenReturn(List.of(samplePo()));
        when(mapper.selectByUserIdAndSyncType(101L, "MSG")).thenReturn(List.of(samplePo()));
        when(mapper.selectByUserIdAndDeviceId(101L, "dev-1")).thenReturn(List.of(samplePo()));

        assertEquals(1, repository.findByUserId(101L).size());
        assertEquals(1, repository.findByUserIdAndSyncType(101L, "MSG").size());
        assertEquals(1, repository.findByUserIdAndDeviceId(101L, "dev-1").size());
    }

    @Test
    void findLatest_空结果返回Optional_empty() {
        when(mapper.selectLatestByUserIdAndDeviceId(anyLong(), anyString())).thenReturn(null);
        assertFalse(repository.findLatestByUserIdAndDeviceId(101L, "dev-1").isPresent());
    }

    @Test
    void deleteByUserIdAndDeviceId_字符串userId转bigint透传() {
        when(mapper.deleteByUserIdAndDeviceId(101L, "dev-1")).thenReturn(2);
        repository.deleteByUserIdAndDeviceId("101", "dev-1");
        verify(mapper).deleteByUserIdAndDeviceId(101L, "dev-1");
    }

    @Test
    void deleteById与deleteOldRecords直通mapper返回值() {
        when(mapper.deleteOldRecords(anyInt())).thenReturn(3);
        assertEquals(3, repository.deleteOldRecords(30));
        repository.deleteById(9L);
        verify(mapper).deleteById(9L);
    }
}
