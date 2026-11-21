package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.definition.SerialNumberApplicationService;
import org.flowengine.workflow.domain.model.definition.Category;
import org.flowengine.workflow.domain.model.definition.WorkNameConfig;
import org.flowengine.workflow.domain.model.definition.WorkflowModel;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.InstStep;
import org.flowengine.workflow.domain.model.instance.ProcessInstance;
import org.flowengine.workflow.domain.model.user.SysDept;
import org.flowengine.workflow.domain.model.user.SysUser;
import org.flowengine.workflow.domain.repository.CategoryRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
import org.flowengine.workflow.domain.repository.SysDeptRepository;
import org.flowengine.workflow.domain.repository.SysUserRepository;
import org.flowengine.workflow.domain.repository.WorkNameConfigRepository;
import org.flowengine.workflow.domain.repository.WorkflowModelRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 工作名称表达式运行时求值服务。
 * <p>
 * 20261121-chenweihua：「工作名称配置」弹窗（fe_wf_work_name_config）保存的表达式
 * 此前只存不用，流程发起后列表/详情仍显示定义名。本服务在两个时机把表达式求值成
 * 实际工作名称写回 fe_wf_inst_info.name：
 * <ol>
 *   <li>发起时（{@link #applyOnStart}）：解析日期时间 {Y}{M}{D}{H}{I}{S}、用户 {U}、
 *       角色 {R}、短/长部门 {SD}{LD}、业务名 {F}、分类名 {FS}、流水号 {RUN}、
 *       首步骤名 {FTN}、自动编号 {N}，并把「非表单占位符已解析」的表达式快照存入
 *       fe_wf_inst_info.work_name_expression（{N}/{RUN} 一次性取号后固化，重算不重复取号）；</li>
 *   <li>步骤表单保存后（{@link #refreshOnFormDataSaved}）：按快照补齐
 *       {stepId#formId#formVersion#fieldId} 表单字段占位符的实际值。</li>
 * </ol>
 * 表单字段占位符在弹窗插入时整体转大写，而实际 ID 是小写 hex，匹配一律忽略大小写。
 * 求值与发起/表单保存同事务：发起失败回滚时 {N} 编号一并回滚，不产生空号。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkNameEvaluationService {

    private final WorkNameConfigRepository workNameConfigRepository;
    private final InstInfoRepository instInfoRepository;
    private final ProcessInstanceRepository processInstanceRepository;
    private final SysUserRepository sysUserRepository;
    private final SysDeptRepository sysDeptRepository;
    private final WorkflowModelRepository workflowModelRepository;
    private final CategoryRepository categoryRepository;
    private final SerialNumberApplicationService serialNumberApplicationService;
    private final InstStepQueryRepository instStepQueryRepository;
    private final ObjectMapper objectMapper;

    /** 统一匹配 {xxx} 占位符：内容不含花括号；含 3 个 # 的是表单字段占位符，其余是上下文占位符 */
    private static final Pattern TOKEN_PATTERN = Pattern.compile("\\{([^{}]+)}");

    /**
     * 发起流程时求值工作名称（在首步骤初始化之后调用，{FTN} 依赖已回填的 current_step_name）。
     * <p>
     * 未配置表达式时直接返回，实例名保持发起人填写的标题，行为与改造前完全一致。
     *
     * @param instId    流程实例ID
     * @param starterId 发起人（内部渠道为 userId 数字串，外部渠道为登录名）
     */
    public void applyOnStart(String instId, String starterId) {
        InstInfo instInfo = findInstInfoBase(instId);
        if (instInfo == null) {
            return;
        }

        // 配置表 proc_id 存的是模型主键（弹窗 definitionId = fe_wf_model.id）。
        // 优先用发起链回填的 modelid；缺失（如首步骤初始化降级）时按 procKey 反查。
        String configKey = instInfo.getModelid();
        WorkflowModel model = null;
        if (configKey == null || configKey.isBlank() || configKey.contains(":")) {
            model = workflowModelRepository.findByModelKey(instInfo.getProcKey()).orElse(null);
            configKey = model != null && model.getId() != null ? String.valueOf(model.getId()) : null;
        }
        if (configKey == null) {
            return;
        }

        WorkNameConfig config = workNameConfigRepository.selectByProcId(configKey);
        if (config == null || config.getWorkNameExpression() == null || config.getWorkNameExpression().isBlank()) {
            return;
        }
        String expression = config.getWorkNameExpression();
        String upper = expression.toUpperCase();

        // {F}/{FS} 需要模型信息（业务名/分类ID），按需加载一次
        if (model == null && (upper.contains("{F}") || upper.contains("{FS}"))) {
            model = workflowModelRepository.findByModelKey(instInfo.getProcKey()).orElse(null);
        }

        // 第一遍：解析上下文占位符，表单字段占位符原样保留 → 得到实例级表达式快照
        String snapshot = resolveContextTokens(expression, upper, instInfo, config, configKey, starterId, model);
        // 第二遍：表单字段占位符按已保存的表单数据求值（发起时通常还没有值，渲染为空串）
        String displayName = resolveFormTokens(snapshot, instId);

        // 只更新 name / work_name_expression 两列（updateByInstId 为动态 SQL，null 字段跳过）；
        // 求值结果为空（如表达式只含尚未填写的表单字段）时保留发起人标题，避免列表出现空名。
        ProcessInstance update = ProcessInstance.builder()
                .id(instId)
                .workNameExpression(snapshot)
                .name(displayName.isBlank() ? null : displayName)
                .build();
        processInstanceRepository.update(update);
        log.info("工作名称表达式求值完成: instId={}, name={}", instId, displayName);
    }

    /**
     * 步骤表单数据保存后重算工作名称（补齐表单字段占位符）。
     * <p>
     * 快照中 {N}/{RUN}/日期/用户等已在发起时固化为字面量，这里只解析表单字段，
     * 不会重复取号，也不受提交时间影响。未配置表达式的实例直接返回。
     *
     * @param instId 流程实例ID
     */
    public void refreshOnFormDataSaved(String instId) {
        InstInfo instInfo = findInstInfoBase(instId);
        if (instInfo == null || instInfo.getWorkNameExpression() == null
                || instInfo.getWorkNameExpression().isBlank()) {
            return;
        }
        String displayName = resolveFormTokens(instInfo.getWorkNameExpression(), instId);
        // 无变化不写库（每次表单保存都会进来，避免无谓 UPDATE）
        if (displayName.isBlank() || displayName.equals(instInfo.getName())) {
            return;
        }
        processInstanceRepository.update(ProcessInstance.builder()
                .id(instId)
                .name(displayName)
                .build());
        log.info("表单保存后工作名称已刷新: instId={}, name={}", instId, displayName);
    }

    /**
     * 20261121-chenweihua：轻量读取实例基础列（性能优化）。
     * <p>
     * findByInstId 走 COLS_DETAIL，会连带读出 bpmn_xml_snapshot 与 6 个运行时快照
     * JSON 共 7 个大文本列；本服务只需要 name / work_name_expression / modelid /
     * proc_key / current_step_name / process_name 等小列。表单保存是高频路径，
     * 且绝大多数实例未配置表达式（读快照判空即返回），故复用 findByInstIds 的
     * COLS_BASE 语句取单条，避免每次保存都白读大列。映射走同一 toDomain 字段齐全，
     * del_flag 过滤口径与 findByInstId 一致。
     */
    private InstInfo findInstInfoBase(String instId) {
        if (instId == null || instId.isBlank()) {
            return null;
        }
        List<InstInfo> list = instInfoRepository.findByInstIds(List.of(instId));
        return list.isEmpty() ? null : list.get(0);
    }

    // ==================== 上下文占位符 ====================

    /**
     * 解析上下文占位符（日期时间/用户/角色/部门/业务名/分类/流水号/首步骤名/自动编号）。
     * 表单字段占位符（含 3 个 #）原样保留留给第二遍；取不到值的占位符（含未知占位符）
     * 渲染为空串，不显示在标题中（如流程无分类时 {FS} 不留下任何痕迹）。
     * 各数据源按需查询：表达式没引用的占位符不产生任何 SQL。
     */
    private String resolveContextTokens(String expression, String upper, InstInfo instInfo,
                                        WorkNameConfig config, String configKey,
                                        String starterId, WorkflowModel model) {
        LocalDateTime now = LocalDateTime.now();

        // 用户信息：{U}/{R}/{SD}/{LD} 任一出现才查（外部渠道 starterId 是登录名，数字解析失败时按登录名反查）
        SysUser user = null;
        if (upper.contains("{U}") || upper.contains("{R}") || upper.contains("{SD}") || upper.contains("{LD}")) {
            user = findUser(starterId);
        }
        String userName = "";
        String roleNames = "";
        String shortDept = "";
        String longDept = "";
        if (user != null) {
            userName = user.getNickName() != null && !user.getNickName().isBlank()
                    ? user.getNickName() : nullToEmpty(user.getUserName());
            if (upper.contains("{R}")) {
                roleNames = String.join(",", sysUserRepository.findRoleNamesByUserId(user.getUserId()));
            }
            if ((upper.contains("{SD}") || upper.contains("{LD}")) && user.getDeptId() != null) {
                // 短部门 = 直属部门名；长部门 = 根→直属的完整层级链（部门表无简称字段，按层级路径区分长短）
                List<String> chain = buildDeptChain(user.getDeptId());
                shortDept = chain.isEmpty() ? "" : chain.get(chain.size() - 1);
                longDept = String.join("/", chain);
            }
        }

        // 业务名取模型名（发起时 inst_info.process_name 尚未回填），分类名经 categoryId 反查
        String flowName = model != null ? nullToEmpty(model.getModelName()) : nullToEmpty(instInfo.getProcessName());
        String categoryName = "";
        if (upper.contains("{FS}") && model != null && model.getCategoryId() != null) {
            categoryName = categoryRepository.findById(model.getCategoryId())
                    .map(Category::getCategoryName).orElse("");
        }
        String firstStepName = nullToEmpty(instInfo.getCurrentStepName());

        Matcher matcher = TOKEN_PATTERN.matcher(expression);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            String token = matcher.group(1);
            // 表单字段占位符留给第二遍（resolveFormTokens）处理
            if (token.chars().filter(c -> c == '#').count() == 3) {
                matcher.appendReplacement(sb, Matcher.quoteReplacement(matcher.group()));
                continue;
            }
            String replacement = switch (token.toUpperCase()) {
                case "Y" -> String.valueOf(now.getYear());
                case "M" -> pad2(now.getMonthValue());
                case "D" -> pad2(now.getDayOfMonth());
                case "H" -> pad2(now.getHour());
                case "I" -> pad2(now.getMinute());
                case "S" -> pad2(now.getSecond());
                case "U" -> userName;
                case "R" -> roleNames;
                case "SD" -> shortDept;
                case "LD" -> longDept;
                case "F" -> flowName;
                case "FS" -> categoryName;
                // 流水号：复用自动编号配置（fe_wf_serial_number），未配置时为空串
                case "RUN" -> nullToEmpty(serialNumberApplicationService.generateSerialNumber(configKey, instInfo.getInstId()));
                case "FTN" -> firstStepName;
                // 自动编号：原子取号 + 按显示长度补零；仅表达式含 {N} 时才消耗编号
                case "N" -> nextNumber(config, configKey);
                // 20261121-chenweihua：未知占位符取不到值，渲染空串，不显示在标题中
                default -> "";
            };
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    /** 按 userId（数字串）或登录名/昵称查发起人；查不到返回 null（占位符渲染为空串，不阻断发起） */
    private SysUser findUser(String starterId) {
        if (starterId == null || starterId.isBlank()) {
            return null;
        }
        try {
            SysUser user = sysUserRepository.findByUserId(Long.parseLong(starterId.trim()));
            if (user != null) {
                return user;
            }
        } catch (NumberFormatException ignored) {
            // 外部渠道传登录名，走下面的按名反查
        }
        List<SysUser> users = sysUserRepository.findByUserNameOrNickName(starterId);
        return users.isEmpty() ? null : users.get(0);
    }

    /**
     * 构建根→直属部门的名称链。一次性取全量部门（部门表量级小）在内存沿 parentId 上溯，
     * 避免逐层查库；visited 防御脏数据成环导致死循环。
     */
    private List<String> buildDeptChain(Long deptId) {
        Map<Long, SysDept> deptMap = new HashMap<>();
        for (SysDept dept : sysDeptRepository.findAllDepts()) {
            deptMap.put(dept.getDeptId(), dept);
        }
        List<String> chain = new ArrayList<>();
        Set<Long> visited = new HashSet<>();
        Long current = deptId;
        while (current != null && current != 0 && visited.add(current)) {
            SysDept dept = deptMap.get(current);
            if (dept == null) {
                break;
            }
            chain.add(0, nullToEmpty(dept.getDeptName()));
            current = dept.getParentId();
        }
        return chain;
    }

    /** {N} 原子取号并按 autoNumberLength 补零（长度 0 表示按实际位数显示） */
    private String nextNumber(WorkNameConfig config, String configKey) {
        Integer number = workNameConfigRepository.nextNumber(configKey);
        if (number == null) {
            return "";
        }
        int length = config.getAutoNumberLength() == null ? 0 : config.getAutoNumberLength();
        return length > 0 ? String.format("%0" + length + "d", number) : String.valueOf(number);
    }

    // ==================== 表单字段占位符 ====================

    /**
     * 解析 {stepId#formId#formVersion#fieldId} 表单字段占位符。
     * <p>
     * 弹窗插入时整体 toUpperCase，实际步骤/字段 ID 是小写 hex，故步骤与字段均忽略大小写匹配；
     * form_data 是字段ID→值的扁平 JSON（与 FormDataApplicationService 口径一致），
     * formId/formVersion 仅用于定位表单，取值按 fieldId 匹配。
     * 尚无值的字段渲染为空串，待后续步骤保存表单后由 {@link #refreshOnFormDataSaved} 补齐。
     */
    private String resolveFormTokens(String expression, String instId) {
        Matcher matcher = TOKEN_PATTERN.matcher(expression);
        StringBuilder sb = new StringBuilder();
        List<InstStep> steps = null;
        // 同一步骤被多个占位符引用时只查/解析一次 form_data
        Map<String, Map<String, Object>> formDataCache = new HashMap<>();
        while (matcher.find()) {
            String token = matcher.group(1);
            String[] parts = token.split("#");
            if (parts.length != 4) {
                matcher.appendReplacement(sb, Matcher.quoteReplacement(matcher.group()));
                continue;
            }
            if (steps == null) {
                steps = instStepQueryRepository.findStepsByInstId(instId);
            }
            String value = "";
            InstStep matched = steps.stream()
                    .filter(s -> s.getStepId() != null && s.getStepId().equalsIgnoreCase(parts[0]))
                    .findFirst().orElse(null);
            if (matched != null) {
                Map<String, Object> formData = formDataCache.computeIfAbsent(
                        matched.getStepId(), sid -> loadFormData(instId, sid));
                for (Map.Entry<String, Object> entry : formData.entrySet()) {
                    if (entry.getKey().equalsIgnoreCase(parts[3]) && entry.getValue() != null) {
                        value = stringify(entry.getValue());
                        break;
                    }
                }
            }
            matcher.appendReplacement(sb, Matcher.quoteReplacement(value));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    /** 读取并解析步骤 form_data JSON；无数据或 JSON 损坏时返回空 Map（不阻断名称刷新） */
    private Map<String, Object> loadFormData(String instId, String stepId) {
        InstStep step = instStepQueryRepository.findOneByInstIdAndStepIdWithFormData(instId, stepId);
        if (step == null || step.getFormData() == null || step.getFormData().isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(step.getFormData(), new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            log.warn("form_data JSON 解析失败，表单字段占位符按空值处理: instId={}, stepId={}", instId, stepId);
            return Map.of();
        }
    }

    /** 字段值转字符串：多选/人员等数组值用逗号拼接，其余直接 String.valueOf */
    private static String stringify(Object value) {
        if (value instanceof Collection<?> collection) {
            StringBuilder sb = new StringBuilder();
            for (Object item : collection) {
                if (item == null) {
                    continue;
                }
                if (sb.length() > 0) {
                    sb.append(',');
                }
                sb.append(item);
            }
            return sb.toString();
        }
        return String.valueOf(value);
    }

    private static String pad2(int value) {
        return value < 10 ? "0" + value : String.valueOf(value);
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}