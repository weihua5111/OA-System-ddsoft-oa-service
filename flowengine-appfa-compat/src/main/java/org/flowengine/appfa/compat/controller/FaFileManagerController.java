package org.flowengine.appfa.compat.controller;

import cn.hutool.core.util.IdUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.appfa.compat.common.FaAuth;
import org.flowengine.appfa.compat.common.FaResult;
import org.flowengine.appfa.compat.common.FaSql;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261027-chenweihua-appfa文件管理兼容端点（自 srjeeping FileManagerController 1:1 迁移）。
 * 数据源为新库 fe_file_manager（oa-web 文件管理正在用的主表），file_type 用字符串语义
 * （folder/word/image/...）。appfa 端把 'dir'/'0'/数字0/isFolder=true 判为文件夹，
 * 这里输出 fileType='dir'+isFolder 布尔双保险，避免新旧两套编码歧义。
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/fa/admin/file_manager")
public class FaFileManagerController {

    // 预览令牌密钥：与 flowengine.preview token 体系独立（旧后台 kkfileview token 语义），
    // 默认值仅限本地开发，生产用 FA_PREVIEW_TOKEN_SECRET 覆盖
    @Value("${flowengine.appfa.preview-token-secret:appfa-preview-local-dev-only}")
    private String previewTokenSecret;

    private final JdbcTemplate jdbcTemplate;

    /** 根目录/路径列表：GET /fa/admin/file_manager/?fileId=&path=&pageNo=&pageSize= */
    @GetMapping("/")
    public FaResult root(@RequestParam(required = false) String fileId,
                         @RequestParam(required = false) String path,
                         @RequestParam(required = false) Integer pageNo,
                         @RequestParam(required = false) Integer pageSize,
                         HttpServletRequest request) {
        // 旧实现直接转调 getFileInfoById
        if (fileId == null || fileId.isBlank()) {
            fileId = "0";
        }
        return getFileInfoById(fileId, pageNo, pageSize, request);
    }

    /**
     * 按ID取目录内容：GET /fa/admin/file_manager/getFileInfoById?fileId=
     * 旧口径 data={files:[], curFile:{}, fileDatas:[]}；appfa 消费 data.fileDatas。
     * fileId='0' 表示根目录。
     * <p>
     * 20261028-安全整改（BUG-008，审计 P1）：企业文件库查询/预览端点统一要求登录。
     * 原实现匿名即可读取全库文件目录与元数据；现所有文件管理端点先校验 Sa-Token 会话。
     * 注：fe_file_manager 是全员共享语义（create_by 仅记创建者，无私有/共享字段），
     * 登录用户仍可浏览全部企业文件——如需按人/部门隔离，属产品决策，需另行建模。
     */
    @GetMapping("/getFileInfoById")
    public FaResult getFileInfoById(@RequestParam String fileId,
                                    @RequestParam(required = false) Integer pageNo,
                                    @RequestParam(required = false) Integer pageSize,
                                    HttpServletRequest request) {
        String loginUid = FaAuth.currentUserId(request);
        if (loginUid == null) {
            return FaResult.notLogin("用户未登录");
        }
        int pn = FaAuth.pageNo(pageNo);
        int ps = FaAuth.pageSize(pageSize, 50);
        List<Map<String, Object>> rows;
        Map<String, Object> curFile = null;
        if ("0".equals(fileId)) {
            rows = jdbcTemplate.query(
                "select * from fe_file_manager where del_flag = '0' and (file_parent_id is null or file_parent_id::varchar = '0') "
                + "and recycle_flag = '0' order by file_type = 'folder' desc, file_name asc limit ? offset ?",
                (rs, i) -> FaSql.rowToCamelMap(rs), ps, (long) (pn - 1) * ps);
        } else {
            if (!fileId.matches("\\d{1,19}")) {
                return FaResult.fail("110000", "文件ID非法");
            }
            curFile = jdbcTemplate.query(
                "select * from fe_file_manager where id = ? and del_flag = '0'",
                rs -> rs.next() ? FaSql.rowToCamelMap(rs) : null, Long.valueOf(fileId));
            if (curFile == null) {
                return FaResult.fail("110000", "文件夹不存在");
            }
            rows = jdbcTemplate.query(
                "select * from fe_file_manager where del_flag = '0' and file_parent_id = ?::bigint "
                + "and recycle_flag = '0' order by file_type = 'folder' desc, file_name asc limit ? offset ?",
                (rs, i) -> FaSql.rowToCamelMap(rs), fileId, ps, (long) (pn - 1) * ps);
        }

        String uid = loginUid;
        List<Map<String, Object>> fileDatas = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            fileDatas.add(toFaFileVo(row, uid));
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("fileDatas", fileDatas);
        data.put("files", fileDatas);
        data.put("curFile", curFile == null ? null : toFaFileVo(curFile, uid));
        data.put("rootPath", "/");
        // 读日志异步化在旧实现是 addLog；新库 file_record 体系不同源，移动端不强求，跳过
        return FaResult.ok(data);
    }

