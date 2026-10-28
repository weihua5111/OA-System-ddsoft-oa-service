package org.flowengine.filemanager.web.office;

import cn.hutool.core.util.StrUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.dto.office.OfficeEditorConfigDTO;
import org.flowengine.filemanager.application.filemanager.dto.office.OfficeEditorOpenDTO;
import org.flowengine.filemanager.application.filemanager.dto.office.OfficeEditorResponseDTO;
import org.flowengine.filemanager.application.filemanager.service.FeFileAuthShareService;
import org.flowengine.filemanager.application.filemanager.service.office.OfficeDocumentFileService;
import org.flowengine.filemanager.application.filemanager.service.office.OnlyOfficeConfigBuilder;
import org.flowengine.filemanager.application.filemanager.service.office.OnlyOfficeEngineService;
import org.flowengine.filemanager.application.filemanager.service.office.OnlyOfficeService;
import org.flowengine.filemanager.config.OnlyOfficeProperties;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 20260405-Office 在线编辑控制器
 * 提供 Office 文件在线编辑功能
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/office")
@Tag(name = "Office在线编辑", description = "Office文件在线编辑接口")
public class OfficeEditorController {

    private final OnlyOfficeConfigBuilder configBuilder;
    private final OnlyOfficeService onlyOfficeService;
    private final OnlyOfficeProperties properties;
    /**
     * 20261025-chenweihua：改用文件元数据仓储（fe_file_manager），不再用 FileRecordRepository。
     *
     * <p><b>为什么换</b>：FileRecordRepository 落到的是 fe_file_record（<b>操作日志表</b>），
     * 拿文件 ID 去查它等于查错表 —— 轻则 404 打不开文档，
     * 重则恰好命中一条同 ID 的日志记录，取到错的文件名与路径，
     * 后续回源落盘就会写到错的文件上。</p>
     */
    private final FileManagerRepository fileManagerRepository;
    /** 20261025-chenweihua：编辑权限判定下沉到应用层，Controller 不再自己写规则。 */
    private final FeFileAuthShareService authShareService;
    /** 20261025-chenweihua：物理路径解析，编辑器配置与回调落盘共用同一份口径。 */
    private final OfficeDocumentFileService documentFileService;
    /**
     * 20261025-chenweihua：引擎可用性探测。
     *
     * <p>前端要实现「启用 OnlyOffice 就全局接管、没启用就走原来的预览链」，
     * 就必须先知道引擎当前能不能用、哪些扩展名归它管。</p>
     */
    private final OnlyOfficeEngineService engineService;

    public OfficeEditorController(OnlyOfficeConfigBuilder configBuilder,
                             OnlyOfficeService onlyOfficeService,
                             OnlyOfficeProperties properties,
                             FileManagerRepository fileManagerRepository,
                             FeFileAuthShareService authShareService,
                             OfficeDocumentFileService documentFileService,
                             OnlyOfficeEngineService engineService) {
        this.configBuilder = configBuilder;
        this.onlyOfficeService = onlyOfficeService;
        this.properties = properties;
        this.fileManagerRepository = fileManagerRepository;
        this.authShareService = authShareService;
        this.documentFileService = documentFileService;
        this.engineService = engineService;
    }

