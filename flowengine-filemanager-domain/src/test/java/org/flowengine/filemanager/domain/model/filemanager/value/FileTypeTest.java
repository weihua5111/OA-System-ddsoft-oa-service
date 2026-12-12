package org.flowengine.filemanager.domain.model.filemanager.value;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FileType 值对象行为锁定测试（只锁现状）。
 */
@Tag("dev")
@Tag("local")
class FileTypeTest {

    @Test
    void 按扩展名识别_null与空归为OTHER() {
        assertEquals(FileType.OTHER, FileType.fromExtension(null));
        assertEquals(FileType.OTHER, FileType.fromExtension(""));
        assertEquals(FileType.OTHER, FileType.fromExtension("unknownext"));
    }

    @Test
    void 按扩展名识别_大小写不敏感与各类型代表() {
        assertEquals(FileType.WORD, FileType.fromExtension("doc"));
        assertEquals(FileType.WORD, FileType.fromExtension("DOCX"));
        assertEquals(FileType.EXCEL, FileType.fromExtension("xls"));
        assertEquals(FileType.EXCEL, FileType.fromExtension("csv")); // csv 归 Excel
        assertEquals(FileType.PPT, FileType.fromExtension("pptm"));
        assertEquals(FileType.PDF, FileType.fromExtension("PDF"));
        assertEquals(FileType.TEXT, FileType.fromExtension("md"));
        assertEquals(FileType.IMAGE, FileType.fromExtension("svg"));
        assertEquals(FileType.AUDIO, FileType.fromExtension("m4a"));
        assertEquals(FileType.VIDEO, FileType.fromExtension("webm"));
        assertEquals(FileType.ARCHIVE, FileType.fromExtension("7z"));
        assertEquals(FileType.CODE, FileType.fromExtension("json"));
        assertEquals(FileType.EXECUTABLE, FileType.fromExtension("msi"));
        assertEquals(FileType.FONT, FileType.fromExtension("woff2"));
    }

    @Test
    void 按扩展名识别_htm不在任何类型内_现状锁定() {
        // 现状quirk：CODE 扩展名清单含 html 不含 htm，但 getMimeType("htm") 又返回 text/html
        assertEquals(FileType.OTHER, FileType.fromExtension("htm"));
        assertEquals("text/html", FileType.getMimeType("htm"));
    }

    @Test
    void 按文件名识别_边界口径() {
        assertEquals(FileType.OTHER, FileType.fromFileName(null));
        assertEquals(FileType.OTHER, FileType.fromFileName(""));
        assertEquals(FileType.OTHER, FileType.fromFileName("noext"));
        assertEquals(FileType.OTHER, FileType.fromFileName("trailingdot."));
        assertEquals(FileType.OTHER, FileType.fromFileName(".gitignore")); // 隐藏文件名不识别
        assertEquals(FileType.WORD, FileType.fromFileName("a.b.docx")); // 取最后一个点
        assertEquals(FileType.PDF, FileType.fromFileName("报告.PDF"));
    }

    @Test
    void 分类判定_文档图片音视频压缩代码() {
        assertTrue(FileType.isDocument("docx"));
        assertTrue(FileType.isDocument("csv"));
        assertTrue(FileType.isDocument("txt"));
        assertFalse(FileType.isDocument("jpg"));
        assertFalse(FileType.isDocument(null));
        assertTrue(FileType.isImage("png"));
        assertFalse(FileType.isImage("mp4"));
        assertTrue(FileType.isAudio("mp3"));
        assertFalse(FileType.isAudio("mp4"));
        assertTrue(FileType.isVideo("mp4"));
        assertFalse(FileType.isVideo("mp3"));
        assertTrue(FileType.isArchive("zip"));
        assertFalse(FileType.isArchive("exe"));
        assertTrue(FileType.isCode("java"));
        assertFalse(FileType.isCode("doc"));
    }

    @Test
    void 可预览判定_口径() {
        assertTrue(FileType.isPreviewable("jpg"));
        assertTrue(FileType.isPreviewable("pdf"));
        assertTrue(FileType.isPreviewable("txt"));
        assertTrue(FileType.isPreviewable("docx"));
        assertTrue(FileType.isPreviewable("xlsx"));
        assertTrue(FileType.isPreviewable("pptx"));
        assertFalse(FileType.isPreviewable("mp3"));
        assertFalse(FileType.isPreviewable("mp4"));
        assertFalse(FileType.isPreviewable("zip"));
        assertFalse(FileType.isPreviewable("java"));
        assertFalse(FileType.isPreviewable("exe"));
        assertFalse(FileType.isPreviewable(null));
        assertFalse(FileType.isPreviewable("unknownext"));
    }

