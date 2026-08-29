package org.flowengine.filemanager.web.filemanager;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.dto.FeFileLibraryDTO;
import org.flowengine.filemanager.application.filemanager.dto.FeFileLibraryQueryDTO;
import org.flowengine.filemanager.application.filemanager.service.FeFileLibraryManagerService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 20260408-文件库管理 Controller
 * 提供文件库(文库)的CRUD REST API
 *
 * @author weihua
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/library-manager")
@Tag(name = "文件库管理", description = "文件库(文库)的增删改查接口")
public class FeFileLibraryManagerController {

    private final FeFileLibraryManagerService libraryManagerService;

    public FeFileLibraryManagerController(FeFileLibraryManagerService libraryManagerService) {
        this.libraryManagerService = libraryManagerService;
    }

    /**
     * 获取文库列表(分页)
     * GET /fe/file/library-manager/list
     */
    @GetMapping("/list")
    @Operation(summary = "获取文库列表", description = "分页获取当前用户的文库列表")
    public R<Map<String, Object>> getLibraryList(
            @Parameter(description = "查询条件") FeFileLibraryQueryDTO query) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            Map<String, Object> result = libraryManagerService.queryLibraryPage(query, userId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取文库列表失败", e);
            return R.fail("获取文库列表失败: " + e.getMessage());
        }
    }

    /**
     * 获取所有文库(不分页)
     * GET /fe/file/library-manager/all
     */
    @GetMapping("/all")
    @Operation(summary = "获取所有文库", description = "获取当前用户的所有文库(不分页)")
    public R<List<FeFileLibraryDTO>> getAllLibraries() {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            List<FeFileLibraryDTO> result = libraryManagerService.getAllLibraries(userId);
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取所有文库失败", e);
            return R.fail("获取所有文库失败: " + e.getMessage());
        }
    }

    /**
     * 获取文库详情
     * GET /fe/file/library-manager/{libraryId}
     */
    @GetMapping("/{libraryId}")
    @Operation(summary = "获取文库详情", description = "根据ID获取文库的详细信息")
    public R<FeFileLibraryDTO> getLibraryDetail(
            @Parameter(description = "文库ID", required = true) @PathVariable Long libraryId) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            FeFileLibraryDTO library = libraryManagerService.getLibraryById(libraryId, userId);
            if (library == null) {
                return R.fail("文库不存在");
            }
            return R.ok(library);
        } catch (Exception e) {
            log.error("获取文库详情失败, libraryId={}", libraryId, e);
            return R.fail("获取文库详情失败: " + e.getMessage());
        }
    }

    /**
     * 创建文库
     * POST /fe/file/library-manager
     */
    @PostMapping
    @Operation(summary = "创建文库", description = "创建一个新的文库")
    public R<Long> createLibrary(
            @Parameter(description = "文库信息") @Valid @RequestBody FeFileLibraryDTO dto) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            String userName = LoginHelper.getUsername();
            Long libraryId = libraryManagerService.createLibrary(dto, userId, userName);
            log.info("创建文库成功: id={}, name={}, userId={}", libraryId, dto.getLibraryName(), userId);
            return R.ok(libraryId);
        } catch (Exception e) {
            log.error("创建文库失败: {}", dto, e);
            return R.fail("创建文库失败: " + e.getMessage());
        }
    }

    /**
     * 更新文库
     * PUT /fe/file/library-manager/{libraryId}
     */
    @PutMapping("/{libraryId}")
    @Operation(summary = "更新文库", description = "更新指定文库的信息")
    public R<Boolean> updateLibrary(
            @Parameter(description = "文库ID", required = true) @PathVariable Long libraryId,
            @Parameter(description = "文库信息") @Valid @RequestBody FeFileLibraryDTO dto) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            libraryManagerService.updateLibrary(libraryId, dto, userId);
            log.info("更新文库成功: id={}, userId={}", libraryId, userId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("更新文库失败: id={}, {}", libraryId, dto, e);
            return R.fail("更新文库失败: " + e.getMessage());
        }
    }

    /**
     * 删除文库
     * DELETE /fe/file/library-manager/{libraryId}
     */
    @DeleteMapping("/{libraryId}")
    @Operation(summary = "删除文库", description = "删除指定的文库(软删除)")
    public R<Boolean> deleteLibrary(
            @Parameter(description = "文库ID", required = true) @PathVariable Long libraryId) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            libraryManagerService.deleteLibrary(libraryId, userId);
            log.info("删除文库成功: id={}, userId={}", libraryId, userId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("删除文库失败: id={}", libraryId, e);
            return R.fail("删除文库失败: " + e.getMessage());
        }
    }
}
