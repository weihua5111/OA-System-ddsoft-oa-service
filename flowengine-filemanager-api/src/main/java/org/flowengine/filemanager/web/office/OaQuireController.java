package org.flowengine.filemanager.web.office;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.office.quire.OaQuireService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 问卷模板（quire）表单模式接口（B 线 T0-13，契约 §5 的 9 个端点）。
 *
 * <p>基路径 {@code /fe/file/office/quire}，不在 security.excludes 里，走全局 Sa-Token 登录校验；
 * 读权限 = 文件可下载，写权限 = 文件可编辑，复用 filemanager 既有授权。</p>
 *
 * <p><b>错误码口径</b>：与全站 R 信封一致，HTTP 恒为 200，业务码在 body.code：
 * 400 未发布/未设密码/参数错，401 密码或令牌错，403 无权限，404 文件不存在，
 * 409 版本冲突，422 文档结构不受支持，500 建表失败。这里单独 catch
 * {@link ServiceException} 把 code 原样传出 —— 通用 catch 会把 403/409 压成 500，
 * 前端就分不清「该刷新重开」还是「该重新发布」。</p>
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/office/quire")
@Tag(name = "问卷模板表单模式", description = "docx 内容控件 ↔ 表单字段：元数据、组件、发布、值、字段权限、密码")
@SaCheckLogin
public class OaQuireController {

    /** 契约 §5.1：解锁令牌请求头 */
    private static final String EDIT_TOKEN_HEADER = "X-Edit-Token";

    private final OaQuireService oaQuireService;

    public OaQuireController(OaQuireService oaQuireService) {
        this.oaQuireService = oaQuireService;
    }

    /** 契约 §5.1：打开时判断是否需要显示解锁按钮 */
    @GetMapping("/{fileId}/meta")
    @Operation(summary = "表单元数据", description = "文件版本、文档保护、是否设密码、令牌是否已解锁")
    public R<Map<String, Object>> meta(@PathVariable Long fileId,
                                       @RequestHeader(value = EDIT_TOKEN_HEADER, required = false) String editToken) {
        try {
            return R.ok(oaQuireService.meta(fileId, LoginHelper.getUserIdStr(), editToken));
        } catch (Exception e) {
            return fail("读取表单元数据失败", e);
        }
    }

    /** 契约 §5.2：组件清单（文档顺序，value 与 w:tag.val 同源） */
    @GetMapping("/{fileId}/components")
    @Operation(summary = "组件清单", description = "解析 docx 内容控件，按文档顺序返回")
    public R<Map<String, Object>> components(@PathVariable Long fileId) {
        try {
            return R.ok(oaQuireService.components(fileId, LoginHelper.getUserIdStr()));
        } catch (Exception e) {
            return fail("读取组件清单失败", e);
        }
    }

    /** 契约 §5.3：发布（解析标签 → 建表/加列 → 重建三列视图） */
    @PostMapping("/{fileId}/schema/publish")
    @Operation(summary = "发布表单结构", description = "幂等；schema_hash 未变时 skipped=true，仍需编辑权限")
    public R<Map<String, Object>> publish(@PathVariable Long fileId) {
        try {
            return R.ok(oaQuireService.publish(fileId, LoginHelper.getUserIdStr()));
        } catch (Exception e) {
            return fail("发布表单结构失败", e);
        }
    }

    /** 契约 §5.4：读取某流程环节的组件权限 */
    @GetMapping("/{fileId}/field-permissions")
    @Operation(summary = "读取环节字段权限")
    public R<Map<String, Object>> fieldPermissions(@PathVariable Long fileId,
                                                    @RequestParam(required = false) String definitionId,
                                                    @RequestParam(required = false) Integer procVersion,
                                                    @RequestParam(required = false) String stepId) {
        try {
            return R.ok(oaQuireService.fieldPerms(fileId, LoginHelper.getUserIdStr(),
                    definitionId, procVersion, stepId));
        } catch (Exception e) {
            return fail("读取字段权限失败", e);
        }
    }