    @Test
    void 可编辑判定_pdf可预览但不可编辑() {
        assertTrue(FileType.isEditable("docx"));
        assertTrue(FileType.isEditable("xlsx"));
        assertTrue(FileType.isEditable("pptx"));
        assertTrue(FileType.isEditable("txt"));
        assertTrue(FileType.isEditable("java"));
        // 现状口径：PDF 可预览但不在可编辑清单
        assertFalse(FileType.isEditable("pdf"));
        assertFalse(FileType.isEditable("jpg"));
        assertFalse(FileType.isEditable(null));
    }

    @Test
    void MIME映射_代表值与兜底() {
        assertEquals("application/octet-stream", FileType.getMimeType(null));
        assertEquals("application/octet-stream", FileType.getMimeType("unknownext"));
        assertEquals("image/jpeg", FileType.getMimeType("jpg"));
        assertEquals("image/jpeg", FileType.getMimeType("JPEG"));
        assertEquals("image/png", FileType.getMimeType("png"));
        assertEquals("image/svg+xml", FileType.getMimeType("svg"));
        assertEquals("application/pdf", FileType.getMimeType("pdf"));
        assertEquals("application/msword", FileType.getMimeType("doc"));
        assertEquals("application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                FileType.getMimeType("docx"));
        assertEquals("application/vnd.ms-excel", FileType.getMimeType("xls"));
        assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                FileType.getMimeType("xlsx"));
        assertEquals("application/vnd.ms-powerpoint", FileType.getMimeType("ppt"));
        assertEquals("application/vnd.openxmlformats-officedocument.presentationml.presentation",
                FileType.getMimeType("pptx"));
        assertEquals("text/plain", FileType.getMimeType("txt"));
        assertEquals("text/markdown", FileType.getMimeType("md"));
        assertEquals("application/json", FileType.getMimeType("json"));
        assertEquals("application/xml", FileType.getMimeType("xml"));
        assertEquals("text/html", FileType.getMimeType("html"));
        assertEquals("text/css", FileType.getMimeType("css"));
        assertEquals("application/javascript", FileType.getMimeType("js"));
        assertEquals("application/typescript", FileType.getMimeType("ts"));
        assertEquals("application/zip", FileType.getMimeType("zip"));
        assertEquals("application/x-rar-compressed", FileType.getMimeType("rar"));
        assertEquals("application/x-7z-compressed", FileType.getMimeType("7z"));
        assertEquals("application/x-tar", FileType.getMimeType("tar"));
        assertEquals("application/gzip", FileType.getMimeType("gz"));
        assertEquals("audio/mpeg", FileType.getMimeType("mp3"));
        assertEquals("video/mp4", FileType.getMimeType("mp4"));
        assertEquals("video/x-msvideo", FileType.getMimeType("avi"));
        assertEquals("video/quicktime", FileType.getMimeType("mov"));
        // 有类型但无 MIME 分支的扩展名走兜底
        assertEquals("application/octet-stream", FileType.getMimeType("flac"));
    }

    @Test
    void 扩展名清单_内容与引用现状() {
        assertArrayEquals(new String[]{"jpg", "jpeg", "png", "gif", "bmp", "webp", "svg", "ico"},
                FileType.getImageExtensions());
        assertArrayEquals(new String[]{"doc", "docx", "xls", "xlsx", "ppt", "pptx", "pdf", "txt", "md"},
                FileType.getDocumentExtensions());
        // 现状quirk：返回内部数组引用，调用方可改坏枚举内部状态（值对象并非真正不可变）
        assertSame(FileType.IMAGE.getExtensions(), FileType.getImageExtensions());
        assertEquals(0, FileType.OTHER.getExtensions().length);
    }

    @Test
    void 枚举编码与名称口径() {
        assertEquals("word", FileType.WORD.getCode());
        assertEquals("Word文档", FileType.WORD.getName());
        assertEquals("excel", FileType.EXCEL.getCode());
        assertEquals("exe", FileType.EXECUTABLE.getCode()); // 编码是 exe 不是 executable
        assertEquals("可执行文件", FileType.EXECUTABLE.getName());
        assertEquals("other", FileType.OTHER.getCode());
        assertEquals("其他文件", FileType.OTHER.getName());
        assertEquals(13, FileType.values().length);
    }
}