package org.flowengine.superform.application;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.form.application.formdata.FormDataSaveService;
import org.flowengine.form.application.formdata.FormTableManagerService;
import org.flowengine.superform.application.form.SuperFormFieldIndex;
import org.flowengine.superform.application.table.SuperFormColumnCache;
import org.flowengine.superform.application.table.SuperFormTableDataService;
import org.flowengine.superform.application.table.SuperFormTableSchemaService;
import org.flowengine.superform.domain.model.entity.SuperFormConfig;
import org.flowengine.superform.domain.model.entity.SuperFormInstance;
import org.flowengine.superform.domain.model.entity.SuperFormInstanceRecord;
import org.flowengine.superform.domain.model.entity.SuperFormTableDef;
import org.flowengine.superform.domain.repository.SuperFormConfigRepository;
import org.flowengine.superform.domain.repository.SuperFormInstanceRecordRepository;
import org.flowengine.superform.domain.repository.SuperFormInstanceRepository;
import org.flowengine.superform.domain.repository.SuperFormInstanceShareRepository;
import org.flowengine.superform.domain.repository.SuperFormTableDefRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 超级表单实例应用服务（DDD Application 层）
 * <p>
 * 编排「配置 → 实例」的落地：主表表单数据写进 formDesign 既有物理表（复用 save-standalone），
 * 超级表格的行表按绑定关系建出来，各业务 tab 的记录写进各自域并登记关联。
 * <p>
 * 职责边界：具体业务规则（标题取值、折叠字段、bizKey 约定）在本类；
 * 跨域写入的具体动作交给各自域的服务，本类只负责编排顺序与失败回滚。
 *
 * 20261108-chenweihua：新增超级表单实例应用服务。
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class SuperFormInstanceApplicationService {

    /** 实例主表表单数据的业务键前缀：superform:{instanceId} */
    private static final String BIZ_KEY_PREFIX = "superform:";

    /** 主表表单的 formKey 前缀（与 formDesign 的 fd_{formId} 规则一致） */
    private static final String FORM_KEY_PREFIX = "fd_";

    /** 主表物理表的业务键列名 */
    private static final String BIZ_KEY_COLUMN = "biz_key";

    /** 物理表业务列前缀：列名 = f_ + 字段ID（与 formDesign 的列前缀规则一致） */
    private static final String COLUMN_PREFIX = "f_";

    /** 字段级搜索参数前缀：search_ + 物理列名 */
    private static final String SEARCH_PARAM_PREFIX = "search_";

    /** 搜索命中上限：物理表上的动态列没有索引兜底，扫描必须封顶 */
    private static final int SEARCH_HIT_LIMIT = 1000;

    /** 每页默认条数 */
    private static final int DEFAULT_PAGE_SIZE = 10;

    /** 每页最大条数：分页必须有上限 */
    private static final int MAX_PAGE_SIZE = 200;

    /**
     * 字段 ID 白名单正则。
     * <p>
     * 字段 ID 会拼进物理列名，必须先过这一关——否则配置里的脏值能变成 SQL 片段。
     */
    private static final Pattern FIELD_ID_PATTERN = Pattern.compile("^[a-zA-Z_][a-zA-Z0-9_]{0,40}$");

    private final SuperFormConfigRepository superFormConfigRepository;
    private final SuperFormInstanceRepository superFormInstanceRepository;
    private final SuperFormInstanceRecordRepository superFormInstanceRecordRepository;
    private final SuperFormInstanceShareRepository superFormInstanceShareRepository;
    private final SuperFormTableDefRepository superFormTableDefRepository;
    private final SuperFormTableSchemaService tableSchemaService;
    /** 动态物理表的取数入口（超级表格行与主表表单行都在这里拼 SQL） */
    private final SuperFormTableDataService superFormTableDataService;
    /** 物理表列名缓存（pg_catalog 查询结果，带 TTL 与手动刷新） */
    private final SuperFormColumnCache superFormColumnCache;
    private final SuperFormCollaborationService collaborationService;
    private final FormDataSaveService formDataSaveService;
    /** 主表物理表名解析（物理表由 formDesign 域按 formKey + 版本维护） */
    private final FormTableManagerService formTableManagerService;
    private final ObjectMapper objectMapper;
    private final org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    /**
     * 分页查询实例列表
     * <p>
     * 业务字段的值不在实例表里，而在主表表单的物理表（fe_frm_*）上，
     * 所以字段级搜索只能先在物理表筛出命中的 biz_key，再让实例分页限定在这批 biz_key 内。
     * <p>
     * 物理表一轮最多查两次：有搜索条件时一次查完「命中的 biz_key + 业务列值」，
     * 无搜索条件时按本页 biz_key 一次批量取列值——任何情况下都不逐行回读（N+1）。
     *
     * @param searchParams 全部请求参数；形如 {@code search_f_xxx} 的键是字段级搜索条件
     */
    public IPage<Map<String, Object>> selectPage(Integer pageNum, Integer pageSize, Long configId, String title,
                                                 Map<String, String> searchParams) {
        return selectPage(pageNum, pageSize, configId, title, searchParams, null);
    }

    /**
     * 分页查询实例列表（支持「分享给我的」范围）
     *
     * @param view "shared" 表示只查分享给当前用户的实例；为空表示全部
     */
    public IPage<Map<String, Object>> selectPage(Integer pageNum, Integer pageSize, Long configId, String title,
                                                 Map<String, String> searchParams, String view) {
        int safePageNum = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int safePageSize = pageSize == null || pageSize < 1 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);

        // 20261108-chenweihua：被分享人可以阅读实例，列表页要能筛出「分享给我的」
        List<Long> sharedInstanceIds = null;
        if ("shared".equalsIgnoreCase(StringUtils.trim(view == null ? null : view))) {
            sharedInstanceIds = superFormInstanceShareRepository.selectInstanceIdsByUserId(LoginHelper.getUserIdStr());
            if (sharedInstanceIds.isEmpty()) {
                return emptyPage(safePageNum, safePageSize);
            }
        }

        SuperFormConfig config = configId == null ? null : superFormConfigRepository.selectById(configId);
        SuperFormFieldIndex index = fieldIndexOf(config);
        String tableName = resolveMainTableName(config);
        // 只认物理表里真实存在的列：配置里的字段可能还没在物理表建过列
        Set<String> existing = tableName == null ? Set.of() : existingColumns(tableName);
        List<Map<String, Object>> columns = tableName == null ? List.of()
                : retainExisting(resolveColumns(index, config.getListField()), existing);
        List<Map<String, Object>> searchFields = tableName == null ? List.of()
                : retainExisting(resolveColumns(index, config.getSearchField()), existing);
        Map<String, String> conditions = resolveSearchConditions(columns, searchFields, searchParams);

        // 有搜索条件：先在物理表筛出命中的业务键，顺带把业务列值一起取回
        Map<String, Map<String, Object>> rowValues = new HashMap<>();
        List<String> bizKeys = null;
        if (!conditions.isEmpty()) {
            if (tableName == null) {
                return emptyPage(safePageNum, safePageSize);
            }
            List<Map<String, Object>> matched = queryMainFormRows(tableName, columns, conditions, null);
            bizKeys = matched.stream()
                    .map(row -> toText(row.get(BIZ_KEY_COLUMN)))
                    .filter(Objects::nonNull)
                    .distinct()
                    .toList();
            if (bizKeys.isEmpty()) {
                return emptyPage(safePageNum, safePageSize);
            }
            rowValues = indexRowsByBizKey(matched);
        }

        Page<SuperFormInstance> page = new Page<>(safePageNum, safePageSize);
        IPage<SuperFormInstance> instancePage = superFormInstanceRepository.selectPage(page, configId, title, bizKeys,
                sharedInstanceIds);
        List<SuperFormInstance> instances = instancePage.getRecords();

        // 无搜索条件：按本页业务键批量取业务列值
        if (conditions.isEmpty() && tableName != null && !columns.isEmpty() && !instances.isEmpty()) {
            List<String> pageBizKeys = instances.stream()
                    .map(SuperFormInstance::getBizKey)
                    .filter(StringUtils::isNotBlank)
                    .distinct()
                    .toList();
            if (!pageBizKeys.isEmpty()) {
                rowValues = indexRowsByBizKey(queryMainFormRows(tableName, columns, Map.of(), pageBizKeys));
            }
        }

        Page<Map<String, Object>> result = new Page<>(safePageNum, safePageSize);
        result.setTotal(instancePage.getTotal());
        result.setRecords(buildRows(instances, columns, rowValues, resolveConfigs(instances, config)));
        return result;
    }

    /**
     * 列表页的列与搜索项定义。
     * <p>
     * prop 是主表物理表的真实列名（f_ + 字段ID），label 是配置里存的控件标题——
     * 前端据此渲染表格列与搜索项，不必再回查表单设计。
     */
    public Map<String, Object> listMeta(Long configId) {
        SuperFormConfig config = superFormConfigRepository.selectById(configId);
        if (config == null) {
            throw new ServiceException("超级表单配置不存在或已被删除");
        }
        SuperFormFieldIndex index = fieldIndexOf(config);
        String tableName = resolveMainTableName(config);
        // 只认物理表里真实存在的列：list-meta 与列表行的列集合必须一致，
        // 否则前端会渲染一个永远没有值的列
        Set<String> existing = tableName == null ? Set.of() : existingColumns(tableName);
        Map<String, Object> meta = new java.util.LinkedHashMap<>(4);
        meta.put("configId", String.valueOf(configId));
        meta.put("configName", config.getConfigName());
        meta.put("columns", tableName == null ? List.of()
                : retainExisting(resolveColumns(index, config.getListField()), existing));
        meta.put("searchFields", tableName == null ? List.of()
                : retainExisting(resolveColumns(index, config.getSearchField()), existing));
        return meta;
    }

    /**
     * 刷新物理表列名缓存。
     * <p>
     * 20261110-chenweihua：列名来自 pg_catalog 并带 5 分钟缓存，
     * 表单里新增字段后，物理表要等保存数据时才建列，
     * 用户不想干等 5 分钟 —— 这里提供手动失效入口：
     * 失效后立刻重查并返回最新的列与搜索项，前端刷新即可看到新列。
     *
     * @param configId 配置 ID
     * @return 刷新后的列与搜索项定义（结构同 list-meta）
     */
    public Map<String, Object> refreshColumns(Long configId) {
        SuperFormConfig config = configId == null ? null : superFormConfigRepository.selectById(configId);
        if (config == null) {
            throw new ServiceException("超级表单配置不存在或已被删除");
        }
        String mainTable = resolveMainTableName(config);
        if (mainTable != null) {
            superFormColumnCache.invalidate(mainTable);
        }
        // 超级表格的物理表也一起失效：它们的列同样是保存时才补的
        for (Long tableConfigId : parseTableIds(config.getTableId())) {
            superFormColumnCache.invalidate(requireTableDef(tableConfigId).getTableName());
        }
        return listMeta(configId);
    }

    /**
     * 实例详情
     * <p>
     * 同时返回配置信息、主表表单内容与数据、tab 定义，供前端一次性渲染详情页。
     * <p>
     * 20261108-chenweihua：额外返回协作相关信息（权限、标题栏开关、评论开关与标签、
     * 负责人与协作人），前端据此渲染标题栏的按钮与评论区；并顺手记一条「访问」日志。
     */
    public Map<String, Object> detail(Long instanceId) {
        SuperFormInstance instance = requireInstance(instanceId);
        SuperFormConfig config = superFormConfigRepository.selectById(instance.getConfigId());

        Map<String, Object> result = new java.util.LinkedHashMap<>(12);
        result.put("instance", instance);
        result.put("config", config);
        result.put("mainFormContent", resolveMainFormContent(config));
        result.put("mainFormData", resolveMainFormData(config, instance));
        result.put("tabs", resolveTabs(config));
        result.put("records", superFormInstanceRecordRepository.selectByInstanceId(instanceId));
        result.put("permissions", collaborationService.permissions(instance));
        result.put("showTitle", config == null || !"0".equals(config.getShowTitle()));
        result.put("commentEnabled", config == null || !"0".equals(config.getCommentEnabled()));
        result.put("commentTags", splitTags(config == null ? null : config.getCommentTags()));
        result.put("ownerId", instance.getOwnerId());
        result.put("collaboratorIds", splitTags(instance.getCollaboratorIds()));
        result.put("shares", collaborationService.shares(instanceId));
        // 访问记录：谁在什么时候打开过这个实例
        collaborationService.writeLog(instanceId, "view", "instance", String.valueOf(instanceId),
                instance.getTitle(), null);
        return result;
    }

    /** 逗号分隔的名单拆成列表（去空白、去空项） */
    private List<String> splitTags(String text) {
        if (StringUtils.isBlank(text)) {
            return List.of();
        }
        return Arrays.stream(text.split(","))
                .map(String::trim)
                .filter(StringUtils::isNotBlank)
                .distinct()
                .toList();
    }

    /**
     * 新建实例
     * <p>
     * 顺序：先写主表表单数据（拿到 biz_key），再落实例表，最后建 tab 物理表与关联记录。
     * 任一步失败整体回滚——半截实例（数据写了但实例表没有记录）在业务上无法解释。
     *
     * @param configId    配置ID
     * @param mainFormData 主表表单字段值（key 为 form-create 的 field 名）
     * @param tabRecords  各业务 tab 的新建记录：[{bizType, bizId}]
     */
    @Transactional(rollbackFor = Exception.class)
    public Long insert(Long configId, Map<String, Object> mainFormData, List<Map<String, String>> tabRecords) {
        SuperFormConfig config = requireConfig(configId);
        if (StringUtils.isBlank(config.getMainFormId() == null ? null : String.valueOf(config.getMainFormId()))) {
            throw new ServiceException("该配置未绑定主表表单，无法创建实例");
        }

        // 实例ID先定下来：bizKey 由它派生，两处必须一致
        long instanceId = com.baomidou.mybatisplus.core.toolkit.IdWorker.getId();
        String bizKey = BIZ_KEY_PREFIX + instanceId;

        // ① 主表表单数据：复用 formDesign 的物理表与独立保存能力
        FormDataSaveService.SaveResult saveResult = formDataSaveService.saveStandalone(
                formKeyOf(config.getMainFormId()), formVersionOf(config.getMainFormId()),
                mainFormData, true, LoginHelper.getUserIdStr(), bizKey);
        if (!saveResult.success) {
            throw new ServiceException("主表表单数据保存失败：" + saveResult.error);
        }

        // ② 实例主表
        SuperFormInstance instance = new SuperFormInstance()
                .setId(instanceId)
                .setConfigId(configId)
                .setBizKey(bizKey)
                .setTitle(resolveTitle(config, mainFormData))
                .setStatus("0")
                // 20261108-chenweihua：负责人默认是创建人（配置里指定了默认负责人才用它），
                // 协作人默认取配置里的名单
                .setOwnerId(StringUtils.isNotBlank(config.getDefaultOwner())
                        ? config.getDefaultOwner().trim()
                        : LoginHelper.getUserIdStr())
                .setCollaboratorIds(config.getDefaultCollaborator())
                .setCreateBy(LoginHelper.getUserIdStr())
                .setCreateTime(LocalDateTime.now())
                .setUpdateBy(LoginHelper.getUserIdStr())
                .setUpdateTime(LocalDateTime.now())
                .setDelFlag("0");
        superFormInstanceRepository.insert(instance);

        // ③ 超级表格：固化列定义快照并建出专属物理表
        ensureTablesOf(config);

        // ④ tab 业务记录关联
        saveRecords(instanceId, tabRecords);

        return instanceId;
    }

    /**
     * 修改实例
     * <p>
     * 只改主表表单数据与标题；tab 记录不动（各自 tab 有独立的增删改入口）。
     * <p>
     * 20261108-chenweihua：只有创建人与负责人能编辑主表表单，并自动记一条编辑日志。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(Long instanceId, Map<String, Object> mainFormData) {
        SuperFormInstance instance = requireInstance(instanceId);
        collaborationService.requireEditable(instance);
        SuperFormConfig config = superFormConfigRepository.selectById(instance.getConfigId());
        if (config == null) {
            throw new ServiceException("实例所属的配置不存在或已被删除");
        }

        FormDataSaveService.SaveResult saveResult = formDataSaveService.saveStandalone(
                formKeyOf(config.getMainFormId()), formVersionOf(config.getMainFormId()),
                mainFormData, true, LoginHelper.getUserIdStr(), instance.getBizKey());
        if (!saveResult.success) {
            throw new ServiceException("主表表单数据保存失败：" + saveResult.error);
        }

        instance.setTitle(resolveTitle(config, mainFormData))
                .setUpdateBy(LoginHelper.getUserIdStr())
                .setUpdateTime(LocalDateTime.now());
        superFormInstanceRepository.updateById(instance);
        collaborationService.writeLog(instanceId, "update", "main", String.valueOf(instanceId),
                instance.getTitle(), "编辑主表表单");
    }

    /**
     * 批量删除实例
     * <p>
     * 只删实例与其关联记录；超级表格的行数据保留——物理表是按配置（表格）维度共享的，
     * 删实例时连带删行会误伤同一配置下的其它实例。
     * <p>
     * 20261109-chenweihua：删之前逐个校验删除权限（仅创建人或负责人）。
     * 之前只校验「实例存在」，等于任何登录用户都能删掉别人的实例。
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的实例");
        }
        for (Long id : ids) {
            collaborationService.requireManageable(requireInstance(id));
        }
        superFormInstanceRecordRepository.deleteByInstanceIds(ids);
        superFormInstanceRepository.deleteByIds(ids);
    }

    /**
     * 取实例，不存在则抛错
     */
    public SuperFormInstance requireInstance(Long instanceId) {
        SuperFormInstance instance = superFormInstanceRepository.selectById(instanceId);
        if (instance == null) {
            throw new ServiceException("超级表单实例不存在或已被删除");
        }
        return instance;
    }

    /**
     * 取配置，不存在或已停用则抛错
     */
    public SuperFormConfig requireConfig(Long configId) {
        if (configId == null) {
            throw new ServiceException("请选择超级表单配置");
        }
        SuperFormConfig config = superFormConfigRepository.selectById(configId);
        if (config == null) {
            throw new ServiceException("超级表单配置不存在或已被删除");
        }
        if ("1".equals(config.getStatus())) {
            throw new ServiceException("该超级表单配置已停用，无法创建实例");
        }
        return config;
    }

    /**
     * 超级表格定义：取快照，没有就现场固化一份并建表。
     * <p>
     * 快照只在第一次固化，之后不再从 avue 配置重新解析——已建实例的列不跟着 avue 配置变。
     */
    @Transactional(rollbackFor = Exception.class)
    public SuperFormTableDef requireTableDef(Long configId) {
        SuperFormTableDef def = superFormTableDefRepository.selectByConfigId(configId);
        if (def != null) {
            ensurePhysicalTable(def);
            return def;
        }
        List<SuperFormTableSchemaService.ColumnDef> columns = tableSchemaService.resolveColumns(configId);
        String tableName = tableSchemaService.tableNameOf(configId);
        SuperFormTableDef entity = new SuperFormTableDef()
                .setId(com.baomidou.mybatisplus.core.toolkit.IdWorker.getId())
                .setConfigId(configId)
                .setTableName(tableName)
                .setColumnJson(tableSchemaService.writeColumns(columns))
                .setStatus("0")
                .setCreateBy(LoginHelper.getUserIdStr())
                .setCreateTime(LocalDateTime.now())
                .setUpdateBy(LoginHelper.getUserIdStr())
                .setUpdateTime(LocalDateTime.now())
                .setDelFlag("0");
        superFormTableDefRepository.insert(entity);
        tableSchemaService.ensureTable(tableName, columns);
        return entity;
    }

    /** 物理表兜底创建（快照已存在但表被误删时自愈） */
    private void ensurePhysicalTable(SuperFormTableDef def) {
        List<SuperFormTableSchemaService.ColumnDef> columns = tableSchemaService.readColumns(def.getColumnJson());
        if (!columns.isEmpty()) {
            tableSchemaService.ensureTable(def.getTableName(), columns);
        }
    }

    /** 按配置里的绑定表格清单建表 */
    private void ensureTablesOf(SuperFormConfig config) {
        for (Long tableConfigId : parseTableIds(config.getTableId())) {
            requireTableDef(tableConfigId);
        }
    }

    /**
     * 标题取值：取配置里的标题字段值，无值时回落为配置名称。
     * <p>
     * 配置里存的是**控件标题**（如「子表单」），不是 form-create 的字段 ID，
     * 所以要先用表单规则把标题翻译成字段 ID，再去表单值里取值。
     * <p>
     * 取不到（字段没填、标题没匹配上、值是对象或数组）时回落配置名——
     * 实例标题是给人看的，不能出现 "[object Object]" 这种东西。
     */
    private String resolveTitle(SuperFormConfig config, Map<String, Object> mainFormData) {
        String titleField = config.getTitleField();
        if (StringUtils.isNotBlank(titleField) && mainFormData != null && !mainFormData.isEmpty()) {
            String field = fieldIndexOf(config).fieldOf(titleField.trim());
            if (field == null) {
                // 兼容配置里直接写字段 ID 的情况
                field = titleField.trim();
            }
            Object value = findValue(mainFormData, field, 0);
            if (value instanceof CharSequence || value instanceof Number || value instanceof Boolean) {
                String text = value.toString().trim();
                if (!text.isEmpty()) {
                    return text;
                }
            }
        }
        return config.getConfigName();
    }

    /** 主表表单的字段索引（标题 → 字段 ID），按实例所属配置解析 */
    private SuperFormFieldIndex fieldIndexOf(SuperFormConfig config) {
        Object content = resolveMainFormContent(config);
        return SuperFormFieldIndex.parse(content == null ? null : content.toString(), objectMapper);
    }

    /**
     * 在表单值里找字段对应的值。
     * <p>
     * 表单值是按字段 ID 平铺的，但 group 的子字段值嵌在 group 的对象里，
     * 所以这里最多递归三层去找。
     */
    @SuppressWarnings("unchecked")
    private Object findValue(Map<String, Object> formData, String field, int depth) {
        if (formData == null || field == null || depth > 3) {
            return null;
        }
        Object direct = formData.get(field);
        if (direct != null) {
            return direct;
        }
        for (Object value : formData.values()) {
            if (value instanceof Map<?, ?> map) {
                Object nested = findValue((Map<String, Object>) map, field, depth + 1);
                if (nested != null) {
                    return nested;
                }
            }
        }
        return null;
    }

    /** 主表表单的 formContent（form-create 的 rule/options），供前端渲染 */
    private Object resolveMainFormContent(SuperFormConfig config) {
        if (config == null || config.getMainFormId() == null) {
            return null;
        }
        // 直接读 form_design_content：表单内容归 formDesign 域管，
        // form-api 层的 FormDesignApplicationService 在应用层不可见（反向依赖）。
        List<String> contents = jdbcTemplate.queryForList(
                "SELECT form_content FROM form_design_content"
                        + " WHERE form_id = ? AND form_version = ? AND del_flag = 0"
                        + " ORDER BY form_version DESC LIMIT 1",
                String.class, config.getMainFormId(), formVersionOf(config.getMainFormId()));
        return contents.isEmpty() ? null : contents.get(0);
    }

    /** 主表表单的当前数据（按实例的 bizKey 回读） */
    private Map<String, Object> resolveMainFormData(SuperFormConfig config, SuperFormInstance instance) {
        if (config == null || config.getMainFormId() == null || StringUtils.isBlank(instance.getBizKey())) {
            return Map.of();
        }
        return formDataSaveService.loadStandalone(formKeyOf(config.getMainFormId()),
                formVersionOf(config.getMainFormId()), instance.getBizKey());
    }

    /**
     * tab 定义：表格 tab 来自绑定表格清单，业务 tab 来自绑定业务清单。
     */
    private List<Map<String, Object>> resolveTabs(SuperFormConfig config) {
        List<Map<String, Object>> tabs = new ArrayList<>();
        if (config == null) {
            return tabs;
        }
        for (Long tableConfigId : parseTableIds(config.getTableId())) {
            Map<String, Object> tab = new java.util.LinkedHashMap<>(4);
            tab.put("type", "table");
            tab.put("configId", String.valueOf(tableConfigId));
            tabs.add(tab);
        }
        for (String bizType : parseBizTypes(config.getBindBusiness())) {
            Map<String, Object> tab = new java.util.LinkedHashMap<>(4);
            tab.put("type", bizType);
            tab.put("configId", null);
            tabs.add(tab);
        }
        return tabs;
    }

    /** 写入 tab 业务记录关联 */
    private void saveRecords(Long instanceId, List<Map<String, String>> tabRecords) {
        if (tabRecords == null || tabRecords.isEmpty()) {
            return;
        }
        List<SuperFormInstanceRecord> entities = new ArrayList<>(tabRecords.size());
        for (Map<String, String> record : tabRecords) {
            if (record == null) {
                continue;
            }
            String bizType = record.get("bizType");
            String bizId = record.get("bizId");
            if (StringUtils.isBlank(bizType) || StringUtils.isBlank(bizId)) {
                continue;
            }
            entities.add(new SuperFormInstanceRecord()
                    .setId(com.baomidou.mybatisplus.core.toolkit.IdWorker.getId())
                    .setInstanceId(instanceId)
                    .setBizType(bizType.trim())
                    .setBizId(bizId.trim())
                    .setCreateBy(LoginHelper.getUserIdStr())
                    .setCreateTime(LocalDateTime.now())
                    .setDelFlag("0"));
        }
        if (!entities.isEmpty()) {
            superFormInstanceRecordRepository.insertBatch(entities);
        }
    }

    /**
     * 把配置里的控件标题列表翻译成物理列定义。
     * <p>
     * 解析不到字段（标题在表单里已不存在）就跳过——宁可少一列，
     * 也不能拼出物理表里根本不存在的列名。
     * <p>
     * 20261110-chenweihua：**密码类字段直接剔除**。
     * 配置里把「密码输入框」勾成列表列/搜索项后，实例列表会明文展示口令、
     * 而且能按口令搜索——业务上不需要，只会把口令摊开。
     * 物理列与数据照旧保留，只是不再暴露到列表与搜索。
     */
    private List<Map<String, Object>> resolveColumns(SuperFormFieldIndex index, String spec) {
        List<Map<String, Object>> columns = new ArrayList<>();
        if (index == null || StringUtils.isBlank(spec)) {
            return columns;
        }
        Set<String> props = new LinkedHashSet<>();
        for (String part : spec.split(",")) {
            String title = part.trim();
            if (title.isEmpty()) {
                continue;
            }
            String field = index.fieldOf(title);
            if (field == null || !FIELD_ID_PATTERN.matcher(field).matches()) {
                continue;
            }
            if (index.isPasswordField(field)) {
                continue;
            }
            String prop = COLUMN_PREFIX + field;
            if (!props.add(prop)) {
                continue;
            }
            Map<String, Object> column = new java.util.LinkedHashMap<>(3);
            column.put("prop", prop);
            column.put("label", title);
            column.put("type", "text");
            columns.add(column);
        }
        return columns;
    }

    /**
     * 主表物理表实际存在的列名。
     * <p>
     * 物理表是数据保存时才建列的：配置里选中的字段可能还没在物理表里落过列，
     * 直接拼进 SQL 会让整个列表 500。
     * <p>
     * 20261110-chenweihua：列名查询走 {@link SuperFormColumnCache}（带缓存 + 可手动刷新），
     * 避免每次列表查询都打 pg_catalog。
     */
    private Set<String> existingColumns(String tableName) {
        return superFormColumnCache.columnsOf(tableName);
    }

    /** 只保留物理表里真实存在的列 */
    private List<Map<String, Object>> retainExisting(List<Map<String, Object>> columns, Set<String> existing) {
        if (columns.isEmpty() || existing.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> retained = new ArrayList<>(columns.size());
        for (Map<String, Object> column : columns) {
            if (existing.contains((String) column.get("prop"))) {
                retained.add(column);
            }
        }
        return retained;
    }

    /**
     * 收集字段级搜索条件。
     * <p>
     * 列名必须落在「列表字段 + 搜索字段」解析出的物理列白名单里，白名单外一律忽略——
     * 用户传进来的键绝不能拼进 SQL。
     */
    private Map<String, String> resolveSearchConditions(List<Map<String, Object>> columns,
                                                        List<Map<String, Object>> searchFields,
                                                        Map<String, String> searchParams) {
        Map<String, String> conditions = new java.util.LinkedHashMap<>();
        if (searchParams == null || searchParams.isEmpty()) {
            return conditions;
        }
        Set<String> allowed = new LinkedHashSet<>();
        for (Map<String, Object> column : columns) {
            allowed.add((String) column.get("prop"));
        }
        for (Map<String, Object> column : searchFields) {
            allowed.add((String) column.get("prop"));
        }
        for (Map.Entry<String, String> entry : searchParams.entrySet()) {
            String key = entry.getKey();
            if (key == null || !key.startsWith(SEARCH_PARAM_PREFIX)) {
                continue;
            }
            String column = key.substring(SEARCH_PARAM_PREFIX.length());
            if (!allowed.contains(column)) {
                log.warn("[SuperFormInstance] 忽略不在白名单内的搜索列: {}", column);
                continue;
            }
            String value = entry.getValue();
            if (StringUtils.isBlank(value)) {
                continue;
            }
            conditions.put(column, value.trim());
        }
        return conditions;
    }

    /**
     * 主表表单的物理表名。
     * <p>
     * 配置没绑主表表单、或该表单还没建过物理表时返回 null——
     * 此时列表退化成「只有标题列」，不报错。
     */
    private String resolveMainTableName(SuperFormConfig config) {
        if (config == null || config.getMainFormId() == null) {
            return null;
        }
        return formTableManagerService.getTableName(formKeyOf(config.getMainFormId()),
                formVersionOf(config.getMainFormId()));
    }

    /**
     * 读主表物理表。
     * <p>
     * 20261109-chenweihua：SQL 拼装下沉到 {@link SuperFormTableDataService} ——
     * 动态表（表名、列名运行期确定）的取数逻辑是这个模块唯一的入口，
     * 散在两个服务里迟早会改歪一边。
     * <p>
     * bizKeys 为 null 表示按搜索条件扫描（带上限），非空表示按业务键批量取值。
     */
    private List<Map<String, Object>> queryMainFormRows(String tableName, List<Map<String, Object>> columns,
                                                        Map<String, String> conditions, List<String> bizKeys) {
        List<String> columnNames = new ArrayList<>(columns.size());
        for (Map<String, Object> column : columns) {
            columnNames.add((String) column.get("prop"));
        }
        return superFormTableDataService.queryRows(tableName, columnNames, conditions, bizKeys, SEARCH_HIT_LIMIT);
    }

    /** 物理表行按业务键建索引，供实例行取值 */
    private Map<String, Map<String, Object>> indexRowsByBizKey(List<Map<String, Object>> rows) {
        Map<String, Map<String, Object>> index = new HashMap<>(rows.size());
        for (Map<String, Object> row : rows) {
            String bizKey = toText(row.get(BIZ_KEY_COLUMN));
            if (bizKey != null) {
                index.put(bizKey, row);
            }
        }
        return index;
    }

    /**
     * 组装列表行。
     * <p>
     * 主键用字符串下发：雪花 ID 用 Number 传输必然丢精度。
     */
    private List<Map<String, Object>> buildRows(List<SuperFormInstance> instances, List<Map<String, Object>> columns,
                                                Map<String, Map<String, Object>> rowValues,
                                                Map<Long, SuperFormConfig> configs) {
        List<Map<String, Object>> rows = new ArrayList<>(instances.size());
        for (SuperFormInstance instance : instances) {
            Map<String, Object> row = new java.util.LinkedHashMap<>(7 + columns.size());
            row.put("id", String.valueOf(instance.getId()));
            row.put("title", instance.getTitle());
            SuperFormConfig config = configs.get(instance.getConfigId());
            row.put("configName", config == null ? null : config.getConfigName());
            // 主表单ID：超级表单只是把普通 formDesign 表单包了一层，流程「步骤设置」绑定超级表单后
            // 需要按主表单ID 调 /admin/formDesign/getFormFields 拉字段列表（与常规表单完全一致）
            row.put("mainFormId", config == null || config.getMainFormId() == null
                    ? null : String.valueOf(config.getMainFormId()));
            row.put("createBy", instance.getCreateBy());
            row.put("createTime", instance.getCreateTime());
            row.put("updateTime", instance.getUpdateTime());
            Map<String, Object> values = rowValues.get(instance.getBizKey());
            for (Map<String, Object> column : columns) {
                String prop = (String) column.get("prop");
                Object value = values == null ? null : values.get(prop);
                row.put(prop, value == null ? null : toText(value));
            }
            rows.add(row);
        }
        return rows;
    }

    /**
     * 行上的配置信息（配置名 + 主表单ID）。
     * <p>
     * 指定了配置ID时直接用它；没指定时页面可能跨配置，按本页出现的配置ID批量取一次，
     * 不逐行查（N+1）。除了配置名，还要带上主表单ID，供流程「步骤设置」绑定超级表单后
     * 拉取主表单的字段列表（超级表单与常规表单字段定义完全一致）。
     */
    private Map<Long, SuperFormConfig> resolveConfigs(List<SuperFormInstance> instances, SuperFormConfig config) {
        Map<Long, SuperFormConfig> configs = new HashMap<>();
        if (config != null) {
            configs.put(config.getId(), config);
            return configs;
        }
        List<Long> configIds = instances.stream()
                .map(SuperFormInstance::getConfigId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (configIds.isEmpty()) {
            return configs;
        }
        for (SuperFormConfig item : superFormConfigRepository.selectByIds(configIds)) {
            configs.put(item.getId(), item);
        }
        return configs;
    }

    /** 空结果页 */
    private IPage<Map<String, Object>> emptyPage(int pageNum, int pageSize) {
        Page<Map<String, Object>> page = new Page<>(pageNum, pageSize);
        page.setTotal(0L);
        page.setRecords(List.of());
        return page;
    }

    private String toText(Object value) {
        return value == null ? null : value.toString();
    }

    /** 解析绑定表格ID列表（逗号分隔） */
    public List<Long> parseTableIds(String tableId) {
        List<Long> ids = new ArrayList<>();
        if (StringUtils.isBlank(tableId)) {
            return ids;
        }
        for (String part : tableId.split(",")) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            try {
                ids.add(Long.valueOf(trimmed));
            } catch (NumberFormatException e) {
                log.warn("[SuperFormInstance] 忽略非法的表格配置ID: {}", trimmed);
            }
        }
        return ids;
    }

    /** 解析绑定业务类型（逗号分隔） */
    public List<String> parseBizTypes(String bindBusiness) {
        List<String> types = new ArrayList<>();
        if (StringUtils.isBlank(bindBusiness)) {
            return types;
        }
        for (String part : bindBusiness.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                types.add(trimmed);
            }
        }
        return types;
    }

    /** 主表表单的 formKey：fd_{formId} */
    public String formKeyOf(Integer mainFormId) {
        return FORM_KEY_PREFIX + mainFormId;
    }

    /** 主表表单版本：默认 1（与 formDesign 的初始版本一致） */
    public Integer formVersionOf(Integer mainFormId) {
        return 1;
    }
}