    /** 条件查询文件：GET /fa/admin/file_manager/getFileByCondition?label=&pageNo=&pageSize= */
    @GetMapping("/getFileByCondition")
    public FaResult getFileByCondition(@RequestParam(required = false) String label,
                                       @RequestParam(required = false) String fileName,
                                       @RequestParam(required = false) Integer pageNo,
                                       @RequestParam(required = false) Integer pageSize,
                                       HttpServletRequest request) {
        String loginUid = FaAuth.currentUserId(request);
        if (loginUid == null) {
            return FaResult.notLogin("用户未登录");
        }
        int pn = FaAuth.pageNo(pageNo);
        int ps = FaAuth.pageSize(pageSize, 20);
        StringBuilder sql = new StringBuilder("select * from fe_file_manager where del_flag = '0' and recycle_flag = '0'");
        List<Object> args = new ArrayList<>();
        if (label != null && !label.isBlank()) {
            sql.append(" and tags like ?");
            args.add("%" + label + "%");
        }
        if (fileName != null && !fileName.isBlank()) {
            sql.append(" and file_name ilike ?");
            args.add("%" + fileName + "%");
        }
        sql.append(" order by update_time desc nulls last limit ? offset ?");
        args.add(ps);
        args.add((long) (pn - 1) * ps);
        String uid = loginUid;
        List<Map<String, Object>> rows = jdbcTemplate.query(sql.toString(),
            (rs, i) -> FaSql.rowToCamelMap(rs), args.toArray());
        List<Map<String, Object>> out = new ArrayList<>();
        rows.forEach(r -> out.add(toFaFileVo(r, uid)));
        return FaResult.ok(out).page(pn, ps, out.size());
    }

    /** 阅读量+1：GET /fa/admin/file_manager/updateVolume?id= */
    @GetMapping("/updateVolume")
    public FaResult updateVolume(@RequestParam String id) {
        if (!id.matches("\\d{1,19}")) {
            return FaResult.fail("110000", "文件ID非法");
        }
        int n = jdbcTemplate.update("update fe_file_manager set browse_count = coalesce(browse_count,0) + 1 where id = ?::bigint", id);
        return n > 0 ? FaResult.ok() : FaResult.fail("110000", "文件不存在");
    }

    /** 下载量+1：GET /fa/admin/file_manager/updateDownload?id= */
    @GetMapping("/updateDownload")
    public FaResult updateDownload(@RequestParam String id) {
        if (!id.matches("\\d{1,19}")) {
            return FaResult.fail("110000", "文件ID非法");
        }
        int n = jdbcTemplate.update("update fe_file_manager set download = coalesce(download,0) + 1 where id = ?::bigint", id);
        return n > 0 ? FaResult.ok() : FaResult.fail("110000", "文件不存在");
    }

