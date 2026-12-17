package org.flowengine.filemanager.domain.model.filemanager.value;

import lombok.Getter;
import lombok.Setter;

/**
 * 20261215-chenweihua：扫码上传会话里的一份已上传文件。
 *
 * <p>依赖：无。
 * 被依赖：{@code ScanUploadSession} 的文件列表、application 层的会话存储与返回 DTO。
 * 约束：fileHref 与统一上传入口同口径（带前导斜杠的相对访问路径），入库、预览、下载共用。</p>
 */
@Getter
@Setter
public class ScanUploadedFile {

    private String fileName;
    private long fileSize;
    private String fileHref;
    private long uploadedAt;

    public ScanUploadedFile() {
    }

    public ScanUploadedFile(String fileName, long fileSize, String fileHref, long uploadedAt) {
        this.fileName = fileName;
        this.fileSize = fileSize;
        this.fileHref = fileHref;
        this.uploadedAt = uploadedAt;
    }
}
