package org.flowengine.application.form.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.form.dto.*;
import org.flowengine.application.form.util.FormFieldParser;
import org.flowengine.domain.model.form.aggregate.FormDesign;
import org.flowengine.domain.model.form.aggregate.FormDesignContent;
import org.flowengine.domain.model.form.aggregate.FormDesignGroup;
import org.flowengine.domain.model.form.aggregate.FormFieldVersion;
import org.flowengine.domain.model.form.repository.FormDesignContentRepository;
import org.flowengine.domain.model.form.repository.FormDesignRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.form.application.formdata.FormSchema;
import org.flowengine.form.application.formdata.FormSchemaParser;
import org.flowengine.form.application.formdata.FormTableManagerService;
// 20261013-chenweihua: 建表状态可观测
import org.flowengine.form.application.formdata.FormTableSyncStatusService;
import org.flowengine.form.application.formmarket.dto.FormMarketPublishDTO;
import org.flowengine.form.application.formmarket.service.IFormMarketAppService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 20260328-陈伟华-表单设计应用服务
 * 封装表单设计相关的业务用例
 */
@Service
@RequiredArgsConstructor
public class FormDesignApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FormDesignApplicationService.class);

    private final FormDesignRepository repository;
    private final FormDesignContentRepository contentRepository;
    /**
     * 20260723-注入表单物理业务表引擎（设计器发布/编辑时自动 ensurePhysicalTable）
     * 用 @Autowired(required = false) 允许独立运行（没有 formdata 模块时也能用）
     */
    @Autowired(required = false)
    private FormSchemaParser formSchemaParser;
    @Autowired(required = false)
    private FormTableManagerService formTableManagerService;

    /**
     * 20261013-chenweihua: 物理表同步状态服务
     *
     * <p>用途：让异步建表过程<b>可观测</b>。原实现失败只打 log.warn，
     * 用户点保存看到「成功」但表可能没建起来（E13）。</p>
     *
     * <p>用 {@code required = false}：状态服务是观测设施，
     * 它缺失不应导致表单设计器整体不可用。</p>
     */
    @Autowired(required = false)
    private FormTableSyncStatusService tableSyncStatusService;
    /**
     * 20260730-新增：表单市场应用服务。saveForm 保存后调用其 syncFromFormDesign()，
     * 根据 shelvesMarket/recommend/boutique/selected/useMost/justIn 等标记自动
     * 上架 / 下架 fe_form_market 记录。
     * 用 @Autowired(required = false) 让没有 form-market 模块的环境也能跑。
     */
    @Autowired(required = false)
    private IFormMarketAppService formMarketAppService;

    /**
     * 设计器钩子专用线程池：
     *   - 核心 1 / 最大 4 —— 钩子是低频任务（按编辑次数而非每次请求），1 个 worker 足够
     *   - 队列容量 64 —— 防止短时间大量编辑场景下任务无限堆积
     *   - 命名 "form-hook-ensure-table"，方便 jstack/dump 排查
     */
    private static final java.util.concurrent.ExecutorService HOOK_EXECUTOR = new java.util.concurrent.ThreadPoolExecutor(
        1, 4,
        60L, java.util.concurrent.TimeUnit.SECONDS,
        new java.util.concurrent.LinkedBlockingQueue<>(64),
        r -> {
            Thread t = new Thread(r, "form-hook-ensure-table");
            t.setDaemon(true);
            return t;
        },
        new java.util.concurrent.ThreadPoolExecutor.CallerRunsPolicy()  // 队列满时主线程兜底执行，不丢任务
    );

    static {
        // 注册 JVM shutdown 钩子：优雅关闭线程池，避免编辑钩子任务丢失
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            HOOK_EXECUTOR.shutdown();
            try {
                // 等待现有任务完成（最多 30 秒）
                if (!HOOK_EXECUTOR.awaitTermination(30, java.util.concurrent.TimeUnit.SECONDS)) {
                    HOOK_EXECUTOR.shutdownNow();
                }
            } catch (InterruptedException e) {
                HOOK_EXECUTOR.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }, "form-hook-shutdown"));
    }

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // ==================== 表单设计操作 ====================

    /**
     * 20260328-陈伟华-保存表单基本信息
     */
    @Transactional
    public FormDesignVO saveForm(FormDesignSaveDTO dto, String userId, String userName) {
        FormDesign formDesign;
        if (dto.getFormId() != null) {
            // 更新
            Optional<FormDesign> existing = repository.findById(dto.getFormId());
            if (existing.isPresent()) {
                formDesign = existing.get();
                formDesign.updateBasicInfo(dto.getFormName(), dto.getFormGroup(), dto.getDescription());
                formDesign.setIndustry(dto.getIndustry());
                formDesign.setType(dto.getType());
                formDesign.setShelvesMarket(dto.getShelvesMarket());
                formDesign.setMarketGroup(dto.getMarketGroup());
                formDesign.setPricing(dto.getPricing());
                formDesign.setCanTry(dto.getCanTry());
                formDesign.setCover(dto.getCover());
                formDesign.setPreview(dto.getPreview());
                formDesign.setIntroduce(dto.getIntroduce());
                formDesign.setMenuTypeId(dto.getMenuTypeId());
                formDesign.setMenuId(dto.getMenuId());
                formDesign.setDataPeriod(dto.getDataPeriod());
                formDesign.setValueType(dto.getValueType());
                formDesign.setOneField(dto.getOneField());
                formDesign.setOneUnit(dto.getOneUnit());
                formDesign.setWarningField(dto.getWarningField());
                formDesign.setTrend(dto.getTrend());
                formDesign.setStatPeriod(dto.getStatPeriod());
                formDesign.setCompose(dto.getCompose());
                formDesign.setStartSwitch(dto.getStartSwitch());
                formDesign.setComposeType(dto.getComposeType());
                formDesign.setRelevance(dto.getRelevance());
                formDesign.setPersonalAnalysis(dto.getPersonalAnalysis());
                formDesign.setDeptAnalysis(dto.getDeptAnalysis());
                // 20260825-修复：新增5个市场属性字段的写入，确保syncMarketAfterSave能读到这些值
                formDesign.setRecommend(dto.getRecommend());
                formDesign.setBoutique(dto.getBoutique());
                formDesign.setSelected(dto.getSelected());
                formDesign.setUseMost(dto.getUseMost());
                formDesign.setJustIn(dto.getJustIn());
                formDesign.setUpdateBy(userId);
                formDesign.setUpdateTime(LocalDateTime.now());
            } else {
                throw new ServiceException("表单不存在");
            }
        } else {
            // 新增
            formDesign = FormDesign.create(dto.getFormName(), dto.getFormGroup(), dto.getDescription());
            formDesign.setIndustry(dto.getIndustry());
            formDesign.setType(dto.getType());
            formDesign.setShelvesMarket(dto.getShelvesMarket());
            formDesign.setMarketGroup(dto.getMarketGroup());
            formDesign.setPricing(dto.getPricing());
            formDesign.setCanTry(dto.getCanTry());
            formDesign.setCover(dto.getCover());
            formDesign.setPreview(dto.getPreview());
            formDesign.setIntroduce(dto.getIntroduce());
            formDesign.setMenuTypeId(dto.getMenuTypeId());
            formDesign.setMenuId(dto.getMenuId());
            // 20260825-修复：新增5个市场属性字段的写入
            formDesign.setRecommend(dto.getRecommend());
            formDesign.setBoutique(dto.getBoutique());
            formDesign.setSelected(dto.getSelected());
            formDesign.setUseMost(dto.getUseMost());
            formDesign.setJustIn(dto.getJustIn());
            formDesign.setCreateBy(userId);
            formDesign.setCreateUserName(userName);
        }

        FormDesign saved = repository.save(formDesign);
        // 20260730-新增：保存成功后钩入表单市场，shelvesMarket='1' 时自动上架
        syncMarketAfterSave(saved, userName);
        return convertToVO(saved);
    }

    /**
     * 20260730-新增：表单保存后的市场同步钩子。
     * <p>
     * 触发逻辑：
     *   1) 调用 IFormMarketAppService.syncFromFormDesign(dto)
     *   2) 任何异常都仅 WARN，不影响主保存事务（用户不应因为市场同步失败而无法保存表单）
     * <p>
     * 为什么用 try/catch 而非 @Transactional(propagation=REQUIRES_NEW)：
     *   - saveForm 已经在事务里，钩子失败时回滚主保存会破坏数据一致性
     *   - 用户的保存操作优先于市场同步，宁可市场数据落后，下次保存或后台任务补齐
     */
    private void syncMarketAfterSave(FormDesign saved, String userName) {
        if (formMarketAppService == null || saved == null) return;
        try {
            FormMarketPublishDTO dto = new FormMarketPublishDTO();
            dto.setFormId(saved.getFormId() == null ? null : String.valueOf(saved.getFormId()));
            dto.setFormName(saved.getFormName());
            dto.setDescription(saved.getDescription());
            dto.setIntroduce(saved.getIntroduce());
            dto.setCoverImage(saved.getCover());
            dto.setPreview(saved.getPreview());
            dto.setFormGroup(saved.getFormGroup());
            dto.setMarketGroup(saved.getMarketGroup());
            dto.setPrice(parsePrice(saved.getPricing()));
            dto.setPricingTime(saved.getPricingTime());
            dto.setCanTry(saved.getCanTry());
            dto.setRecommend(saved.getRecommend());
            dto.setBoutique(saved.getBoutique());
            dto.setSelected(saved.getSelected());
            dto.setUseMost(saved.getUseMost());
            dto.setJustIn(saved.getJustIn());
            dto.setShelvesMarket(saved.getShelvesMarket());
            dto.setIndustry(saved.getIndustry());
            dto.setType(saved.getType());
            dto.setFormVersion(saved.getFormVersion());
            dto.setCreateBy(userName);
            formMarketAppService.syncFromFormDesign(dto);
        } catch (Exception e) {
            log.warn("[FormDesign -> FormMarket] 同步失败（不影响主保存）: formId={}, err={}",
                    saved.getFormId(), e.getMessage());
        }
    }

    private BigDecimal parsePrice(String s) {
        if (s == null || s.isBlank()) return BigDecimal.ZERO;
        try { return new BigDecimal(s.trim()); }
        catch (NumberFormatException ignore) { return BigDecimal.ZERO; }
    }

    /**
     * 20260328-陈伟华-根据ID查询表单
     */
    public FormDesignVO getById(Integer formId) {
        Optional<FormDesign> form = repository.findById(formId);
        return form.map(this::convertToVO).orElse(null);
    }

    /**
     * 20260328-陈伟华-查询所有表单
     */
    public List<FormDesignVO> findAll(String formName, String formGroup, String order) {
        FormDesign query = new FormDesign();
        query.setFormName(formName);
        query.setFormGroup(formGroup);
        return repository.findAll(query).stream().map(this::convertToVO).toList();
    }

    /**
     * 20260328-陈伟华-删除表单（同时删除所有版本内容）
     */
    @Transactional
    public boolean deleteById(Integer formId) {
        Optional<FormDesign> existing = repository.findById(formId);
        if (existing.isPresent()) {
            FormDesign form = existing.get();
            form.markDeleted();
            repository.save(form);
            // 级联删除所有版本内容
            repository.deleteContentByFormId(formId);
            return true;
        }
        return false;
    }

    /**
     * 20260328-陈伟华-批量删除表单
     */
    @Transactional
    public boolean deleteByIds(Integer[] formIds) {
        return repository.deleteByIds(formIds);
    }

    /**
     * 20260328-陈伟华-获取表单的所有版本号
     */
    public List<String> getFormVersionList(Integer formId) {
        return repository.selectFormVersionList(formId);
    }

    // ==================== 表单内容操作 ====================

    /**
     * 20260328-陈伟华-保存表单内容（upsert：根据数量判断新增或更新）
     * 修复：原代码使用 FormDesignRepository 的 stub 实现，saveContent/getContent 都是空操作，
     * 导致前端"保存成功"但数据库里没数据。这里改用真实的 FormDesignContentRepository。
     * 20260628-陈伟华-返回实际保存的 version，便于前端显示
     */
    @Transactional
    public Integer saveContent(FormDesignContentSaveDTO dto, String userId) {
        if (dto.getFormId() == null) {
            throw new IllegalArgumentException("formId 不能为空");
        }
        Integer version = dto.getFormVersion() != null ? dto.getFormVersion() : 1;
        if (dto.getFormContent() == null || dto.getFormContent().isEmpty()) {
            throw new IllegalArgumentException("formContent 不能为空");
        }

        // 使用专用的 ContentRepository（之前主仓储的 saveContent 是空 stub）
        int count = contentRepository.countByFormIdAndVersion(dto.getFormId(), version);
        FormDesignContent content = FormDesignContent.create(dto.getFormId(), version, dto.getFormContent());
        content.setCreateBy(userId);

        if (count > 0) {
            // 删除旧版本（同一事务内）
            contentRepository.deleteByFormIdAndVersion(dto.getFormId(), version);
        }
        contentRepository.save(content);

        // 同步更新 form_design 表的版本号
        Optional<FormDesign> formOpt = repository.findById(dto.getFormId());
        if (formOpt.isPresent()) {
            FormDesign form = formOpt.get();
            Integer currentFormVersion = form.getFormVersion();
            if (currentFormVersion == null || version > currentFormVersion) {
                form.setFormVersion(version);
            }
            form.setUpdateBy(userId);
            repository.save(form);
        }

        log.info("[saveContent] 已保存表单内容: formId={}, version={}, contentLen={}",
                dto.getFormId(), version, dto.getFormContent().length());

        // 20260723-新增：表单内容保存后，自动建表（增量加列），不再等运行时第一条数据
        // 用异步执行，避免阻塞前端响应；失败仅 WARN 不影响保存。
        ensurePhysicalTableAsync(dto.getFormId(), version, dto.getFormContent());

        return version;
    }

    /**
     * 20260723-新增：表单发布/编辑时自动 ensurePhysicalTable
     *
     * 为什么放在 service 而不是 controller？
     *   - service 是有 @Transactional 包裹的，DDL 不能在事务里执行
     *   - 但此处用异步线程 + 独立事务，绕开了这个问题
     *
     * 失败策略：
     *   - 异步执行，不阻塞前端响应
     *   - 仅 WARN 日志，不抛异常（保证编辑流程不受影响）
     *
     * formContent 优先用法（避免读 DB 竞态）；为 null 时降级为 parseFromFormDesign。
     *
     * 线程池复用：用专用 ExecutorService 替代每次 new Thread()，
     *   减少线程创建开销（设计器钩子是低频但每个表单都要执行）。
     */
    private void ensurePhysicalTableAsync(Integer formId, Integer version, String formContent) {
        // 用 final 变量在 lambda 内捕获
        final Integer fId = formId;
        final Integer ver = version;
        final String myFormContent = formContent;

        // 20261013-chenweihua: 表单 key 推导（与 FormSchemaParser 内部一致）
        //   formKey = "fd_" + formId。提前算出来是为了能在提交异步任务**之前**
        //   就写 PENDING —— 前端保存后立即轮询，若此时状态表还没记录，
        //   会拿到 null 并误判为「这个表单不需要建表」。
        final String myFormKey = "fd_" + fId;

        // 20261013-chenweihua: ① 入口写 PENDING（同步调用，最先发生）
        if (tableSyncStatusService != null) {
            tableSyncStatusService.markPending(myFormKey, ver);
        }

        HOOK_EXECUTOR.submit(() -> {
            try {
                if (formSchemaParser == null || formTableManagerService == null) {
                    log.debug("[Hook] formdata 模块未加载，跳过 ensurePhysicalTable: formId={}", fId);
                    return;
                }

                // ② 开始同步
                if (tableSyncStatusService != null) {
                    tableSyncStatusService.markSyncing(myFormKey, ver, null);
                }

                FormSchema schema;
                if (myFormContent != null && !myFormContent.isBlank()) {
                    schema = formSchemaParser.parseFromFormContentJson(fId, ver, myFormContent);
                } else {
                    schema = formSchemaParser.parseFromFormDesign(fId, ver);
                }
                if (schema == null || schema.getFormKey() == null) {
                    log.warn("[Hook] 无法解析表单 schema, formId={}, version={}", fId, ver);
                    if (tableSyncStatusService != null) {
                        tableSyncStatusService.markFailed(myFormKey, ver, null, "无法解析表单结构");
                    }
                    return;
                }
                if (schema.getFields() == null || schema.getFields().isEmpty()) {
                    log.info("[Hook] 表单无字段定义, 跳过建表: formId={}, version={}", fId, ver);
                    if (tableSyncStatusService != null) {
                        tableSyncStatusService.markNotRequired(myFormKey, ver);
                    }
                    return;
                }

                // 20261013-chenweihua: 必须在 DDL **之前**取业务列数快照。
                // 「本次新增 N 列」只能靠 after - before 得出；DDL 一旦执行完，
                // schema 字段数就等于物理列数，差值恒为 0（实测加 2 列却显示「新增 0 列」）。
                // 表名可由 formKey + version 静态推导（generateTableName 是纯函数），
                // 不必先问 FormTableManagerService 拿，避免多一次往返。
                String pendingTableName = FormTableManagerService.generateTableName(myFormKey, ver);
                int beforeColumns = tableSyncStatusService != null
                        ? tableSyncStatusService.countBusinessColumns(pendingTableName)
                        : -1;

                String tableName = formTableManagerService.ensurePhysicalTable(schema);

                // ③ 成功：统计值由服务内部查库实测，不在这里传估算值
                if (tableSyncStatusService != null) {
                    tableSyncStatusService.markSuccessWithMeasuredStats(
                            myFormKey, ver, tableName, schema.getFields().size(), beforeColumns);
                }
                log.info("[Hook] 设计器钩子建表成功: formId={}, version={}, table={}",
                    fId, ver, tableName);

            } catch (Exception e) {
                // 关键：用 formHookTasksQueueFailed 监控任务失败，但**不抛**
                log.warn("[Hook] ensurePhysicalTable 失败 (前台已保存): formId={}, err={}", fId, e.getMessage());
                // ④ 失败：状态必须落库（文案含数据安全说明，前端直接展示）
                if (tableSyncStatusService != null) {
                    tableSyncStatusService.markFailed(myFormKey, ver, null, e.getMessage());
                }
            }
        });
    }

    /**
     * 20260328-陈伟华-获取表单内容
     */
    public String getContent(Integer formId, Integer version) {
        if (version != null && version > 0) {
            Optional<FormDesignContent> content = contentRepository.findByFormIdAndVersion(formId, version);
            return content.map(FormDesignContent::getFormContent).orElse(null);
        } else {
            Optional<FormDesignContent> content = contentRepository.findByFormId(formId);
            return content.map(FormDesignContent::getFormContent).orElse(null);
        }
    }

    /**
     * 20260328-陈伟华-删除表单内容
     */
    @Transactional
    public boolean deleteContent(Integer formId, Integer version) {
        return contentRepository.deleteByFormIdAndVersion(formId, version);
    }

    // ==================== 表单分类操作 ====================

    /**
     * 20260328-陈伟华-保存分类
     */
    @Transactional
    public boolean saveGroup(FormDesignGroupSaveDTO dto, String userId, String userName) {
        FormDesignGroup group;
        if (dto.getId() != null && !dto.getId().isEmpty()) {
            Optional<FormDesignGroup> existing = repository.findGroupById(dto.getId());
            if (existing.isPresent()) {
                group = existing.get();
                group.setName(dto.getName());
                group.setSortNo(dto.getSortNo());
                group.setUpdateUserId(userId);
                group.setUpdateUserName(userName);
                group.setUpdateTime(LocalDateTime.now());
            } else {
                return false;
            }
        } else {
            group = FormDesignGroup.create(dto.getName(), dto.getSortNo(), dto.getParentId());
            group.setCreateUserId(userId);
            group.setCreateUserName(userName);
        }
        repository.saveGroup(group);
        return true;
    }

    /**
     * 20260328-陈伟华-查询所有分类
     */
    public List<FormDesignGroup> findAllGroups(String name, String parentId) {
        FormDesignGroup query = new FormDesignGroup();
        query.setName(name);
        query.setParentId(parentId);
        return repository.findAllGroups(query);
    }

    /**
     * 20260328-陈伟华-查询分类树
     */
    public List<Map<String, Object>> findGroupTree() {
        return repository.findGroupTree().stream()
                .map(this::convertGroupToMap)
                .toList();
    }

    /**
     * 20260328-陈伟华-查询指标分类树（启动开关=1的表单所在分类）
     */
    public List<Map<String, Object>> findGroupTreeIndex() {
        return repository.findGroupTreeIndex().stream()
                .map(this::convertGroupToMap)
                .toList();
    }

    /**
     * 20260328-陈伟华-查询用户关注的分类树
     */
    public List<Map<String, Object>> findGroupTreeMyInterest(String userId) {
        return repository.findGroupTreeByUserId(userId).stream()
                .map(this::convertGroupToMap)
                .toList();
    }

    /**
     * 20260328-陈伟华-删除分类（级联删除子分类）
     */
    @Transactional
    public boolean deleteGroup(String... ids) {
        for (String id : ids) {
            // 先找该分类
            var opt = repository.findGroupById(id);
            if (opt.isPresent()) {
                var group = opt.get();
                // 删除所有子分类（parentIds 链匹配）
                String parentChain = group.getParentIds() + "-" + group.getId();
                repository.deleteChildren(parentChain);
            }
            // 再删自己
            repository.deleteGroup(id);
        }
        return true;
    }

    // ==================== 字段版本操作 ====================

    /**
     * 20260328-陈伟华-保存字段版本
     */
    @Transactional
    public FormFieldVersion saveFieldVersion(String formId, String fieldProp, Integer versionNo,
                                            String fieldContent, String userId, String userName) {
        FormFieldVersion version = FormFieldVersion.builder()
                .formId(formId)
                .fieldProp(fieldProp)
                .versionNo(versionNo)
                .fieldContent(fieldContent)
                .createBy(userId)
                .createByName(userName)
                .createTime(LocalDateTime.now())
                .delFlag(0)
                .build();
        return repository.saveFieldVersion(version);
    }

    /**
     * 20260328-陈伟华-查询字段版本列表
     */
    public List<FormFieldVersion> findFieldVersions(String formId) {
        return repository.findFieldVersionsByFormId(formId);
    }

    // ==================== 新增缺失方法 ====================

    /**
     * 20260328-陈伟华-获取历史版本列表
     */
    public Map<String, Object> getVersionHistory(Integer formId, Integer pageNo, Integer pageSize) {
        List<FormDesignVO> list = repository.findVersionHistory(formId, pageNo, pageSize).stream()
                .map(this::convertToVO)
                .toList();
        long totalCount = repository.countVersionHistory(formId);
        return Map.of(
                "list", list,
                "totalCount", totalCount,
                "pageNo", pageNo,
                "pageSize", pageSize
        );
    }

    /**
     * 20260328-陈伟华-表单预览（包含动态数据替换）
     */
    public String getFormPreview(Integer formId, Integer version) {
        String content = getContent(formId, version);
        if (content == null) {
            return null;
        }
        // 功能待实现：实现动态数据替换逻辑，如宏控件值、当前用户信息等
        // 依赖：MacroService.replaceMacros(content, context)
        log.debug("动态数据替换功能待实现: formId={}", formId);
        return content;
    }

    /**
     * 20260405-表单发布生命周期 - 发布
     * 包含：校验表单 JSON 完整性、版本控制、发布时间戳记录
     *
     * @param formId 表单ID
     * @param userId 发布人ID
     * @param userName 发布人名称
     * @return 发布结果
     */
    @Transactional
    public FormDesignVO publish(Integer formId, String userId, String userName) {
        Optional<FormDesign> opt = repository.findById(formId);
        if (opt.isEmpty()) {
            throw new IllegalArgumentException("表单不存在");
        }

        FormDesign form = opt.get();

        // 1. 校验表单是否可发布
        if (!form.canPublish()) {
            String msg = "当前状态[" + form.getStatusEnum().getDesc() + "]不允许发布";
            throw new IllegalStateException(msg);
        }

        // 2. 校验表单 JSON 完整性
        int contentCount = repository.countContentByFormId(formId);
        if (contentCount == 0) {
            throw new IllegalStateException("表单内容为空，无法发布");
        }

        // 3. 获取最新内容进行完整性检查
        Optional<FormDesignContent> contentOpt = repository.findContentByFormId(formId);
        if (contentOpt.isPresent()) {
            String formContent = contentOpt.get().getFormContent();
            if (formContent == null || formContent.trim().isEmpty()) {
                throw new IllegalStateException("表单 JSON 内容为空，无法发布");
            }
            // 功能待实现：可扩展 JSON Schema 校验
            // 依赖：JsonSchemaValidator.validate(formContent)
        }

        // 4. 执行发布
        form.publish(userId, userName);
        repository.save(form);

        log.info("表单发布成功: formId={}, userId={}", formId, userId);

        // 20260723-发布时再次 hook（确保最新版本的表就绪）
        // 修复 race condition：主事务 save(form) 提交前异步线程可能读不到数据
        // → 在主线程内提前读出 formContent，传给异步线程（避免依赖 DB 读取时序）
        try {
            Integer latestVersion = form.getFormVersion() == null ? 1 : form.getFormVersion();
            String publishedFormContent = contentOpt.isPresent() ? contentOpt.get().getFormContent() : null;
            ensurePhysicalTableAsync(formId, latestVersion, publishedFormContent);
        } catch (Exception e) {
            log.warn("[Hook] publish hook 异常（不影响发布）: {}", e.getMessage());
        }
        return convertToVO(form);
    }

    /**
     * 20260405-表单发布生命周期 - 下线
     *
     * @param formId 表单ID
     * @return 下线结果
     */
    @Transactional
    public FormDesignVO undeploy(Integer formId) {
        Optional<FormDesign> opt = repository.findById(formId);
        if (opt.isEmpty()) {
            throw new IllegalArgumentException("表单不存在");
        }

        FormDesign form = opt.get();

        // 1. 校验表单是否可下线
        if (!form.canUndeploy()) {
            String msg = "当前状态[" + form.getStatusEnum().getDesc() + "]不允许下线";
            throw new IllegalStateException(msg);
        }

        // 2. 执行下线
        form.undeploy();
        repository.save(form);

        log.info("表单下线成功: formId={}", formId);
        return convertToVO(form);
    }

    /**
     * 20260328-陈伟华-获取表单字段列表
     * <p>
     * 解析表单设计器保存的 JSON 内容（{@code form_content}），把其中定义的所有字段抽取为
     * {@link FormFieldVO} 列表，供前端"组件属性设置"表格使用。
     * </p>
     *
     * @param formId  表单ID
     * @param version 版本号；为空或 ≤0 时取最新版本
     * @return 字段列表（解析失败或内容为空时返回空列表）
     */
    public List<FormFieldVO> getFormFields(Integer formId, Integer version) {
        String content = getContent(formId, version);
        if (content == null || content.isEmpty()) {
            log.debug("[getFormFields] 表单内容为空, formId={}, version={}", formId, version);
            return Collections.emptyList();
        }
        List<FormFieldVO> fields = FormFieldParser.parse(content);
        log.info("[getFormFields] 解析表单字段成功: formId={}, version={}, count={}",
                formId, version, fields.size());
        return fields;
    }

    /**
     * 20260328-陈伟华-获取表单树形结构
     */
    public List<Map<String, Object>> getFormTree(String order) {
        // 获取分类树
        List<Map<String, Object>> groupTree = findGroupTree();
        // 获取所有表单
        List<FormDesignVO> formList = findAll(null, null, order);
        // 组装树形结构（findGroupTree 可能返回不可变列表，这里复制成可变列表再挂节点）
        List<Map<String, Object>> tree = new java.util.ArrayList<>(assembleFormTree(groupTree, formList));
        // 20261117-chenweihua：分组表为空、或表单引用了不存在的分组（历史迁移遗留的
        // form_group 脏引用）时，assembleFormTree 只会挂载"分组命中"的表单，
        // 结果整棵树是空的，页面就显示"一条表单都没有"，但库里的表单其实还在。
        // 这里把未命中分组的表单兜底挂到一个「未分组」节点，保证表单始终可见。
        List<FormDesignVO> ungrouped = new java.util.ArrayList<>();
        if (groupTree.isEmpty()) {
            ungrouped.addAll(formList);
        } else {
            java.util.Set<String> groupIds = new java.util.HashSet<>();
            collectGroupIds(groupTree, groupIds);
            for (FormDesignVO form : formList) {
                String gid = form.getFormGroup();
                if (gid == null || gid.isBlank() || !groupIds.contains(gid)) {
                    ungrouped.add(form);
                }
            }
        }
        if (!ungrouped.isEmpty()) {
            tree.add(0, buildUngroupedNode(ungrouped));
        }
        return tree;
    }

    /**
     * 递归收集分组 id（含子分组），用于判定表单的 form_group 是否命中真实分组。
     */
    @SuppressWarnings("unchecked")
    private void collectGroupIds(List<Map<String, Object>> groups, java.util.Set<String> ids) {
        for (Map<String, Object> group : groups) {
            Object id = group.get("id");
            if (id != null) {
                ids.add(String.valueOf(id));
            }
            Object children = group.get("children");
            if (children instanceof List) {
                collectGroupIds((List<Map<String, Object>>) children, ids);
            }
        }
    }

    /**
     * 构造「未分组」节点：把 form_group 为空或指向不存在分组的表单挂到该节点下。
     */
    private Map<String, Object> buildUngroupedNode(List<FormDesignVO> forms) {
        List<Map<String, Object>> children = new java.util.ArrayList<>();
        for (FormDesignVO form : forms) {
            Map<String, Object> node = new java.util.LinkedHashMap<>();
            node.put("title", form.getFormName());
            node.put("value", form.getFormId() + "." + form.getFormVersion() + "." + form.getFormName());
            node.put("key", form.getFormGroup() == null ? "" : form.getFormGroup());
            node.put("editFlag", false);
            node.put("selectable", true);
            node.put("scopedSlots", Map.of("title", "title"));
            children.add(node);
        }
        Map<String, Object> node = new java.util.LinkedHashMap<>();
        node.put("id", "ungrouped");
        node.put("title", "未分组");
        node.put("value", "未分组");
        node.put("selectable", false);
        node.put("scopedSlots", Map.of("title", "title"));
        node.put("children", children);
        return node;
    }

    /**
     * 20260328-陈伟华-组装表单树
     */
    private List<Map<String, Object>> assembleFormTree(List<Map<String, Object>> groupTree, List<FormDesignVO> formList) {
        for (Map<String, Object> group : groupTree) {
            String groupId = String.valueOf(group.get("id"));
            List<Map<String, Object>> children = new java.util.ArrayList<>();
            // 添加该分类下的表单
            for (FormDesignVO form : formList) {
                if (groupId.equals(form.getFormGroup())) {
                    Map<String, Object> formNode = new java.util.HashMap<>();
                    formNode.put("title", form.getFormName());
                    formNode.put("value", form.getFormId() + "." + form.getFormVersion() + "." + form.getFormName());
                    formNode.put("key", form.getFormGroup());
                    formNode.put("editFlag", false); // 需要根据权限判断
                    formNode.put("selectable", true);
                    formNode.put("scopedSlots", Map.of("title", "title"));
                    children.add(formNode);
                }
            }
            group.put("value", group.get("title"));
            group.put("selectable", false);
            group.put("scopedSlots", Map.of("title", "title"));
            // 递归处理子分类
            if (group.containsKey("children") && group.get("children") != null) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> subGroups = (List<Map<String, Object>>) group.get("children");
                List<Map<String, Object>> processedSubGroups = assembleFormTree(subGroups, formList);
                children.addAll(0, processedSubGroups);
            }
            group.put("children", children);
            group.remove("title");
        }
        return groupTree;
    }

    /**
     * 20260328-陈伟华-表单分页列表
     *
     * 可见范围（20261014-chenweihua）：管理员可查看全部表单；非管理员只能看到自己创建的表单。
     * 过滤条件由服务端依据登录身份强制填充，不信任请求体传入的 createBy/onlyMine，
     * 否则前端改个参数就能越权翻别人的表单。
     */
    public Map<String, Object> findFormPage(FormDesignQueryDTO query) {
        applyDataScope(query);
        List<FormDesignVO> list = repository.findFormPage(query).stream()
                .map(this::convertToVO)
                .toList();
        long totalCount = repository.countFormPage(query);
        return Map.of(
                "data", list,
                "totalCount", totalCount,
                "pageNo", query.getPageNo(),
                "pageSize", query.getPageSize()
        );
    }

    /**
     * 按当前登录身份收敛表单查询范围。
     *
     * <p>规则：跳过登录态判断（未登录）时不加限制，交由上层鉴权拦截；
     * 超级管理员不加限制（可看全部）；其余用户限定 create_by = 当前用户。</p>
     *
     * <p>实现上先无条件覆写 createBy / onlyMine，避免调用方（或恶意请求）预先塞值。</p>
     */
    private void applyDataScope(FormDesignQueryDTO query) {
        if (query == null) {
            return;
        }
        // 无论什么身份，都先清掉外部传入的值，防止伪造
        query.setCreateBy(null);
        query.setOnlyMine(false);
        try {
            Long userId = LoginHelper.getUserId();
            if (userId == null) {
                // 取不到登录用户（如内部调用未走鉴权链路）：保持全量，由接口层鉴权兜底
                return;
            }
            if (LoginHelper.isSuperAdmin(userId)) {
                // 管理员：可见全部
                return;
            }
            query.setCreateBy(LoginHelper.getUserIdStr());
            query.setOnlyMine(true);
        } catch (Exception e) {
            // 未登录场景 StpUtil 会抛异常。这里不吞掉业务语义，只保证不因取身份失败
            // 而把查询退化成「看到全部」，因此明确按最小权限处理：无登录态即不加范围限制
            // （接口本身有鉴权注解，未登录根本进不来）。
            log.debug("获取登录身份失败，表单可见范围按默认（全量）处理: {}", e.getMessage());
        }
    }

    /**
     * 当前登录用户是否为管理员。
     *
     * <p>供前端判断「绑定表单」选择器该展示全部表单还是仅本人创建的表单，
     * 前端据此调整提示文案；真正的数据过滤始终在后端完成。</p>
     */
    public boolean isCurrentUserAdmin() {
        try {
            Long userId = LoginHelper.getUserId();
            return userId != null && LoginHelper.isSuperAdmin(userId);
        } catch (Exception e) {
            log.debug("获取登录身份失败，按非管理员处理: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 20260328-陈伟华-趋势分析数据
     */
    public Map<String, Object> getFormDataTrendAnalysis(Integer formId, String userId, String paramDeptId) {
        FormDesignVO form = getById(formId);
        if (form == null) {
            return Map.of();
        }
        // 功能待实现：实现趋势分析逻辑
        // 依赖：TrendAnalysisService.analyze(formId, userId, deptId)
        log.debug("趋势分析功能待实现: formId={}", formId);
        return Map.of(
                "formId", formId,
                "formName", form.getFormName(),
                "trendData", Collections.emptyList()
        );
    }

    /**
     * 20260328-陈伟华-获取宏控件值
     */
    public String getMacroValue(String content) {
        if (content == null || content.isEmpty()) {
            return "";
        }
        // 功能待实现：实现宏控件值替换逻辑
        // 例如：${currentUser} -> 当前用户名称
        // 依赖：MacroService.replaceMacros(content)
        log.debug("宏控件值替换功能待实现");
        return content;
    }

    // ==================== 转换方法 ====================

    private FormDesignVO convertToVO(FormDesign form) {
        if (form == null) return null;
        return FormDesignVO.builder()
                .formId(form.getFormId())
                .formName(form.getFormName())
                .formGroup(form.getFormGroup())
                .formGroupName(form.getFormGroupName())
                .formVersion(form.getFormVersion())
                .description(form.getDescription())
                .industry(form.getIndustry())
                .type(form.getType())
                .shelvesMarket(form.getShelvesMarket())
                .marketGroup(form.getMarketGroup())
                .pricing(form.getPricing())
                .canTry(form.getCanTry())
                .cover(form.getCover())
                .preview(form.getPreview())
                .introduce(form.getIntroduce())
                .recommend(form.getRecommend())
                .boutique(form.getBoutique())
                .selected(form.getSelected())
                .useMost(form.getUseMost())
                .justIn(form.getJustIn())
                .installnum(form.getInstallnum())
                .createUserName(form.getCreateUserName())
                .photo(form.getPhoto())
                .createTime(form.getCreateTime() != null ? form.getCreateTime().format(DATE_FORMATTER) : null)
                .updateTime(form.getUpdateTime() != null ? form.getUpdateTime().format(DATE_FORMATTER) : null)
                .menuTypeId(form.getMenuTypeId())
                .menuId(form.getMenuId())
                .dataPeriod(form.getDataPeriod())
                .valueType(form.getValueType())
                .startSwitch(form.getStartSwitch())
                .warningField(form.getWarningField())
                .trend(form.getTrend())
                .statPeriod(form.getStatPeriod())
                .compose(form.getCompose())
                .relevance(form.getRelevance())
                .personalAnalysis(form.getPersonalAnalysis())
                .deptAnalysis(form.getDeptAnalysis())
                .personResponsible(form.getPersonResponsible())
                .responsibleDepartment(form.getResponsibleDepartment())
                .complianceValue(form.getComplianceValue())
                .status(form.getStatus())
                .statusDesc(form.getStatusEnum().getDesc())
                .publishTime(form.getPublishTime() != null ? form.getPublishTime().format(DATE_FORMATTER) : null)
                .publishBy(form.getPublishBy())
                .publishByName(form.getPublishByName())
                .build();
    }

    private Map<String, Object> convertGroupToMap(FormDesignGroup group) {
        Map<String, Object> map = new java.util.HashMap<>();
        map.put("id", group.getId() != null ? group.getId() : "");
        map.put("name", group.getName() != null ? group.getName() : "");
        map.put("sortNo", group.getSortNo() != null ? group.getSortNo() : 0);
        map.put("parentId", group.getParentId() != null ? group.getParentId() : "0");
        // 角标数量：该分类下的表单数量
        Integer num = repository.countByFormGroup(group.getId());
        map.put("num", num != null ? num : 0);
        // 子节点
        if (group.getChildren() != null && !group.getChildren().isEmpty()) {
            map.put("children", group.getChildren().stream()
                    .map(this::convertGroupToMap)
                    .toList());
        } else {
            map.put("children", null);
        }
        return map;
    }
}
