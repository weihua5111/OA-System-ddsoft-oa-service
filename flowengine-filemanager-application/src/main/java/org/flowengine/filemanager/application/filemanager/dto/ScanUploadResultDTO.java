package org.flowengine.filemanager.application.filemanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 20261215-chenweihua：手机端凭令牌上传的返回体。
 */
@Data
@AllArgsConstructor
@Schema(description = "扫码上传结果")
public class ScanUploadResultDTO {

    @Schema(description = "原始文件名")
    private String fileName;

    @Schema(description = "文件大小（字节）")
    private long fileSize;

    @Schema(description = "文件相对访问路径")
    private String fileHref;

    @Schema(description = "剩余可上传数量")
    private int remaining;
}