    /**
     * 20261025-chenweihua-新增：查询 OnlyOffice 引擎状态。
     *
     * <p><b>为什么不复用已有的 /supported-types</b>：那个接口只返回扩展名清单，
     * 不回答「现在能不能用」。前端若只看扩展名就往 OnlyOffice 送，
     * 遇到 DS 没起来的情况，用户看到的是编辑器转圈半天后报错，
     * 而不是立刻回退到原来的预览链。</p>
     *
     * <p>返回内容：
     * <ul>
     *   <li>{@code enabled} —— 配置上是否启用（flowengine.onlyoffice.enabled）；</li>
     *   <li>{@code available} —— DS 此刻是否健康（带缓存的探活结果）；</li>
     *   <li>{@code editableTypes} / {@code viewableTypes} —— 归 OnlyOffice 管的扩展名，
     *       取自后端配置，前端不另写一份清单；</li>
     *   <li>{@code message} —— 不可用时的原因，便于排查「为什么没走 OnlyOffice」。</li>
     * </ul>
     *
     * @param refresh true 时忽略缓存，真正去打一次 DS 健康检查。
     *        <p>【为什么需要】前端手上这份结论可能是几十秒前的。
     *        如果 DS 恰好在这期间被修好，前端会拿着旧的「不可用」继续把用户挡在
     *        原预览链上 —— 用户明明已经能用了却看不到。
     *        用户正要打开文件的那一刻，是最该确认真实状态的时机。</p>
     */
    @GetMapping("/engine-status")
    @Operation(summary = "查询OnlyOffice引擎状态", description = "返回OnlyOffice是否启用、当前是否可用、支持的文件类型")
    public R<Map<String, Object>> getEngineStatus(
            @Parameter(description = "是否忽略缓存重新探活") @RequestParam(required = false, defaultValue = "false") boolean refresh) {
        return R.ok(engineService.getEngineStatus(refresh));
    }

    /**
     * 20260405-打开 Office 编辑器
     */
    @GetMapping("/open")
    @Operation(summary = "打开Office编辑器", description = "打开Office文件进行在线编辑")
    public R<OfficeEditorResponseDTO> openEditor(
            @Parameter(description = "文件ID") @RequestParam String fileId,
            @Parameter(description = "文件名") @RequestParam(required = false) String fileName,
            @Parameter(description = "打开模式: edit-编辑, view-只读") @RequestParam(required = false, defaultValue = "edit") String mode,
            @Parameter(description = "编辑器类型: desktop-桌面模式") @RequestParam(required = false, defaultValue = "desktop") String type) {

        try {
            // 检查 OnlyOffice 是否启用
            if (!properties.isEnabled()) {
                return R.fail(500, "OnlyOffice未启用");
            }

            // 20261025-chenweihua：不再因「有人在编辑」而拒绝打开。
            // 【为什么改】原先这里是独占编辑：服务端用 Redis 记一把锁，
            //   锁被别人持有就返回「文件正在被其他用户编辑」。
            //   现已改为官方默认的协同编辑（fast）—— 多人可同时进入同一文档，
            //   改动由 DS 内部的 CRDT 合并。锁若还在，第二个人根本进不去，
            //   协同就退化成了独占，等于白改。
            //   真正防越权的闸是「权限判定 + document.permissions.edit」，
            //   见下面的 hasFilePermission 与 OnlyOfficeConfigBuilder#buildPermissions。

            // 查询文件信息
            // 20261025-chenweihua：改查 fe_file_manager（文件元数据），
            // 原先查的是 fe_file_record（操作日志表），用文件 ID 查日志表是查错表。
            Optional<FileLibrary> fileOpt = fileManagerRepository.findById(Long.parseLong(fileId));
            if (fileOpt.isEmpty()) {
                return R.fail(404, "文件不存在");
            }

            FileLibrary file = fileOpt.get();

            // 权限校验
            // 20261025-chenweihua：原实现里 view 分支直接 return true、edit 分支注释写着
            // 「实际权限校验需要根据业务逻辑实现」然后也 return true，等于任何登录用户
            // 拿到 fileId 就能改别人文件。改为复用文件中心既有的权限判定。
            Long userId = LoginHelper.getUserId();
            if (!hasFilePermission(fileId, userId, mode)) {
                return R.fail(403, "没有权限访问该文件");
            }

            // 构建请求参数
            OfficeEditorOpenDTO request = new OfficeEditorOpenDTO();
            request.setFileId(fileId);
            request.setFileName(StrUtil.isNotBlank(fileName) ? fileName : file.getFileName());
            request.setMode(mode);
            request.setType(type);
            request.setFileExtension(file.getFileSuffix());
            request.setVersionNum(file.getVersionNum());
            // 20261025-chenweihua：这里放的是**物理路径**，回调保存时按它落盘；
            // 之前放的是操作日志表里的 file_url，取不到也落错地方。
            request.setFileUrl(documentFileService.resolvePhysicalPath(Long.parseLong(fileId)));
            request.setDownUrl("/fe/file/download/" + fileId);

            // 构建编辑器配置
            String userName = LoginHelper.getUsername();
            OfficeEditorConfigDTO config = configBuilder.buildConfig(request, userId, userName);

            // 20261025-chenweihua：不再登记独占编辑锁（协同模式下不需要）。
            // 锁相关的 Redis 读写仍保留在 OnlyOfficeService 里，但已没有调用方 ——
            // 留着是为了不让这次改动波及无关代码，日后若要恢复独占模式可直接接回。

            log.info("Office编辑器打开成功: fileId={}, userId={}, mode={}", fileId, userId, mode);
            return R.ok(OfficeEditorResponseDTO.success(config));

        } catch (Exception e) {
            log.error("打开Office编辑器异常: fileId={}", fileId, e);
            return R.fail(500, "打开编辑器失败: " + e.getMessage());
        }
    }

