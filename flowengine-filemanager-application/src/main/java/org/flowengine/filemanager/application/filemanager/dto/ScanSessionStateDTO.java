package org.flowengine.filemanager.application.filemanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import org.flowengine.filemanager.domain.model.filemanager.value.ScanUploadedFile;

import java.util.List;

/**
 * 20261215-chenweihua：扫码上传会话的轮询返回体。
 */
@Data
@AllArgsConstructor
@Schema(description = "扫码上传会话状态")
public class ScanSessionStateDTO {

    @Schema(description = "WAITING / DONE / EXPIRED / CLOSED")
    private String status;

    @Schema(description = "已上传文件")
    private List<ScanUploadedFile> files;

    @Schema(description = "剩余可上传数量")
    private int remaining;
}
