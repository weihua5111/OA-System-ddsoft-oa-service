package org.flowengine.pm.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.file.FileReferenceMarker;
import org.flowengine.pm.domain.model.entity.PmAttachment;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.pm.domain.repository.PmAttachmentRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 附件磁盘化契约测试（20261130-chenweihua）：
 * ①登记以 fileHref 为真源，归一落库（去前导斜杠）、清空历史 ossId、登记后把临时文件转正；
 * ②空 fileHref / 跨模块 fileHref（非 oaproject）一律拒绝且不落库；
 * ③下载前置校验：可见项目放行、历史无文件数据拒绝。
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PmAttachmentApplicationServiceTest extends PmApplicationTestSupport {

    private static final Long ATTACH_ID = 900L;
    private static final String VALID_HREF = "oaproject/2026-11/uuidfile.pdf";

    @Mock
    private PmAttachmentRepository attachmentRepository;
    @Mock
    private ObjectProvider<FileReferenceMarker> fileReferenceMarker;
    @Mock
    private FileReferenceMarker markerBean;

    @InjectMocks
    private PmAttachmentApplicationService service;

    private PmAttachment cmd(String fileHref) {
        PmAttachment a = new PmAttachment();
        a.setTargetType("project");
        a.setTargetId(PROJECT_ID);
        a.setFileHref(fileHref);
        a.setFileName("需求说明书.pdf");
        a.setFileSize(2048L);
        return a;
    }

    @Test
    void insert_normalizes_oaproject_href_clears_ossId_and_marks_referenced() {
        PmProject project = new PmProject();
        project.setId(PROJECT_ID);
        when(permission.requireProject(PROJECT_ID)).thenReturn(project);
        when(fileReferenceMarker.getIfAvailable()).thenReturn(markerBean);

        PmAttachment entity = cmd("/oaproject/2026-11/uuidfile.pdf"); // 前端带前导斜杠
        entity.setOssId(999L); // 历史链路残留，登记后应清空

        service.insert(entity);

        ArgumentCaptor<PmAttachment> captor = ArgumentCaptor.forClass(PmAttachment.class);
        verify(attachmentRepository).insert(captor.capture());
        PmAttachment saved = captor.getValue();
        assertEquals(VALID_HREF, saved.getFileHref(), "前导斜杠应被归一掉");
        assertEquals(PROJECT_ID, saved.getProjectId());
        assertNull(saved.getOssId(), "磁盘化后不再写 OSS 主键");
        verify(markerBean).markReferenced(eq(VALID_HREF));
    }

    @Test
    void insert_blank_href_rejected_and_not_persisted() {
        PmProject project = new PmProject();
        project.setId(PROJECT_ID);
        when(permission.requireProject(PROJECT_ID)).thenReturn(project);

        assertThrows(ServiceException.class, () -> service.insert(cmd("   ")));
        verify(attachmentRepository, never()).insert(any());
    }

    @Test
    void insert_cross_module_href_rejected() {
        PmProject project = new PmProject();
        project.setId(PROJECT_ID);
        when(permission.requireProject(PROJECT_ID)).thenReturn(project);

        // 非 oaproject 模块（即便在白名单内）也不允许挂到 PM 附件
        assertThrows(ServiceException.class, () -> service.insert(cmd("workflow/2026-11/x.pdf")));
        verify(attachmentRepository, never()).insert(any());
    }

    @Test
    void requireReadable_returns_attachment_after_view_check() {
        PmAttachment stored = cmd(VALID_HREF);
        stored.setId(ATTACH_ID);
        stored.setProjectId(PROJECT_ID);
        stored.setDelFlag("0");
        when(attachmentRepository.selectById(ATTACH_ID)).thenReturn(stored);

        PmAttachment result = service.requireReadable(ATTACH_ID);

        assertSame(stored, result);
        verify(permission).requireView(PROJECT_ID);
    }

    @Test
    void requireReadable_rejects_legacy_without_fileHref() {
        PmAttachment legacy = new PmAttachment();
        legacy.setId(ATTACH_ID);
        legacy.setProjectId(PROJECT_ID);
        legacy.setDelFlag("0");
        legacy.setOssId(123L); // 老数据只有 ossId，无磁盘文件
        when(attachmentRepository.selectById(ATTACH_ID)).thenReturn(legacy);

        assertThrows(ServiceException.class, () -> service.requireReadable(ATTACH_ID));
        verify(permission, never()).requireView(anyLong());
    }
}
