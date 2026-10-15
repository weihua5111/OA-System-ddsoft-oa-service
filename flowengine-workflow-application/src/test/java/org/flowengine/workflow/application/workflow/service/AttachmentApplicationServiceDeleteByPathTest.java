package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.domain.gateway.OssUploadGateway;
import org.flowengine.workflow.domain.model.attachment.Attachment;
import org.flowengine.workflow.domain.repository.AttachmentRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Tag("dev")
@ExtendWith(MockitoExtension.class)
@DisplayName("AttachmentApplicationService 按路径删除安全边界")
class AttachmentApplicationServiceDeleteByPathTest {

    @Mock
    private AttachmentRepository attachmentRepository;

    @Mock
    private OssUploadGateway ossUploadGateway;

    @InjectMocks
    private AttachmentApplicationService service;

    @Test
    @DisplayName("附件记录不存在时不删除 OSS 对象")
    void should_not_delete_object_without_attachment_record() {
        String fileUrl = "http://localhost:8080/files/workflow/attachment/inst-1/file.pdf";
        when(attachmentRepository.findByFileUrl(fileUrl)).thenReturn(Optional.empty());

        assertThat(service.deleteAttachmentByPath(fileUrl)).isFalse();
        verify(ossUploadGateway, never()).delete(anyString());
    }

    @Test
    @DisplayName("非流程附件目录不能通过路径接口删除")
    void should_reject_object_outside_workflow_attachment_namespace() {
        String fileUrl = "http://localhost:8080/files/public/file.pdf";

        // 前缀白名单在查库之前生效：非 workflow/attachment/ 的 key 一律拒绝，
        // 故此处不应 stub 仓储（stub 了也不会被调用，Mockito 严格模式会判为多余）。
        assertThat(service.deleteAttachmentByPath(fileUrl)).isFalse();
        verify(attachmentRepository, never()).findByFileUrl(anyString());
        verify(ossUploadGateway, never()).delete(anyString());
    }

    @Test
    @DisplayName("从 files URL 提取完整 key 并删除登记对象")
    void should_delete_registered_workflow_attachment_key() {
        String fileUrl = "http://localhost:8080/files/workflow/attachment/inst-1/file.pdf";
        when(attachmentRepository.findByFileUrl(fileUrl)).thenReturn(Optional.of(
                attachment("file-1", fileUrl)));
        when(ossUploadGateway.delete("workflow/attachment/inst-1/file.pdf")).thenReturn(true);
        when(attachmentRepository.delete("file-1")).thenReturn(true);

        assertThat(service.deleteAttachmentByPath(fileUrl)).isTrue();
        verify(ossUploadGateway).delete("workflow/attachment/inst-1/file.pdf");
        verify(attachmentRepository).delete("file-1");
    }

    private static Attachment attachment(String fileId, String fileUrl) {
        return Attachment.builder()
                .fileId(fileId)
                .fileUrl(fileUrl)
                .build();
    }
}
