package org.flowengine.filemanager.web.filemanager;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.filemanager.application.filemanager.dto.FePdfCoverDTO;
import org.flowengine.filemanager.application.filemanager.dto.FePdfCoverResultDTO;
import org.flowengine.filemanager.application.filemanager.service.FeFileCoverService;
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
    /** 20261114-chenweihua：PDF/图片/Office 统一的封面生成服务 */
    private final FeFileCoverService fileCoverService;

    public FeFileCoverController(FePdfCoverService pdfCoverService,
                                 FeFileCoverService fileCoverService) {
        this.pdfCoverService = pdfCoverService;
        this.fileCoverService = fileCoverService;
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

    /**
     * 20261114-chenweihua：存量文件封面补生成（一次性批量任务）。
     *
     * <p>异步扫描所有文档记录并生成首屏封面，接口立即返回；
     * 生成进度看日志（「存量封面补生成完成」）。重复触发是幂等的，会覆盖已有封面。</p>
     */
    @PostMapping("/backfill")
    @Operation(summary = "存量封面补生成", description = "异步为已有文档批量生成首屏封面")
    public R<String> backfillCovers() {
        try {
            fileCoverService.backfillCoversAsync();
            return R.ok("补生成任务已启动，进度请看后台日志");
        } catch (Exception e) {
            log.error("启动存量封面补生成失败", e);
            return R.fail("启动补生成失败: " + e.getMessage());
        }
    }
}