    /**
     * 20260405-批量打开 Office 编辑器
     */
    @GetMapping("/open/batch")
    @Operation(summary = "批量打开Office编辑器", description = "批量打开多个Office文件进行在线编辑")
    public R<List<OfficeEditorConfigDTO>> openEditorBatch(
            @Parameter(description = "文件ID列表") @RequestParam List<String> fileIds,
            @Parameter(description = "打开模式") @RequestParam(required = false, defaultValue = "edit") String mode) {

        try {
            if (!properties.isEnabled()) {
                return R.fail("OnlyOffice未启用");
            }

            Long userId = LoginHelper.getUserId();
            String userName = LoginHelper.getUsername();
            List<OfficeEditorConfigDTO> configs = new java.util.ArrayList<>();

            for (String fileId : fileIds) {
                // 20261025-chenweihua：与单开接口同口径 —— 查 fe_file_manager、判权限、解析物理路径
                Optional<FileLibrary> fileOpt = fileManagerRepository.findById(Long.parseLong(fileId));
                if (fileOpt.isEmpty()) continue;

                FileLibrary file = fileOpt.get();
                if (!hasFilePermission(fileId, userId, mode)) continue;

                OfficeEditorOpenDTO request = new OfficeEditorOpenDTO();
                request.setFileId(fileId);
                request.setFileName(file.getFileName());
                request.setMode(mode);
                request.setFileExtension(file.getFileSuffix());
                request.setVersionNum(file.getVersionNum());
                request.setFileUrl(documentFileService.resolvePhysicalPath(Long.parseLong(fileId)));

                configs.add(configBuilder.buildConfig(request, userId, userName));
            }

            return R.ok(configs);
        } catch (Exception e) {
            log.error("批量打开Office编辑器异常", e);
            return R.fail("批量打开失败: " + e.getMessage());
        }
    }

    /**
     * 20260405-关闭 Office 编辑器
     */
    @PostMapping("/close")
    @Operation(summary = "关闭Office编辑器", description = "关闭Office编辑器并释放编辑锁")
    public R<Void> closeEditor(
            @Parameter(description = "文件ID") @RequestParam String fileId) {

        try {
            onlyOfficeService.delFileEditSign(Long.parseLong(fileId));
            log.info("Office编辑器关闭成功: fileId={}", fileId);
            return R.ok();
        } catch (Exception e) {
            log.error("关闭Office编辑器异常: fileId={}", fileId, e);
            return R.fail("关闭失败: " + e.getMessage());
        }
    }

