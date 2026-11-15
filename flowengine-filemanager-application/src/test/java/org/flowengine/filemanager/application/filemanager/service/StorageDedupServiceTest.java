package org.flowengine.filemanager.application.filemanager.service;

import org.flowengine.filemanager.domain.model.filemanager.repository.FileStorageObjectRepository;
import org.flowengine.filemanager.domain.service.filemanager.FileStorage;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261115-chenweihua：P1-08 物理去重引用计数逻辑回归。
 * 哈希经 fileStorage.open 提供字节流；台账经 mock 仓储验证增/减/删时机。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class StorageDedupServiceTest {

    @Mock
    private FileStorageObjectRepository objectRepository;

    @Mock
    private FileStorage fileStorage;

    @InjectMocks
    private StorageDedupService dedupService;

    private void stubContent(String text) {
        when(fileStorage.open(anyString()))
                .thenAnswer(inv -> new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void registerOrReuse_newContent_registersAndKeepsPath() {
        stubContent("hello-dedup");
        when(objectRepository.findPathByHash(anyString())).thenReturn(null);
        when(objectRepository.register(anyString(), eq("/data/new.bin"), anyLong(), any())).thenReturn(1L);

        String result = dedupService.registerOrReuse("/data/new.bin", 11L, "bin");

        assertEquals("/data/new.bin", result);
        verify(objectRepository).register(anyString(), eq("/data/new.bin"), eq(11L), eq("bin"));
        verify(fileStorage, never()).delete(anyString());
    }

    @Test
    void registerOrReuse_existingContent_reusesAndDeletesNew() {
        stubContent("hello-dedup");
        when(objectRepository.findPathByHash(anyString())).thenReturn("/data/shared.bin");
        when(objectRepository.findIdByPath("/data/shared.bin")).thenReturn(7L);

        String result = dedupService.registerOrReuse("/data/new.bin", 11L, "bin");

        assertEquals("/data/shared.bin", result);
        verify(objectRepository).incrementRef(7L);
        verify(fileStorage).delete("/data/new.bin");
        verify(objectRepository, never()).register(anyString(), anyString(), anyLong(), any());
    }

    @Test
    void release_refCountToZero_signalsDelete() {
        when(objectRepository.findIdByPath("/data/shared.bin")).thenReturn(7L);
        when(objectRepository.decrementRef(7L)).thenReturn(0L);

        assertTrue(dedupService.release("/data/shared.bin"));
        verify(objectRepository).deleteObject(7L);
    }

    @Test
    void release_stillReferenced_keepsPhysical() {
        when(objectRepository.findIdByPath("/data/shared.bin")).thenReturn(7L);
        when(objectRepository.decrementRef(7L)).thenReturn(2L);

        assertFalse(dedupService.release("/data/shared.bin"));
        verify(objectRepository, never()).deleteObject(anyLong());
    }

    @Test
    void release_legacyWithoutLedger_signalsDelete() {
        when(objectRepository.findIdByPath("/data/legacy.bin")).thenReturn(null);

        assertTrue(dedupService.release("/data/legacy.bin"));
        verify(objectRepository, never()).decrementRef(anyLong());
    }

    @Test
    void release_emptyPath_noop() {
        assertFalse(dedupService.release(""));
        assertFalse(dedupService.release(null));
    }
}