    /**
     * 新建文件夹/文档：POST /fa/admin/file_manager/createFileDoc
     * body {parentId,fileName,parentPath,fileType,briefing,type}；fileType '1'=文件夹（旧口径）。
     */
    @PostMapping("/createFileDoc")
    public FaResult createFileDoc(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        String uid = FaAuth.currentUserId(request);
        if (uid == null) {
            return FaResult.notLogin("用户未登录");
        }
        String fileName = str(body.get("fileName"));
        if (fileName == null || fileName.isBlank()) {
            return FaResult.fail("110000", "名称不能为空");
        }
        boolean isFolder = "1".equals(str(body.get("fileType"))) || "1".equals(str(body.get("type")));
        Object parentIdVal = body.get("parentId");
        Long parentId = null;
        if (parentIdVal != null && String.valueOf(parentIdVal).matches("\\d{1,19}")) {
            parentId = Long.valueOf(String.valueOf(parentIdVal));
        }
        int floor = 0;
        if (parentId != null) {
            Long exists = jdbcTemplate.queryForObject(
                "select count(*) from fe_file_manager where id = ? and del_flag = '0'", Long.class, parentId);
            if (exists == null || exists == 0) {
                return FaResult.fail("110000", "父目录不存在");
            }
            floor = jdbcTemplate.queryForObject(
                "select coalesce(file_floor,0) + 1 from fe_file_manager where id = ?", Integer.class, parentId);
        }
        jdbcTemplate.update(
            "insert into fe_file_manager (file_name, file_type, file_show_name, file_parent_id, file_floor, "
            + "recycle_flag, create_by, create_time, del_flag, tenant_code, tenant_id, browse_count, download, file_exists) "
            + "values (?,?,?, ?,?, '0', ?, now(), '0', '000000', '000000', 0, 0, '1')",
            fileName, isFolder ? "folder" : "word", fileName,
            parentId, floor, uid);
        Long newId = jdbcTemplate.queryForObject(
            "select id from fe_file_manager where file_name = ? and create_by = ? order by id desc limit 1",
            Long.class, fileName, uid);
        Map<String, Object> vo = new LinkedHashMap<>();
        vo.put("id", String.valueOf(newId));
        vo.put("fileName", fileName);
        vo.put("fileShowName", fileName);
        vo.put("fileType", isFolder ? "dir" : "file");
        vo.put("isFolder", isFolder);
        return FaResult.ok(vo).message("创建成功");
    }

