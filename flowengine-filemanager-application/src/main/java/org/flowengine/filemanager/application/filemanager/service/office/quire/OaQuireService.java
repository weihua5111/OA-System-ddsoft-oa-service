package org.flowengine.filemanager.application.filemanager.service.office.quire;

import cn.hutool.core.util.IdUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.office.MiniOfficeService;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * 20261111-chenweihua：表单模式应用服务（B 线 T0-10～T0-13，契约 §5）。
 *
 * <p>对外九个端点所需的编排都在这里：meta / components / publish / 字段权限读写 /
 * 值读写 / 设置密码 / 解锁。解析在 {@link OaQuireDocxParser}，建表与视图在
 * {@link OaQuireSchemaPublisher}，权限表在 {@link OaQuireFieldPermService}，
 * 密码与令牌在 {@link OaQuireEditTokenService}。</p>
 *
 * <p><b>组件缓存</b>：打开一次编辑器会连调 meta/components/values，解析一次 docx 要解压 +
 * 流式扫描，不缓存等于每次打开把文档读两遍。缓存键带 versionNum，文件保存后自然失效；
 * 发布时主动清空（标签可能刚改过）。</p>
 */
@Slf4j
@Service
public class OaQuireService {

    /** 独立文档（不在流程里）的实例标识与步骤标识，契约 §4.4.4 */
    static final String DEFAULT_INST_ID = "0";
    static final String DEFAULT_STEP_ID = "_doc";
    /** 组件缓存有效期 */
    private static final long CACHE_TTL_MS = 5 * 60 * 1000L;
    /** 缓存条目上限：超了整表丢弃，比 LRU 简单且不会泄漏 */
    private static final int MAX_CACHE_ENTRIES = 500;
    /** 单次写值上限：与权限表单环节上限对齐，正常一份表单几十个字段 */
    private static final int MAX_VALUES = 2000;
    /** 密码长度约束（契约 §5.8） */
    private static final int MIN_PASSWORD = 6;
    private static final int MAX_PASSWORD = 64;
    /** 物理列白名单：f_fld_xxxxxx，防止组件 ID 拼进 SQL 造成注入 */
    private static final Pattern COLUMN_PATTERN = Pattern.compile("^f_fld_[0-9a-f]{6}$");
    /** 组件 ID 契约：fld_ + 6 位小写十六进制；不匹配即视为非法入参（400） */
    private static final Pattern COMPONENT_ID_PATTERN = Pattern.compile("^fld_[0-9a-f]{6}$");
    private static final TypeReference<List<Map<String, Object>>> SNAPSHOT_TYPE = new TypeReference<>() {
    };
    private static final ObjectMapper MAPPER = new ObjectMapper();
    /** 未发布统一提示（契约错误码表 400） */
    private static final String MSG_NOT_PUBLISHED = "请先发布表单结构";

    private final OaQuireDocxParser parser;
    private final OaQuireSchemaPublisher publisher;
    private final OaQuireFieldPermService fieldPermService;
    private final OaQuireEditTokenService editTokenService;
    private final MiniOfficeService miniOfficeService;
    private final FileManagerRepository fileManagerRepository;
    private final JdbcTemplate jdbcTemplate;

    /** fileId → 解析结果缓存 */
    private final Map<Long, CachedDocument> documentCache = new ConcurrentHashMap<>();

