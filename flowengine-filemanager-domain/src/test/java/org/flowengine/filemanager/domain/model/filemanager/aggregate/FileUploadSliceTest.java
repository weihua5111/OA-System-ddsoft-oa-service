package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FileUploadSlice 聚合行为锁定测试（只锁现状）。
 */
@Tag("dev")
@Tag("local")
class FileUploadSliceTest {

    @Test
    void 上传完成判定_双非null且已传大于等于总数() {
        FileUploadSlice s = new FileUploadSlice();
        assertFalse(s.isUploadComplete()); // 双 null
        s.setChunkUploaded(3);
        assertFalse(s.isUploadComplete()); // total null
        s.setChunkUploaded(null);
        s.setChunkTotal(3);
        assertFalse(s.isUploadComplete()); // uploaded null
        s.setChunkUploaded(2);
        assertFalse(s.isUploadComplete());
        s.setChunkUploaded(3);
        assertTrue(s.isUploadComplete());
        // 现状：>= 口径，超传也算完成
        s.setChunkUploaded(4);
        assertTrue(s.isUploadComplete());
        // 0/0 也算完成
        s.setChunkUploaded(0);
        s.setChunkTotal(0);
        assertTrue(s.isUploadComplete());
    }

    @Test
    void 过期判定_null永不过期() {
        FileUploadSlice s = new FileUploadSlice();
        assertFalse(s.isExpired());
        s.setExpireTime(LocalDateTime.now().minusSeconds(1));
        assertTrue(s.isExpired());
        s.setExpireTime(LocalDateTime.now().plusHours(1));
        assertFalse(s.isExpired());
    }

    @Test
    void builder与setter_字段往返() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        FileUploadSlice s = FileUploadSlice.builder()
                .id(1L).uploadId("up1").fileName("a.zip").fileSize(100L)
                .fileSuffix("zip").fileType("file").sliceIndex(2).sliceSize(50L)
                .slicePath("/tmp/2").sliceHash("h").chunkTotal(4).chunkUploaded(2)
                .status(FileUploadSlice.STATUS_UPLOADING).createBy("u1")
                .createTime(t).expireTime(t.plusDays(1))
                .build();
        assertEquals(1L, s.getId());
        assertEquals("up1", s.getUploadId());
        assertEquals("a.zip", s.getFileName());
        assertEquals(100L, s.getFileSize());
        assertEquals("zip", s.getFileSuffix());
        assertEquals("file", s.getFileType());
        assertEquals(2, s.getSliceIndex());
        assertEquals(50L, s.getSliceSize());
        assertEquals("/tmp/2", s.getSlicePath());
        assertEquals("h", s.getSliceHash());
        assertEquals(4, s.getChunkTotal());
        assertEquals(2, s.getChunkUploaded());
        assertEquals("uploading", s.getStatus());
        assertEquals("u1", s.getCreateBy());
        assertEquals(t, s.getCreateTime());
        assertEquals(t.plusDays(1), s.getExpireTime());
        s.setStatus(FileUploadSlice.STATUS_MERGED);
        assertEquals("merged", s.getStatus());
    }

    @Test
    void equals与hashCode_Lombok全字段口径() {
        FileUploadSlice a = FileUploadSlice.builder().id(1L).uploadId("u").build();
        FileUploadSlice b = FileUploadSlice.builder().id(1L).uploadId("u").build();
        FileUploadSlice c = FileUploadSlice.builder().id(1L).uploadId("v").build();
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, c);
        assertNotEquals(a, null);
        assertTrue(a.toString().contains("uploadId=u"));
    }

    @Test
    void 状态常量口径() {
        assertEquals("uploading", FileUploadSlice.STATUS_UPLOADING);
        assertEquals("merged", FileUploadSlice.STATUS_MERGED);
        assertEquals("failed", FileUploadSlice.STATUS_FAILED);
    }
}