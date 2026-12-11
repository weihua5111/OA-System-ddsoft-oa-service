package org.flowengine.infrastructure.im.repository;

import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.im.domain.model.value.ImUserPublicKey;
import org.flowengine.infrastructure.im.mapper.ImUserPublicKeyMapper;
import org.flowengine.infrastructure.im.po.ImUserPublicKeyPO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261212 R6-7：ImUserPublicKeyRepositoryImpl 适配器测试。
 *
 * <p>前四个 upsert 用例自 ImCloudSyncServiceTest 的 PO 级行为锁定原样平移
 * （逻辑下沉到适配器，断言逐字不变，仅调用点由 service.savePublicKey(dto)
 * 换成 adapter.upsertPublicKey(userId, publicKey, enabled)）：
 * 租户兜底、preInsert 缺省、enabled=null 保留原 isActive、逻辑删除复位。
 * 读路径补 null 透传与字段映射锁定。</p>
 */
@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class ImUserPublicKeyRepositoryImplTest {

    @Mock
    private ImUserPublicKeyMapper userPublicKeyMapper;

    private ImUserPublicKeyRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        repository = new ImUserPublicKeyRepositoryImpl(userPublicKeyMapper);
    }

    private static ImUserPublicKeyPO po(String userId, String publicKey, Boolean isActive) {
        ImUserPublicKeyPO po = new ImUserPublicKeyPO();
        po.setUserId(userId);
        po.setPublicKey(publicKey);
        po.setIsActive(isActive);
        return po;
    }

    // ---------- 自 ImCloudSyncServiceTest 平移的 PO 级 upsert 口径（断言逐字不变） ----------

    @Test
    void insertFillsTenantAndPreInsertDefaults() {
        try (MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            tenant.when(TenantHelper::getTenantIdOrDefault).thenReturn("000000");
            when(userPublicKeyMapper.selectOne(any())).thenReturn(null);
            repository.upsertPublicKey("u1", "pk", null);
            ArgumentCaptor<ImUserPublicKeyPO> captor = ArgumentCaptor.forClass(ImUserPublicKeyPO.class);
            verify(userPublicKeyMapper).insert(captor.capture());
            verify(userPublicKeyMapper, never()).updateById(any(ImUserPublicKeyPO.class));
            ImUserPublicKeyPO inserted = captor.getValue();
            assertEquals("u1", inserted.getUserId());
            assertEquals("pk", inserted.getPublicKey());
            assertEquals("000000", inserted.getTenantId());
            // preInsert 缺省：enabled=null 时 isActive 兜底 true、status 兜底 1、isDeleted 兜底 0
            assertEquals(Boolean.TRUE, inserted.getIsActive());
            assertEquals(Integer.valueOf(1), inserted.getStatus());
            assertEquals(Integer.valueOf(0), inserted.getIsDeleted());
            assertNotNull(inserted.getCreateTime());
            assertNotNull(inserted.getUpdateTime());
        }
    }

    @Test
    void insertKeepsExplicitEnabledFalse() {
        try (MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            tenant.when(TenantHelper::getTenantIdOrDefault).thenReturn("000000");
            when(userPublicKeyMapper.selectOne(any())).thenReturn(null);
            repository.upsertPublicKey("u1", "pk", false);
            ArgumentCaptor<ImUserPublicKeyPO> captor = ArgumentCaptor.forClass(ImUserPublicKeyPO.class);
            verify(userPublicKeyMapper).insert(captor.capture());
            assertEquals(Boolean.FALSE, captor.getValue().getIsActive());
        }
    }

    @Test
    void updatePreservesIsActiveWhenEnabledNull() {
        try (MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            tenant.when(TenantHelper::getTenantIdOrDefault).thenReturn("000000");
            ImUserPublicKeyPO existing = po("u1", "old", true);
            existing.setIsDeleted(1);
            when(userPublicKeyMapper.selectOne(any())).thenReturn(existing);
            repository.upsertPublicKey("u1", "pk", null);
            ArgumentCaptor<ImUserPublicKeyPO> captor = ArgumentCaptor.forClass(ImUserPublicKeyPO.class);
            verify(userPublicKeyMapper).updateById(captor.capture());
            verify(userPublicKeyMapper, never()).insert(any(ImUserPublicKeyPO.class));
            ImUserPublicKeyPO updated = captor.getValue();
            assertEquals("pk", updated.getPublicKey());
            assertEquals(Boolean.TRUE, updated.getIsActive());
            assertEquals(Integer.valueOf(0), updated.getIsDeleted());
            assertNotNull(updated.getUpdateTime());
        }
    }

    @Test
    void updateAppliesEnabledFalse() {
        try (MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            tenant.when(TenantHelper::getTenantIdOrDefault).thenReturn("000000");
            when(userPublicKeyMapper.selectOne(any())).thenReturn(po("u1", "old", true));
            repository.upsertPublicKey("u1", "pk", false);
            ArgumentCaptor<ImUserPublicKeyPO> captor = ArgumentCaptor.forClass(ImUserPublicKeyPO.class);
            verify(userPublicKeyMapper).updateById(captor.capture());
            assertEquals(Boolean.FALSE, captor.getValue().getIsActive());
            assertFalse(captor.getValue().getIsActive());
        }
    }

    // ---------- 读路径：null 透传与字段映射 ----------

    @Test
    void findByUserIdAbsentReturnsNull() {
        try (MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            tenant.when(TenantHelper::getTenantIdOrDefault).thenReturn("000000");
            when(userPublicKeyMapper.selectOne(any())).thenReturn(null);
            assertNull(repository.findByUserId("u1"));
        }
    }

    @Test
    void findByUserIdMapsFields() {
        try (MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            tenant.when(TenantHelper::getTenantIdOrDefault).thenReturn("000000");
            when(userPublicKeyMapper.selectOne(any())).thenReturn(po("u1", "pk", true));
            ImUserPublicKey key = repository.findByUserId("u1");
            assertEquals("u1", key.userId());
            assertEquals("pk", key.publicKey());
            assertEquals(Boolean.TRUE, key.isActive());
        }
    }

    @Test
    void findByUserIdsMapsAll() {
        try (MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            tenant.when(TenantHelper::getTenantIdOrDefault).thenReturn("000000");
            when(userPublicKeyMapper.selectList(any()))
                .thenReturn(List.of(po("u1", "pk1", true), po("u2", "pk2", false)));
            List<ImUserPublicKey> keys = repository.findByUserIds(List.of("u1", "u2"));
            assertEquals(2, keys.size());
            assertEquals("u1", keys.get(0).userId());
            assertEquals("pk1", keys.get(0).publicKey());
            assertEquals(Boolean.TRUE, keys.get(0).isActive());
            assertEquals("u2", keys.get(1).userId());
            assertEquals("pk2", keys.get(1).publicKey());
            assertEquals(Boolean.FALSE, keys.get(1).isActive());
        }
    }
}