    /**
     * 20261025-chenweihua-改造：查询当前用户对该文件的权限。
     *
     * <p><b>为什么改</b>：本接口原先返回的是「独占编辑锁」状态
     * （editing / holderUserId / holderName）。独占编辑取消后，锁不再登记，
     * 这三个字段恒为 false/null —— 前端拿到的信息全无意义。</p>
     *
     * <p>改成返回<b>权限</b>：前端据此决定要不要给「编辑」入口。
     * 这正是"文件在文件系统里有只读/编辑权限，不能只读的打开成可编辑"的落点：
     * 前端不给只读用户显示编辑按钮，后端再在 {@code document.permissions.edit}
     * 上把只读落死 —— 两道闸，缺一道都不算数。</p>
     *
     * <p>保留 {@code editing} / {@code holderUserId} / {@code holderName} 三个字段
     * 且固定为 false/null，是为了让旧前端不至于取到 undefined 而报错。</p>
     */
    @GetMapping("/status")
    @Operation(summary = "查询文件权限与编辑状态", description = "返回当前用户对该文件是否可查看、可编辑")
    public R<Map<String, Object>> checkEditStatus(
            @Parameter(description = "文件ID") @RequestParam String fileId) {

        try {
            Long userId = LoginHelper.getUserId();
            boolean canView = hasFilePermission(fileId, userId, "view");
            boolean canEdit = hasFilePermission(fileId, userId, "edit");

            Map<String, Object> result = new HashMap<>();
            result.put("canView", canView);
            result.put("canEdit", canEdit);
            // 兼容字段：独占编辑已取消，这三个值恒定
            result.put("editing", false);
            result.put("holderUserId", null);
            result.put("holderName", null);
            return R.ok(result);
        } catch (Exception e) {
            log.error("检查文件权限异常: fileId={}", fileId, e);
            return R.fail("检查失败: " + e.getMessage());
        }
    }

    /**
     * 20260405-获取支持的文件类型
     */
    @GetMapping("/supported-types")
    @Operation(summary = "获取支持的文件类型", description = "获取OnlyOffice支持编辑和查看的文件类型")
    public R<SupportedTypesDTO> getSupportedTypes() {
        SupportedTypesDTO dto = new SupportedTypesDTO();
        dto.setEditableTypes(List.of(properties.getEditedDocsArray()));
        dto.setViewableTypes(List.of(properties.getViewedDocsArray()));
        return R.ok(dto);
    }

    /**
     * 20261025-chenweihua-判断当前用户能否以指定模式打开该文件。
     *
     * <p><b>为什么改</b>：原 {@code checkEditPermission} 里，view 分支直接 return true、
     * edit 分支注释写着「实际权限校验需要根据业务逻辑实现」然后也 return true ——
     * 等于任何登录用户拿到 fileId 就能打开并改写别人的文件。</p>
     *
     * <p>判定规则本身在应用层（{@code FeFileAuthShareService}），
     * 这里只负责按模式选择走哪一条：</p>
     * <ul>
     *   <li>edit → 需要<b>编辑</b>授权（owner 授权位或 edit 授权位，或本人是文件创建者）；</li>
     *   <li>view → 需要<b>读</b>权限，复用既有的 {@code canDownload} 判定
     *       （它已包含 read 授权位与有效分享两种情形，口径与文件中心一致）。</li>
     * </ul>
     *
     * <p>管理员一律放行，与既有 Office 打开接口口径一致。</p>
     */
    private boolean hasFilePermission(String fileId, Long userId, String mode) {
        if (LoginHelper.isAdmin()) {
            return true;
        }
        if (userId == null) {
            return false;
        }
        String uid = String.valueOf(userId);
        if ("edit".equals(mode)) {
            return authShareService.canEdit(Long.parseLong(fileId), uid, false);
        }
        return authShareService.canDownload(Long.parseLong(fileId), uid);
    }

    /**
     * 支持的文件类型 DTO
     */
    public static class SupportedTypesDTO {
        private List<String> editableTypes;
        private List<String> viewableTypes;

        public List<String> getEditableTypes() {
            return editableTypes;
        }

        public void setEditableTypes(List<String> editableTypes) {
            this.editableTypes = editableTypes;
        }

        public List<String> getViewableTypes() {
            return viewableTypes;
        }

        public void setViewableTypes(List<String> viewableTypes) {
            this.viewableTypes = viewableTypes;
        }
    }
}