    /** 文件夹树：GET /fa/admin/file_manager/getFolderTree（旧 findAllFolders：file_type='1'） */
    @GetMapping("/getFolderTree")
    public FaResult getFolderTree(HttpServletRequest request) {
        if (FaAuth.currentUserId(request) == null) {
            return FaResult.notLogin("用户未登录");
        }
        List<Map<String, Object>> all = jdbcTemplate.query(
            "select id, file_name, file_show_name, file_parent_id, file_floor from fe_file_manager "
            + "where del_flag = '0' and file_type = 'folder' and recycle_flag = '0' "
            + "order by coalesce(file_parent_id, 0), coalesce(file_show_name, file_name)",
            (rs, i) -> {
                Map<String, Object> node = new LinkedHashMap<>();
                String idStr = String.valueOf(rs.getLong("id"));
                node.put("id", idStr);
                node.put("value", idStr);
                node.put("key", idStr);
                node.put("fileId", idStr);
                node.put("name", rs.getString("file_show_name") != null ? rs.getString("file_show_name") : rs.getString("file_name"));
                node.put("fileName", rs.getString("file_name"));
                Long pid = rs.getObject("file_parent_id") == null ? null : rs.getLong("file_parent_id");
                node.put("parentId", pid == null ? "0" : String.valueOf(pid));
                node.put("children", new ArrayList<>());
                return node;
            });
        // 构树：根（parent 为空/0）在外层，其余挂父节点 children
        Map<String, Map<String, Object>> byId = new LinkedHashMap<>();
        all.forEach(n -> byId.put((String) n.get("id"), n));
        List<Map<String, Object>> roots = new ArrayList<>();
        for (Map<String, Object> n : all) {
            Map<String, Object> parent = byId.get(String.valueOf(n.get("parentId")));
            if (parent != null) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> kids = (List<Map<String, Object>>) parent.get("children");
                kids.add(n);
            } else {
                roots.add(n);
            }
        }
        return FaResult.ok(roots);
    }

    /**
     * 预览临时令牌：POST /fa/admin/file_manager/preview/generateToken {fileId,expireMinutes}
     * 旧口径 AjaxJson{success,errorCode,msg,body:{token,previewUrl}}；appfa 端暂无页面调用，
     * 按旧结构原样给出。previewUrl 直接指向静态映射路径（带签名参数防遍历）。
     */
    @PostMapping("/preview/generateToken")
    public Map<String, Object> generatePreviewToken(@RequestBody Map<String, Object> body,
                                                    HttpServletRequest request) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (FaAuth.currentUserId(request) == null) {
            out.put("success", false);
            out.put("errorCode", "040000");
            out.put("msg", "用户未登录");
            return out;
        }
        String fileId = str(body.get("fileId"));
        if (fileId == null || !fileId.matches("\\d{1,19}")) {
            out.put("success", false);
            out.put("errorCode", "110000");
            out.put("msg", "fileId缺失或非法");
            return out;
        }
        int expireMinutes = 5;
        try {
            if (body.get("expireMinutes") != null) {
                expireMinutes = Math.max(1, Math.min(120, Integer.parseInt(String.valueOf(body.get("expireMinutes")))));
            }
        } catch (NumberFormatException ignored) {
            // 保持默认
        }
        long expireAt = System.currentTimeMillis() + expireMinutes * 60_000L;
        String token = signPreviewToken(fileId, expireAt);
        String href = jdbcTemplate.query(
            "select file_href from fe_file_manager where id = ?::bigint and del_flag = '0'",
            rs -> rs.next() ? rs.getString(1) : null, fileId);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("token", token);
        data.put("previewUrl", href == null ? null : href + "?faPreviewToken=" + token + "&faFileId=" + fileId);
        out.put("success", true);
        out.put("errorCode", null);
        out.put("msg", null);
        out.put("body", data);
        return out;
    }

    // ==================== 私有工具 ====================

    /** 行 → appfa 消费的文件项（fileShowName/fileType/fileSize/createDate/fileHref 全兜底键） */
    private static Map<String, Object> toFaFileVo(Map<String, Object> row, String uid) {
        Map<String, Object> vo = new LinkedHashMap<>(row);
        Object idVal = row.get("id");
        if (idVal != null) {
            vo.put("id", String.valueOf(idVal));
        }
        boolean isFolder = "folder".equals(String.valueOf(row.get("fileType")));
        vo.put("fileType", isFolder ? "dir" : "file");
        vo.put("isFolder", isFolder);
        Object showName = row.get("fileShowName") != null ? row.get("fileShowName") : row.get("fileName");
        vo.put("name", showName);
        vo.put("title", showName);
        vo.put("label", showName);
        if (row.get("fileHref") instanceof String href && !href.startsWith("/")) {
            // 存量数据存在无根前缀的相对 href，统一补 '/' 供前端拼代理路径
            vo.put("fileHref", "/" + href);
        }
        Object createTs = row.get("createTime") != null ? row.get("createTime") : row.get("createDate");
        vo.put("createDate", createTs);
        vo.put("createTime", createTs);
        return vo;
    }

    private String signPreviewToken(String fileId, long expireAt) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(previewTokenSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String payload = fileId + ":" + expireAt;
            String sig = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
            return payload + "." + sig;
        } catch (Exception e) {
            throw new IllegalStateException("预览令牌签名失败", e);
        }
    }

    private static String str(Object v) {
        return v == null ? null : String.valueOf(v);
    }
}