    /** 契约 §5.5：覆盖保存某流程环节的组件权限（整体替换） */
    @PostMapping("/{fileId}/field-permissions")
    @Operation(summary = "保存环节字段权限", description = "整体替换；fields 为空数组即清除配置")
    public R<Map<String, Object>> saveFieldPermissions(@PathVariable Long fileId,
                                                        @RequestBody(required = false) Map<String, Object> body) {
        try {
            if (body == null) {
                throw new ServiceException("请求体不能为空", 400);
            }
            return R.ok(oaQuireService.saveFieldPerms(fileId, LoginHelper.getUserIdStr(),
                    stringValue(body.get("definitionId")), toInteger(body.get("procVersion")),
                    stringValue(body.get("modelKey")), stringValue(body.get("stepId")),
                    toFieldList(body.get("fields"))));
        } catch (Exception e) {
            return fail("保存字段权限失败", e);
        }
    }

    /** 契约 §5.6：写入组件值（versionNum 不一致返回 409） */
    @PostMapping("/{fileId}/values")
    @Operation(summary = "写入表单值", description = "按 instId+stepId UPSERT；只读字段进 rejected 不报错")
    public R<Map<String, Object>> saveValues(@PathVariable Long fileId,
                                             @RequestBody(required = false) Map<String, Object> body) {
        try {
            return R.ok(oaQuireService.saveValues(fileId, LoginHelper.getUserIdStr(), body));
        } catch (Exception e) {
            return fail("保存表单值失败", e);
        }
    }

    /** 契约 §5.7：从三列视图读值 */
    @GetMapping("/{fileId}/values")
    @Operation(summary = "读取表单值")
    public R<Map<String, Object>> readValues(@PathVariable Long fileId,
                                             @RequestParam(required = false) String instId,
                                             @RequestParam(required = false) String stepId) {
        try {
            return R.ok(oaQuireService.readValues(fileId, LoginHelper.getUserIdStr(), instId, stepId));
        } catch (Exception e) {
            return fail("读取表单值失败", e);
        }
    }

    /** 契约 §5.8：设置编辑密码（6~64 位，只存 PBKDF2 哈希） */
    @PostMapping("/{fileId}/password")
    @Operation(summary = "设置编辑密码")
    public R<Map<String, Object>> setPassword(@PathVariable Long fileId,
                                              @RequestBody(required = false) Map<String, Object> body) {
        try {
            return R.ok(oaQuireService.setPassword(fileId, LoginHelper.getUserIdStr(),
                    requirePassword(body)));
        } catch (Exception e) {
            return fail("设置编辑密码失败", e);
        }
    }

    /** 契约 §5.9：校验密码并签发 1800 秒编辑令牌 */
    @PostMapping("/{fileId}/unlock")
    @Operation(summary = "解锁文档", description = "成功返回 editToken，密码错误 401")
    public R<Map<String, Object>> unlock(@PathVariable Long fileId,
                                         @RequestBody(required = false) Map<String, Object> body) {
        try {
            return R.ok(oaQuireService.unlock(fileId, LoginHelper.getUserIdStr(), requirePassword(body)));
        } catch (Exception e) {
            return fail("解锁文档失败", e);
        }
    }

    // ==================== 内部工具 ====================

    /** 请求体里的 password 必须是字符串；缺了是参数错误，不能当成空密码去校验 */
    private static String requirePassword(Map<String, Object> body) {
        if (body == null || !(body.get("password") instanceof String password)) {
            throw new ServiceException("password 不能为空", 400);
        }
        return password;
    }

    /** body.fields 必须是数组；不是数组属于参数错误（空数组才是「清除配置」） */
    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> toFieldList(Object value) {
        if (!(value instanceof List<?> list)) {
            throw new ServiceException("fields 不能为空", 400);
        }
        List<Map<String, Object>> fields = new ArrayList<>(list.size());
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> map)) {
                throw new ServiceException("fields 每项必须是对象", 400);
            }
            fields.add((Map<String, Object>) map);
        }
        return fields;
    }

    private static String stringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static Integer toInteger(Object value) {
        if (value instanceof Number n) {
            return n.intValue();
        }
        if (value instanceof String s && !s.isBlank()) {
            try {
                return Integer.parseInt(s.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    /** 业务异常保留 code；其余异常只回通用文案，详细堆栈与 SQL 细节留在服务端日志，避免外泄 */
    private static <T> R<T> fail(String action, Exception e) {
        if (e instanceof ServiceException serviceException) {
            Integer code = serviceException.getCode();
            return code == null ? R.fail(serviceException.getMessage())
                    : R.fail(code, serviceException.getMessage());
        }
        log.error("[OaQuire] {}: {}", action, e.getMessage(), e);
        return R.fail(action);
    }
}
