package org.flowengine.filemanager.application.filemanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 20260408-PDF封面生成结果 DTO
 *
 * @author weihua
 */
@Schema(description = "PDF封面生成结果")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FePdfCoverResultDTO {

    @Schema(description = "文件ID")
    private Long fileId;

    @Schema(description = "文件名")
    private String fileName;

    @Schema(description = "封面URL")
    private String coverUrl;

    @Schema(description = "封面路径")
    private String coverPath;

    @Schema(description = "是否成功")
    private Boolean success;

    @Schema(description = "失败原因")
    private String errorMessage;

    public static FePdfCoverResultDTO success(Long fileId, String fileName, String coverUrl, String coverPath) {
        return FePdfCoverResultDTO.builder()
                .fileId(fileId)
                .fileName(fileName)
                .coverUrl(coverUrl)
                .coverPath(coverPath)
                .success(true)
                .build();
    }

    public static FePdfCoverResultDTO failure(Long fileId, String fileName, String errorMessage) {
        return FePdfCoverResultDTO.builder()
                .fileId(fileId)
                .fileName(fileName)
                .success(false)
                .errorMessage(errorMessage)
                .build();
    }
}
