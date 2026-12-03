package org.flowengine.filemanager.web.office;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.office.MiniOfficeService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 文档字节接口（基路径 /fe/file/office/mini）+ 多引擎路由（/fe/file/office/route）。
 *
 * <p>：oa-office 首通道复用本组的 GET/PUT 二进制契约，
 * 保存即覆盖同一个 fileId 的原文件，不新增端点。</p>
 *
 * <p>Controller 只做转发与参数收口，编排在 MiniOfficeService。
 * 认证走全局 Sa-Token 登录拦截（本路径不在 security.excludes），
 * 权限（读/编辑）判定复用 filemanager 既有通道。</p>
 *
 * <p>门户六入口的列表能力（最近/星标/共享/回收站/云文档）不在这里重复，
 * 前端直接复用 /fe/file-manager/* 既有接口——同库同表，两页面数据天然一致。</p>
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/office")
@Tag(name = "mini-office接入", description = "双引擎路由与 mini-office 文档读写接口")
@SaCheckLogin
public class MiniOfficeController {

    private final MiniOfficeService miniOfficeService;

    public MiniOfficeController(MiniOfficeService miniOfficeService) {
        this.miniOfficeService = miniOfficeService;
    }

    /**
     * 双引擎路由：打开/新建前统一先问接口，返回该文件（或该类型）应由哪个引擎处理。
     * 引擎选择的权威来源是 flowengine.office.engine 配置，前端不写死。
     */
    @GetMapping("/route")
    @Operation(summary = "查询文件打开引擎", description = "按类型或文件ID返回应使用的引擎（oa-office/onlyoffice/mini-office），含可用性回退")
    public R<Map<String, Object>> route(@RequestParam(required = false) String type,
                                        @RequestParam(required = false) Long fileId,
                                        @RequestParam(required = false, defaultValue = "edit") String mode) {
        try {
            return R.ok(miniOfficeService.route(type, fileId, mode, LoginHelper.getUserIdStr()));
        } catch (Exception e) {
            log.error("[MiniOffice] 引擎路由失败: type={}, fileId={}", type, fileId, e);
            return R.fail("路由查询失败: " + e.getMessage());
        }
    }

    /** 新建空白 Office 文件（docx/xlsx/pptx），落库落盘后返回 fileId 与应使用的引擎 */
    @PostMapping("/mini/create")
    @Operation(summary = "新建空白文档", description = "生成空白 docx/xlsx/pptx 并入库，返回 {fileId, fileName, engine}")
    public R<Map<String, Object>> create(@RequestParam String type,
                                         @RequestParam(required = false) String name,
                                         @RequestParam(required = false) Long parentId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            String userName = LoginHelper.getUsername();
            return R.ok(miniOfficeService.createBlankDocument(type, name, parentId, userId, userName));
        } catch (Exception e) {
            log.error("[MiniOffice] 新建文档失败: type={}", type, e);
            return R.fail("新建失败: " + e.getMessage());
        }
    }

    /**
     * 读取文档字节与元数据（响应体直接是文件二进制，元数据放响应头，
     * 前端 fetch 一次即可拿到内容与文件名，避免二次请求）。
     */
    @GetMapping("/mini/document/{fileId}")
    @Operation(summary = "读取文档内容", description = "鉴权+读权限后返回文件字节；元数据在 X-File-* 响应头")
    public ResponseEntity<byte[]> readDocument(@PathVariable Long fileId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            Map<String, Object> doc = miniOfficeService.readDocument(fileId, userId);
            byte[] content = (byte[]) doc.get("content");
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .header("X-File-Id", String.valueOf(doc.get("fileId")))
                    .header("X-File-Name", String.valueOf(doc.get("fileName")))
                    .header("X-File-Suffix", String.valueOf(doc.get("fileSuffix")))
                    .header("X-File-Version", String.valueOf(doc.get("versionNum")))
                    .header("X-File-Size", String.valueOf(doc.get("fileSize")))
                    .body(content);
        } catch (ServiceException e) {
            int status = resolveDocumentReadStatus(e);
            // 业务可预期的缺失/拒绝按语义降级为 warn，不再统一打成 500 堆栈；
            // 前端 bridge 只判 res.ok，非 2xx 即进入“文档读取失败”友好空态，不依赖响应体文案。
            log.warn("[MiniOffice] 读取文档被拒: fileId={}, status={}, message={}", fileId, status, e.getMessage());
            return ResponseEntity.status(status).build();
        } catch (Exception e) {
            log.error("[MiniOffice] 读取文档失败: fileId={}", fileId, e);
            return ResponseEntity.internalServerError().build();
        }
    }

    /** 覆盖保存：请求体为文件字节（octet-stream），后端落新物理文件并归档旧版本 */
    @PutMapping(value = "/mini/document/{fileId}", consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    @Operation(summary = "覆盖保存文档", description = "body=文件字节；需编辑权限，成功后版本+1、旧版归档")
    public R<Map<String, Object>> saveDocument(@PathVariable Long fileId,
                                               @RequestBody byte[] content,
                                               @RequestParam(required = false) String changeDesc) {
        try {
            String userId = LoginHelper.getUserIdStr();
            String userName = LoginHelper.getUsername();
            return R.ok(miniOfficeService.saveDocument(fileId, content, changeDesc, userId, userName));
        } catch (Exception e) {
            log.error("[MiniOffice] 覆盖保存失败: fileId={}", fileId, e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /** 另存为副本 */
    @PostMapping("/mini/save-as")
    @Operation(summary = "另存为", description = "以当前文件内容复制新文件到目标目录")
    public R<Map<String, Object>> saveAs(@RequestParam Long fileId,
                                         @RequestParam(required = false) String name,
                                         @RequestParam(required = false) Long targetParentId) {
        try {
            String userId = LoginHelper.getUserIdStr();
            String userName = LoginHelper.getUsername();
            return R.ok(miniOfficeService.saveAs(fileId, name, targetParentId, userId, userName));
        } catch (Exception e) {
            log.error("[MiniOffice] 另存为失败: fileId={}", fileId, e);
            return R.fail("另存为失败: " + e.getMessage());
        }
    }

    /** 模板列表（本期为内置空白模板，接口形状兼容后续库表模板） */
    @GetMapping("/mini/templates")
    @Operation(summary = "模板列表")
    public R<List<Map<String, Object>>> templates() {
        return R.ok(miniOfficeService.listTemplates());
    }

    /** 拉取模板字节（id 形如 blank.docx / blank.xlsx / blank.pptx） */
    @GetMapping("/mini/template/{templateId}")
    @Operation(summary = "拉取模板内容", description = "返回模板文件字节")
    public ResponseEntity<byte[]> template(@PathVariable String templateId) {
        try {
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .body(miniOfficeService.getTemplateBytes(templateId));
        } catch (Exception e) {
            log.error("[MiniOffice] 拉取模板失败: id={}", templateId, e);
            return ResponseEntity.notFound().build();
        }
    }

    /** 标签聚合（当前用户） */
    @GetMapping("/mini/tags")
    @Operation(summary = "标签列表", description = "聚合当前用户文件标签及计数")
    public R<List<Map<String, Object>>> tags() {
        try {
            return R.ok(miniOfficeService.listUserTags(LoginHelper.getUserIdStr()));
        } catch (Exception e) {
            log.error("[MiniOffice] 标签聚合失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /** 按标签过滤文件（分页参数带上限，在应用层收口） */
    @GetMapping("/mini/tags/{tag}/files")
    @Operation(summary = "按标签查文件")
    public R<List<Map<String, Object>>> filesByTag(@PathVariable String tag,
                                                   @RequestParam(defaultValue = "1") int pageNo,
                                                   @RequestParam(defaultValue = "50") int pageSize) {
        try {
            return R.ok(miniOfficeService.listFilesByTag(tag, LoginHelper.getUserIdStr(), pageNo, pageSize));
        } catch (Exception e) {
            log.error("[MiniOffice] 按标签查询失败: tag={}", tag, e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /** 更新文件标签（逗号分隔；需编辑权限） */
    @PutMapping("/mini/document/{fileId}/tags")
    @Operation(summary = "更新文档标签")
    public R<Void> updateTags(@PathVariable Long fileId, @RequestParam String tags) {
        try {
            miniOfficeService.updateDocumentTags(fileId, tags,
                    LoginHelper.getUserIdStr(), LoginHelper.getUsername());
            return R.ok();
        } catch (Exception e) {
            log.error("[MiniOffice] 更新标签失败: fileId={}", fileId, e);
            return R.fail("更新失败: " + e.getMessage());
        }
    }

    /**
     * 裸字节读取端点的业务异常 → HTTP 状态映射。
     * 记录已软删/不存在、物理内容缺失归 404；无访问权限归 403；其余未预期业务异常仍按 500。
     * 前端 bridge 只判 {@code res.ok}，非 2xx 即进入“文档读取失败”友好空态，不依赖响应体文案。
     */
    private static int resolveDocumentReadStatus(ServiceException e) {
        Integer code = e.getCode();
        if (code != null && code == HttpStatus.FORBIDDEN.value()) {
            return HttpStatus.FORBIDDEN.value();
        }
        String msg = e.getMessage();
        if (msg != null && (msg.contains("不存在") || msg.contains("物理内容"))) {
            return HttpStatus.NOT_FOUND.value();
        }
        return HttpStatus.INTERNAL_SERVER_ERROR.value();
    }
}
