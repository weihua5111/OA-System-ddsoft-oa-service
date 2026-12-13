package org.flowengine.application.im.service;

import org.flowengine.im.application.dto.CloudSyncRequestDTO;
import org.flowengine.im.application.dto.CloudSyncResponseDTO;
import org.flowengine.im.application.dto.UserPublicKeyDTO;
import org.flowengine.im.domain.model.value.ImUserPublicKey;
import org.flowengine.im.domain.repository.ImUserPublicKeyRepository;
import org.flowengine.infrastructure.im.mapper.ImSyncRecordMapper;
import org.flowengine.infrastructure.im.po.ImSyncRecordPO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 20261212 R6-7：ImCloudSyncService 行为锁定测试（端口化前先写先绿）。
 *
 * <p>服务级口径（返回入参 DTO 原实例、空态 null、空入参不打库、sync 回显 lastMsgId、
 * 同步记录按 Long 解析委托）在端口化后保留于本类，只换 mock 目标
 * （ImUserPublicKeyMapper → ImUserPublicKeyRepository 端口）；
 * 公钥 upsert 的 PO 级口径（租户兜底、preInsert 缺省、enabled=null 保留原 isActive、
 * 逻辑删除复位）随逻辑下沉平移到 ImUserPublicKeyRepositoryImplTest，断言逐字不变。
 */
@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class ImCloudSyncServiceTest {

    @Mock
    private ImSyncRecordMapper syncRecordMapper;
    @Mock
    private org.flowengine.im.domain.repository.ImSyncRecordRepository syncRecordRepository;
    @Mock
    private ImUserPublicKeyRepository publicKeyRepository;

    private ImCloudSyncService service;

    @BeforeEach
    void setUp() {
        service = new ImCloudSyncService(syncRecordMapper, syncRecordRepository, publicKeyRepository);
    }

    private static UserPublicKeyDTO dto(String userId, String publicKey, Boolean enabled) {
        UserPublicKeyDTO dto = new UserPublicKeyDTO();
        dto.setUserId(userId);
        dto.setPublicKey(publicKey);
        dto.setEnabled(enabled);
        return dto;
    }

    // ---------- 服务级口径（端口化后保留，仅换 mock 目标） ----------

    @Test
    void savePublicKeyInsertPathReturnsSameDtoInstance() {
        UserPublicKeyDTO input = dto("u1", "pk", true);
        assertSame(input, service.savePublicKey(input));
        verify(publicKeyRepository).upsertPublicKey("u1", "pk", true);
    }

    @Test
    void savePublicKeyUpdatePathReturnsSameDtoInstance() {
        UserPublicKeyDTO input = dto("u1", "pk", true);
        assertSame(input, service.savePublicKey(input));
        verify(publicKeyRepository).upsertPublicKey("u1", "pk", true);
    }

    @Test
    void getPublicKeyAbsentReturnsNull() {
        when(publicKeyRepository.findByUserId("u1")).thenReturn(null);
        assertNull(service.getPublicKey("u1"));
    }

    @Test
    void getPublicKeyMapsFields() {
        when(publicKeyRepository.findByUserId("u1"))
            .thenReturn(new ImUserPublicKey("u1", "pk", true));
        UserPublicKeyDTO result = service.getPublicKey("u1");
        assertEquals("u1", result.getUserId());
        assertEquals("pk", result.getPublicKey());
        assertEquals(Boolean.TRUE, result.getEnabled());
    }

    @Test
    void getPublicKeysNullReturnsEmptyWithoutDb() {
        assertEquals(List.of(), service.getPublicKeys(null));
        verifyNoInteractions(publicKeyRepository);
    }

    @Test
    void getPublicKeysEmptyReturnsEmptyWithoutDb() {
        assertEquals(List.of(), service.getPublicKeys(List.of()));
        verifyNoInteractions(publicKeyRepository);
    }

    @Test
    void getPublicKeysMapsAll() {
        when(publicKeyRepository.findByUserIds(List.of("u1", "u2")))
            .thenReturn(List.of(new ImUserPublicKey("u1", "pk1", true),
                new ImUserPublicKey("u2", "pk2", false)));
        List<UserPublicKeyDTO> result = service.getPublicKeys(List.of("u1", "u2"));
        assertEquals(2, result.size());
        assertEquals("u1", result.get(0).getUserId());
        assertEquals("pk1", result.get(0).getPublicKey());
        assertEquals(Boolean.TRUE, result.get(0).getEnabled());
        assertEquals("u2", result.get(1).getUserId());
        assertEquals("pk2", result.get(1).getPublicKey());
        assertEquals(Boolean.FALSE, result.get(1).getEnabled());
    }

    @Test
    void syncReturnsSuccessEchoingLastMsgIdWithoutDb() {
        CloudSyncRequestDTO request = new CloudSyncRequestDTO();
        request.setUserId("u1");
        request.setDeviceId("d1");
        request.setSessionId("s1");
        request.setLastMsgId("m9");
        CloudSyncResponseDTO response = service.sync(request);
        assertTrue(response.success());
        assertEquals("m9", response.lastMsgId());
        assertEquals(0, response.uploadedCount());
        assertEquals(0, response.downloadedCount());
        verifyNoInteractions(syncRecordMapper, publicKeyRepository);
    }

    @Test
    void getSyncSessionsDelegatesWithParsedUserId() {
        List<ImSyncRecordPO> rows = List.of(new ImSyncRecordPO());
        when(syncRecordMapper.selectByUserId(123L)).thenReturn(rows);
        assertSame(rows, service.getSyncSessions("123"));
    }

    @Test
    void deleteSyncRecordDelegates() {
        service.deleteSyncRecord("123", "d1");
        // 第二十波 im9：删除侧改走端口，委托口径逐字不变（只换 mock 目标，同 R6-7 处理方式）
        verify(syncRecordRepository).deleteByUserIdAndDeviceId("123", "d1");
    }
}