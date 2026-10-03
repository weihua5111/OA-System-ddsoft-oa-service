package org.flowengine.filemanager.web.filemanager;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.filemanager.application.filemanager.dto.FePdfCoverDTO;
import org.flowengine.filemanager.application.filemanager.dto.FePdfCoverResultDTO;
import org.flowengine.filemanager.application.filemanager.service.FePdfCoverService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import org.springframework.validation.annotation.Validated;

/**
 * 20260408-文件封面 Controller
 * 提供PDF封面生成接口
 *
 * @author weihua
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/cover")
@Tag(name = "文件封面", description = "PDF封面生成接口")
public class FeFileCoverController {

    private final FePdfCoverService pdfCoverService;

    public FeFileCoverController(FePdfCoverService pdfCoverService) {
        this.pdfCoverService = pdfCoverService;
    }

    /**
     * 生成单个PDF封面
     * POST /fe/file/cover/generate
     */
    @PostMapping("/generate")
    @Operation(summary = "生成单个PDF封面", description = "根据文件ID生成PDF文件的封面缩略图")
    public R<FePdfCoverResultDTO> generateCover(
            @Parameter(description = "文件ID") @RequestParam Long fileId,
            @Parameter(description = "封面宽度") @RequestParam(required = false) Integer coverWidth,
            @Parameter(description = "封面高度") @RequestParam(required = false) Integer coverHeight,
            @Parameter(description = "封面质量(0.1-1.0)") @RequestParam(required = false) Float quality,
            @Parameter(description = "DPI分辨率") @RequestParam(required = false) Integer dpi) {
        try {
            FePdfCoverResultDTO result = pdfCoverService.generateCover(fileId, coverWidth, coverHeight, quality, dpi);
            if (result.getSuccess()) {
                return R.ok(result);
            } else {
                return R.fail(result.getErrorMessage());
            }
        } catch (Exception e) {
            log.error("生成PDF封面失败: fileId={}", fileId, e);
            return R.fail("生成封面失败: " + e.getMessage());
        }
    }

    /**
     * 批量生成PDF封面
     * POST /fe/file/cover/batch-generate
     */
    @PostMapping("/batch-generate")
    @Operation(summary = "批量生成PDF封面", description = "根据文件ID列表批量生成PDF文件的封面缩略图")
    public R<List<FePdfCoverResultDTO>> batchGenerateCovers(
            @Parameter(description = "封面生成请求") @Validated @RequestBody FePdfCoverDTO dto) {
        try {
            if (dto.getFileIds() == null || dto.getFileIds().isEmpty()) {
                return R.fail("文件ID列表不能为空");
            }

            List<FePdfCoverResultDTO> results = pdfCoverService.batchGenerateCovers(
                    dto.getFileIds(),
                    dto.getCoverWidth(),
                    dto.getCoverHeight(),
                    dto.getQuality(),
                    dto.getDpi()
            );

            long successCount = results.stream().filter(FePdfCoverResultDTO::getSuccess).count();
            long failCount = results.size() - successCount;

            log.info("批量生成PDF封面完成: total={}, success={}, fail={}",
                    results.size(), successCount, failCount);

            return R.ok(results);
        } catch (Exception e) {
            log.error("批量生成PDF封面失败", e);
            return R.fail("批量生成封面失败: " + e.getMessage());
        }
    }
}