    public OaQuireService(OaQuireDocxParser parser,
                          OaQuireSchemaPublisher publisher,
                          OaQuireFieldPermService fieldPermService,
                          OaQuireEditTokenService editTokenService,
                          MiniOfficeService miniOfficeService,
                          FileManagerRepository fileManagerRepository,
                          JdbcTemplate jdbcTemplate) {
        this.parser = parser;
        this.publisher = publisher;
        this.fieldPermService = fieldPermService;
        this.editTokenService = editTokenService;
        this.miniOfficeService = miniOfficeService;
        this.fileManagerRepository = fileManagerRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    // ==================== 契约 §5.1 meta ====================

    /**
     * iframe 打开时的元数据：文件版本、文档保护、是否设过密码、当前令牌是否已解锁。
     *
     * @param editToken 请求头 X-Edit-Token，可空；无效不报错，只是 unlocked=false
     */
    public Map<String, Object> meta(Long fileId, String userId, String editToken) {
        FileLibrary file = requireFile(fileId);
        requireView(fileId, userId);
        OaQuireDocxParser.ParsedDocument parsed = loadParsed(file, userId);
        Map<String, Object> doc = publisher.findDoc(fileId);

        Map<String, Object> result = new LinkedHashMap<>(8);
        result.put("fileId", String.valueOf(fileId));
        result.put("fileName", file.getFileName());
        result.put("versionNum", file.getVersionNum());
        result.put("protected", parsed.protectedDoc());
        result.put("protectKind", parsed.protectKind());
        result.put("hasPassword", doc != null && doc.get("pwd_hash") != null
                && !String.valueOf(doc.get("pwd_hash")).isBlank());
        result.put("unlocked", editToken != null && editTokenService.verify(editToken, fileId, userId));
        return result;
    }

    // ==================== 契约 §5.2 components ====================

    /** 组件清单：按文档顺序，value 与 w:tag.val 同源 */
    public Map<String, Object> components(Long fileId, String userId) {
        FileLibrary file = requireFile(fileId);
        requireView(fileId, userId);
        OaQuireDocxParser.ParsedDocument parsed = loadParsed(file, userId);

        List<Map<String, Object>> components = new ArrayList<>(parsed.components().size());
        for (OaQuireDocxParser.Component c : parsed.components()) {
            Map<String, Object> item = new LinkedHashMap<>(8);
            item.put("componentId", c.getComponentId());
            item.put("sid", c.getSid());
            item.put("label", c.getLabel());
            item.put("type", c.getType());
            item.put("required", c.isRequired());
            item.put("config", c.getConfig());
            item.put("value", c.getValue());
            components.add(item);
        }
        Map<String, Object> result = new LinkedHashMap<>(3);
        result.put("fileId", String.valueOf(fileId));
        result.put("versionNum", file.getVersionNum());
        result.put("components", components);
        return result;
    }

    // ==================== 契约 §5.3 publish ====================

    /** 发布并清缓存：组件标签可能刚改过，不能继续返回旧解析结果 */
    public Map<String, Object> publish(Long fileId, String userId) {
        Map<String, Object> result = publisher.publish(fileId, userId);
        documentCache.remove(fileId);
        return result;
    }

    // ==================== 契约 §5.4 / §5.5 字段权限 ====================

    /** 读某环节的组件权限；无配置返回空数组（前端按全部 true 处理） */
    public Map<String, Object> fieldPerms(Long fileId, String userId, String definitionId,
                                          Integer procVersion, String stepId) {
        requireFile(fileId);
        requireView(fileId, userId);
        String effectiveStep = normalizeStepId(stepId);
        Map<String, Object> result = new LinkedHashMap<>(4);
        result.put("fileId", String.valueOf(fileId));
        result.put("stepId", effectiveStep);
        // P0 只提供填写态；设计态由 meta.unlocked 表示，权限清单本身两种模式一致
        result.put("mode", "fill");
        result.put("fields", fieldPermService.list(fileId, normalizeDefinitionId(definitionId),
                procVersion == null ? 0 : procVersion, effectiveStep));
        return result;
    }

    /**
     * 覆盖保存某环节的组件权限。
     *
     * <p>组件必须真实存在于文档标签中，否则忽略并 warn：前端缓存过期时可能把已删除的组件
     * 写进配置，直接落库会让权限表里堆永远匹配不到文档的死行。</p>
     */
    public Map<String, Object> saveFieldPerms(Long fileId, String userId, String definitionId, Integer procVersion,
                                              String modelKey, String stepId, List<Map<String, Object>> fields) {
        FileLibrary file = requireFile(fileId);
        if (!miniOfficeService.hasEditPermission(fileId, userId)) {
            throw new ServiceException("没有编辑该文件的权限", 403);
        }
        List<Map<String, Object>> accepted = fields == null ? List.of() : fields;
        if (!accepted.isEmpty()) {
            try {
                Set<String> known = new java.util.LinkedHashSet<>();
                for (OaQuireDocxParser.Component c : loadParsed(file, userId).components()) {
                    known.add(c.getComponentId());
                }
                List<Map<String, Object>> filtered = new ArrayList<>(accepted.size());
                for (Map<String, Object> field : accepted) {
                    String componentId = field == null ? null : String.valueOf(field.get("componentId"));
                    if (componentId != null && known.contains(componentId)) {
                        filtered.add(field);
                    } else {
                        log.warn("[OaQuire] 权限配置里的组件不在文档标签中，忽略: fileId={}, componentId={}",
                                fileId, componentId);
                    }
                }
                accepted = filtered;
            } catch (ServiceException e) {
                // 只有「文档解析失败」可以降级；权限/文件不存在等错误必须原样抛出，不能借机落库
                if (e.getCode() == null || e.getCode() != 422) {
                    throw e;
                }
                log.warn("[OaQuire] 组件校验失败，按原样保存环节权限: fileId={}, err={}", fileId, e.getMessage());
            }
        }
        int saved = fieldPermService.replace(fileId, normalizeDefinitionId(definitionId),
                procVersion == null ? 0 : procVersion, modelKey, normalizeStepId(stepId), accepted);
        return Map.of("saved", saved);
    }

    // ==================== 契约 §5.6 写值 ====================

    /**
     * 写入组件值（同一 instId+stepId 更新，不新增行）。
     *
     * <p>versionNum 是乐观锁：PUT docx 与 POST values 是两次请求，版本不一致说明另一个窗口
     * 已经覆盖保存，此时写值会写到旧结构上，必须拒绝（409）。</p>
     *
     * <p>字段权限拒绝的组件只回滚该字段并进 rejected，整批仍成功 ——
     * 用户界面上这些组件本应已禁用，走到这里是并发改权限的边界情况。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveValues(Long fileId, String userId, Map<String, Object> body) {
        FileLibrary file = requireFile(fileId);
        if (!miniOfficeService.hasEditPermission(fileId, userId)) {
            throw new ServiceException("没有编辑该文件的权限", 403);
        }
        if (body == null) {
            throw new ServiceException("请求体不能为空", 400);
        }
        // values 缺失时若按「空数组」处理会返回 saved=true 但什么也没写，前端会误判成功
        if (!(body.get("values") instanceof List<?> rawValues)) {
            throw new ServiceException("values 不能为空", 400);
        }
        List<Map<String, Object>> values = asMapList(rawValues);
        if (values.size() != rawValues.size()) {
            throw new ServiceException("values 每项必须是对象", 400);
        }
        if (values.size() > MAX_VALUES) {
            throw new ServiceException("写入字段数量超出上限 " + MAX_VALUES, 400);
        }
        Integer versionNum = toInteger(body.get("versionNum"));
        if (versionNum == null) {
            throw new ServiceException("versionNum 不能为空", 400);
        }
        if (file.getVersionNum() != null && !file.getVersionNum().equals(versionNum)) {
            throw new ServiceException("文档已被他人修改", 409);
        }
        String tableName = publisher.tableName(fileId);
        if (!publisher.tableExists(tableName)) {
            throw new ServiceException(MSG_NOT_PUBLISHED, 400);
        }
        Map<String, Object> doc = publisher.findDoc(fileId);
        Map<String, String> componentTypes = snapshotTypes(doc);
        if (componentTypes.isEmpty()) {
            // 登记行被人工清空/历史脏数据：退回当前解析结果，不阻断保存
            for (OaQuireDocxParser.Component c : loadParsed(file, userId).components()) {
                componentTypes.put(c.getComponentId(), c.getType());
            }
        }

        String stepId = normalizeStepId(stringValue(body.get("stepId")));
        String instId = normalizeInstId(stringValue(body.get("instId")));
        String definitionId = normalizeDefinitionId(stringValue(body.get("definitionId")));
        Integer procVersion = toInteger(body.get("procVersion"));
        Set<String> writable = fieldPermService.writableIds(fileId, definitionId,
                procVersion == null ? 0 : procVersion, stepId);

        Map<String, Object> columns = new LinkedHashMap<>();
        List<String> rejected = new ArrayList<>();
        for (Map<String, Object> value : values) {
            String componentId = value == null ? null : stringValue(value.get("componentId"));
            if (componentId == null || componentId.isBlank()) {
                continue;
            }
            // 格式非法说明是构造请求（注入/脚本），直接 400；格式合法但未发布则属于并发编辑，忽略即可
            if (!COMPONENT_ID_PATTERN.matcher(componentId).matches()) {
                throw new ServiceException("组件 ID 不合法", 400);
            }
            String type = componentTypes.get(componentId);
            String column = OaQuireValueCodec.columnName(componentId);
            if (type == null || !COLUMN_PATTERN.matcher(column).matches()) {
                log.warn("[OaQuire] 忽略未发布的组件值: fileId={}, componentId={}", fileId, componentId);
                continue;
            }
            if (writable != null && !writable.contains(componentId)) {
                rejected.add(componentId);
                continue;
            }
            columns.put(column, OaQuireValueCodec.toColumnValue(type, value.get("value"), componentId));
        }

        int rowCount = columns.isEmpty() ? 0 : upsertValues(tableName, instId, stepId, fileId, userId, columns);
        if (!rejected.isEmpty()) {
            log.info("[OaQuire] 部分字段因权限被拒绝: fileId={}, stepId={}, rejected={}", fileId, stepId, rejected);
        }
        Map<String, Object> result = new LinkedHashMap<>(4);
        result.put("saved", true);
        result.put("rowCount", rowCount);
        result.put("rejected", rejected);
        return result;
    }

    // ==================== 契约 §5.7 读值 ====================

    /** 从三列视图读值（报表与表单模式共用同一口径） */
    public Map<String, Object> readValues(Long fileId, String userId, String instId, String stepId) {
        requireFile(fileId);
        requireView(fileId, userId);
        String viewName = publisher.viewName(fileId);
        if (!publisher.viewExists(viewName)) {
            throw new ServiceException(MSG_NOT_PUBLISHED, 400);
        }
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT component_id, component_label, component_value FROM " + quoteIdent(viewName)
                        + " WHERE inst_id = ? AND step_id = ? ORDER BY ordinal_",
                normalizeInstId(instId), normalizeStepId(stepId));
        List<Map<String, Object>> values = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = new LinkedHashMap<>(4);
            item.put("componentId", row.get("component_id"));
            item.put("componentLabel", row.get("component_label"));
            item.put("componentValue", row.get("component_value"));
            values.add(item);
        }
        return Map.of("rows", values);
    }

    // ==================== 契约 §5.8 / §5.9 密码 ====================

    /** 设置编辑密码：只存 PBKDF2 哈希，可重复设置（覆盖） */
    public Map<String, Object> setPassword(Long fileId, String userId, String password) {
        requireFile(fileId);
        if (!miniOfficeService.hasEditPermission(fileId, userId)) {
            throw new ServiceException("没有编辑该文件的权限", 403);
        }
        if (password == null || password.length() < MIN_PASSWORD || password.length() > MAX_PASSWORD) {
            throw new ServiceException("密码长度需为 " + MIN_PASSWORD + "~" + MAX_PASSWORD + " 位", 400);
        }
        OaQuireEditTokenService.PasswordHash hash = editTokenService.hashPassword(password);
        publisher.savePassword(fileId, hash.hash(), hash.salt(), hash.iterations(), userId);
        log.info("[OaQuire] 设置编辑密码成功: fileId={}", fileId);
        return Map.of("ok", true);
    }

    /** 解锁：校验密码 → 签发 1800 秒编辑令牌；失败计数超限返回 429 */
    public Map<String, Object> unlock(Long fileId, String userId, String password) {
        requireFile(fileId);
        requireView(fileId, userId);
        // 先限流再算哈希：PBKDF2 是 CPU 密集操作，不能让暴力尝试无限消耗
        editTokenService.assertUnlockAllowed(fileId, userId);
        Map<String, Object> doc = publisher.findDoc(fileId);
        if (doc == null || doc.get("pwd_hash") == null || String.valueOf(doc.get("pwd_hash")).isBlank()) {
            throw new ServiceException("该文档未设置编辑密码", 400);
        }
        Integer iterations = doc.get("pwd_iter") instanceof Number n ? n.intValue() : null;
        if (!editTokenService.verifyPassword(password, String.valueOf(doc.get("pwd_hash")),
                String.valueOf(doc.get("pwd_salt")), iterations)) {
            editTokenService.recordUnlockFailure(fileId, userId);
            throw new ServiceException("密码不正确", 401);
        }
        editTokenService.clearUnlockFailures(fileId, userId);
        OaQuireEditTokenService.Token token = editTokenService.issue(fileId, userId);
        return Map.of("editToken", token.editToken(), "expiresIn", token.expiresIn());
    }

    // ==================== 内部实现 ====================

    /**
     * 解析文档（带缓存）。
     *
     * <p>缓存键只带 versionNum：文件被覆盖保存后版本必然变化；发布时由 {@link #publish} 主动清。
     * 缓存条目超过上限时整表清空，避免无界增长。</p>
     */
    private OaQuireDocxParser.ParsedDocument loadParsed(FileLibrary file, String userId) {
        long now = System.currentTimeMillis();
        int version = file.getVersionNum() == null ? 0 : file.getVersionNum();
        CachedDocument cached = documentCache.get(file.getId());
        if (cached != null && cached.version == version && now - cached.loadedAt < CACHE_TTL_MS) {
            return cached.parsed;
        }
        Map<String, Object> document = readDocument(file.getId(), userId);
        byte[] content = (byte[]) document.get("content");
        OaQuireDocxParser.ParsedDocument parsed = parser.parse(content);
        if (documentCache.size() >= MAX_CACHE_ENTRIES) {
            documentCache.clear();
        }
        documentCache.put(file.getId(), new CachedDocument(version, now, parsed));
        return parsed;
    }

    /** 读文件字节：存在性、读权限、物理文件缺失校验统一走既有打开链路 */
    private Map<String, Object> readDocument(Long fileId, String userId) {
        return miniOfficeService.readDocument(fileId, userId);
    }

    /**
     * 发布快照里的 id → type。
     *
     * <p>以快照为准而不是当前文档：值要写进的列是发布时建的列，
     * 文档刚新增但未发布的组件不在快照里，直接忽略即可。</p>
     */
    private static Map<String, String> snapshotTypes(Map<String, Object> doc) {
        Map<String, String> types = new LinkedHashMap<>();
        if (doc == null || doc.get("column_json") == null) {
            return types;
        }
        try {
            List<Map<String, Object>> snapshot = MAPPER.readValue(
                    String.valueOf(doc.get("column_json")), SNAPSHOT_TYPE);
            for (Map<String, Object> item : snapshot) {
                Object id = item.get("componentId");
                Object type = item.get("type");
                if (id != null && type != null) {
                    types.put(String.valueOf(id), String.valueOf(type));
                }
            }
        } catch (Exception e) {
            log.warn("[OaQuire] 字段快照解析失败，按当前文档解析: err={}", e.getMessage());
        }
        return types;
    }

    /**
     * UPSERT 一行值。
     *
     * <p>冲突目标固定 (inst_id, step_id)，与建表时的 UNIQUE 约束一一对应；只更新本次提交的列，
     * 没提交的列保持原值（表单模式可能只改当前环节可见的字段）。</p>
     *
     * <p>tenant_id 必须显式写：物理表默认值恒为 000000，JdbcTemplate 又绕开了
     * MyBatis 租户拦截器，不显式传会把其它租户的数据记到 0 租户下。</p>
     */
    private int upsertValues(String tableName, String instId, String stepId, Long fileId,
                             String userId, Map<String, Object> columns) {
        StringBuilder sql = new StringBuilder(160 + columns.size() * 48);
        sql.append("INSERT INTO ").append(quoteIdent(tableName))
                .append(" (id, inst_id, step_id, form_key, form_version, create_by, update_by, tenant_id");
        for (String column : columns.keySet()) {
            sql.append(", ").append(quoteIdent(column));
        }
        sql.append(") VALUES (?, ?, ?, ?, ?, ?, ?, ?");
        for (int i = 0; i < columns.size(); i++) {
            sql.append(", ?");
        }
        sql.append(") ON CONFLICT (inst_id, step_id) DO UPDATE SET update_by = EXCLUDED.update_by, ")
                .append("update_time = CURRENT_TIMESTAMP");
        for (String column : columns.keySet()) {
            sql.append(", ").append(quoteIdent(column)).append(" = EXCLUDED.").append(quoteIdent(column));
        }

        List<Object> args = new ArrayList<>(8 + columns.size());
        args.add(IdUtil.getSnowflakeNextId());
        args.add(instId);
        args.add(stepId);
        args.add(OaQuireSchemaPublisher.formKey(fileId));
        args.add(1);
        args.add(userId);
        args.add(userId);
        args.add(tenantId());
        args.addAll(columns.values());
        return jdbcTemplate.update(sql.toString(), args.toArray());
    }

    private FileLibrary requireFile(Long fileId) {
        if (fileId == null) {
            throw new ServiceException("fileId 不能为空", 400);
        }
        return fileManagerRepository.findById(fileId)
                .orElseThrow(() -> new ServiceException("文件不存在", 404));
    }

    private void requireView(Long fileId, String userId) {
        if (!miniOfficeService.hasViewPermission(fileId, userId)) {
            throw new ServiceException("无该文档的填写权限", 403);
        }
    }

    /** 步骤 ID：缺省 _doc，长度收敛到 64（物理表 step_id 的上限） */
    private static String normalizeStepId(String stepId) {
        if (stepId == null || stepId.isBlank()) {
            return DEFAULT_STEP_ID;
        }
        String s = stepId.trim();
        return s.length() > 64 ? s.substring(0, 64) : s;
    }

    /** 实例 ID：缺省 0（独立文档），长度收敛到 64 */
    private static String normalizeInstId(String instId) {
        if (instId == null || instId.isBlank()) {
            return DEFAULT_INST_ID;
        }
        String s = instId.trim();
        return s.length() > 64 ? s.substring(0, 64) : s;
    }

    /** 流程定义 ID：库里是 VARCHAR(64)，前端可能传数字，统一成字符串 */
    private static String normalizeDefinitionId(String definitionId) {
        if (definitionId == null || definitionId.isBlank()) {
            return "0";
        }
        String s = definitionId.trim();
        return s.length() > 64 ? s.substring(0, 64) : s;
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

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> asMapList(Object value) {
        if (value instanceof List<?> list) {
            List<Map<String, Object>> result = new ArrayList<>(list.size());
            for (Object item : list) {
                if (item instanceof Map<?, ?> map) {
                    result.add((Map<String, Object>) map);
                }
            }
            return result;
        }
        return List.of();
    }

    private static String tenantId() {
        String tenantId = LoginHelper.getTenantId();
        return tenantId == null || tenantId.isBlank() ? "000000" : tenantId;
    }

    private static String quoteIdent(String ident) {
        return "\"" + ident.replace("\"", "\"\"") + "\"";
    }

    /** 解析缓存条目（不可变） */
    private static final class CachedDocument {
        private final int version;
        private final long loadedAt;
        private final OaQuireDocxParser.ParsedDocument parsed;

        private CachedDocument(int version, long loadedAt, OaQuireDocxParser.ParsedDocument parsed) {
            this.version = version;
            this.loadedAt = loadedAt;
            this.parsed = parsed;
        }
    }
}
