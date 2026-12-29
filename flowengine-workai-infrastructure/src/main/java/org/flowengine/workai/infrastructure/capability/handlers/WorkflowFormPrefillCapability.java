package org.flowengine.workai.infrastructure.capability.handlers;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * {@code workflow.form.prefill} 智能发起预填能力（W1）。
 *
 * <p>只做<b>确定性规则抽取</b>（正则 + 关键词评分），不调用大模型、不伪造模板：
 * 模板候选经统一只读层 {@link WorkflowRuntimeReadStore#listDefinitions} 来自真实已发布定义
 * {@code fe_wf_proc_info} + {@code fe_wf_model}（canonical {@code fe_wf_process_definition} 仅回退）；
 * 查不到流程定义或无匹配时 {@code recommendedTemplate=null}、{@code dataReady=false} 并给出非空 notice。
 *
 * <p>字段置信度口径（契约 §2.1）：直接抽取 {@code 0.9}；规则推断 {@code 0.6} 且
 * {@code needsConfirm=true}；缺失必填项 {@code source="missing"}、{@code value=""}、{@code confidence=0}。
 */
@Component
public class WorkflowFormPrefillCapability implements WaCapabilityHandler {

    static final String ACTION_CODE = "workflow.form.prefill";
    static final String INVALID_ARG_CODE = "[WORKFLOW_FORM_PREFILL_INVALID_ARG]";
    /** 经典发起页深链（前端 src/views/_business/workflow/workflow/start）。 */
    static final String ROUTE_START = "/workflow/workflow/start";

    private static final DateTimeFormatter FMT_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter FMT_DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    // ---------------- 金额正则（按优先级尝试；万/¥/元/金额前缀；支持可选负号 -/−） ----------------
    // 负号只负责被识别并进入校验：0/负数不会产出 amount 字段，而是给出人工核对 notice（见 buildAmount）。
    private static final String AMOUNT_SIGN = "[-−]?";
    private static final Pattern AMOUNT_SYMBOL = Pattern.compile(
            "[¥￥]\\s*(" + AMOUNT_SIGN + "[0-9][0-9,]*(?:\\.[0-9]{1,2})?)");
    private static final Pattern AMOUNT_WAN = Pattern.compile(
            "(" + AMOUNT_SIGN + "[0-9]+(?:\\.[0-9]+)?)\\s*万\\s*(?:元|块|圆|人民币)?");
    private static final Pattern AMOUNT_YUAN = Pattern.compile(
            "(?:金额|预算|价款|费用|合计|总价|报价|人民币)?\\s*(" + AMOUNT_SIGN
                    + "[0-9][0-9,]*(?:\\.[0-9]{1,2})?)\\s*(?:元|块钱|圆)");
    private static final Pattern AMOUNT_KEYWORD = Pattern.compile(
            "(?:金额|预算|价款|费用|合计|总价|报价)\\s*(?:为|是|约|人民币)?\\s*(" + AMOUNT_SIGN
                    + "[0-9][0-9,]*(?:\\.[0-9]{1,2})?)");

    // ---------------- 数量正则（单位白名单，不含“元/年/月/日”以免与金额、日期冲突） ----------------
    private static final Pattern QUANTITY = Pattern.compile(
            "([0-9]+(?:\\.[0-9]+)?)\\s*(平方米|㎡|m²|公斤|千克|kg|KG|台|箱|套|个|件|份|张|本|支|瓶|包|批|辆|人|天|小时|次|米|吨)");

    // ---------------- 日期时间正则 ----------------
    private static final Pattern DATE_ABS = Pattern.compile(
            "(\\d{4})\\s*[-/年.]\\s*(\\d{1,2})\\s*[-/月.]\\s*(\\d{1,2})(?:\\s*日)?"
                    + "(?:[\\sT]+(\\d{1,2})[:：时]\\s*(\\d{1,2})(?:[:：分]\\s*(\\d{1,2}))?)?");
    private static final Pattern DATE_MONTH_DAY = Pattern.compile("(?<!\\d)(\\d{1,2})\\s*月\\s*(\\d{1,2})\\s*[日号]");
    private static final Pattern DATE_RELATIVE = Pattern.compile("(今天|今日|今晚|明天|明日|后天|大后天)");
    private static final Pattern REL_TIME = Pattern.compile(
            "(上午|早上|早晨|中午|下午|晚上|凌晨)?\\s*(\\d{1,2})\\s*(?:[:：时]\\s*(\\d{1,2})|点(?:\\s*(\\d{1,2})\\s*分?)?)");

    // ---------------- 标题/事由/申请人 ----------------
    private static final Pattern TITLE_DIRECT = Pattern.compile(
            "(?:我要|我想|我打算|我准备|我现在要|现要|申请|请求|恳请|报批|报销|采购|购买|购置|预订|请假|休假|出差|用印|付款|支付|签订|办理)"
                    + "\\s*([^，。；;,\n！!？?]{2,40})");
    private static final Pattern TITLE_ABOUT = Pattern.compile(
            "关于\\s*([^，。；;,\n]{2,40}?)(?:的)?(?:申请|报告|请示|事项|事宜|通知)");
    private static final Pattern REASON = Pattern.compile(
            "(?:事由|原因|理由|说明|备注|详情)\\s*[:：]\\s*([^，。；;\\n]{2,120})");
    private static final Pattern APPLICANT = Pattern.compile(
            "(?:申请人|报销人|经办人|发起人|申请人姓名)\\s*[:：]?\\s*([\\u4e00-\\u9fa5A-Za-z·]{2,20})");
    private static final Pattern APPLICANT_SELF = Pattern.compile("我是([\\u4e00-\\u9fa5·]{2,4})");

    /** 业务意图词典：关键词同时用于意图推断、必填字段画像与模板关键词评分。 */
    private static final List<IntentCategory> CATEGORIES = List.of(
            new IntentCategory("procurement", "采购申请",
                    List.of("采购", "购买", "订货", "购置", "采买", "办公用品", "物料", "设备采购", "进货"),
                    List.of("title", "amount", "quantity")),
            new IntentCategory("expense", "费用报销",
                    List.of("报销", "费用", "差旅", "差旅费", "发票", "报账", "款待", "交通费", "住宿费"),
                    List.of("title", "amount", "date")),
            new IntentCategory("leave", "请假申请",
                    List.of("请假", "休假", "调休", "事假", "病假", "年假", "婚假", "产假", "调休"),
                    List.of("title", "date", "quantity")),
            new IntentCategory("travel", "出差申请",
                    List.of("出差", "外勤", "外出公务"),
                    List.of("title", "date", "quantity")),
            new IntentCategory("overtime", "加班申请",
                    List.of("加班", "调班"),
                    List.of("title", "date", "quantity")),
            new IntentCategory("seal", "用印申请",
                    List.of("用印", "盖章", "印章", "公章", "合同章"),
                    List.of("title")),
            new IntentCategory("contract", "合同审批",
                    List.of("合同", "协议", "签约", "签订合同"),
                    List.of("title", "amount")),
            new IntentCategory("payment", "付款申请",
                    List.of("付款", "支付", "打款", "汇款", "结算款", "货款"),
                    List.of("title", "amount")),
            new IntentCategory("hr", "人事申请",
                    List.of("入职", "离职", "转正", "调岗", "招聘", "录用", "辞职"),
                    List.of("title", "date")),
            new IntentCategory("meeting", "会议申请",
                    List.of("会议", "会议室", "会务", "开会"),
                    List.of("title", "date")),
            new IntentCategory("asset", "资产领用",
                    List.of("资产", "领用", "电脑", "笔记本", "打印机", "办公设备"),
                    List.of("title", "quantity")),
            new IntentCategory("car", "用车申请",
                    List.of("用车", "车辆", "派车", "公车"),
                    List.of("title", "date", "quantity")));

    private static final List<String> DEFAULT_REQUIRED = List.of("title");

    private final WorkflowRuntimeReadStore reader;

    public WorkflowFormPrefillCapability(NamedParameterJdbcTemplate jdbc) {
        this.reader = new WorkflowRuntimeReadStore(jdbc);
    }

    @Override
    public String code() {
        return "workflow.form.prefill";
    }

    @Override
    public String name() {
        return "智能发起预填";
    }

    @Override
    public String description() {
        return "从自然语言发起描述中确定性抽取金额、日期、数量、标题、事由等表单字段（带置信度与缺失标记），"
                + "并按关键词推荐当前租户真实存在的流程定义模板；不调用模型、不编造模板。";
    }

    @Override
    public String category() {
        return "流程";
    }

    @Override
    public String sideEffect() {
        return "READ";
    }

    @Override
    public String parametersSchema() {
        return "{\"type\":\"object\",\"properties\":{"
                + "\"text\":{\"type\":\"string\",\"minLength\":1,\"maxLength\":4000,\"description\":\"用户的发起描述原文，1..4000 字符\"},"
                + "\"formKey\":{\"type\":\"string\",\"maxLength\":64,\"description\":\"可选，指定流程表单/定义 Key，命中时优先精确推荐\"},"
                + "\"limit\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":20,\"default\":5,\"description\":\"候选模板最多返回条数，默认 5\"}"
                + "},\"required\":[\"text\"],\"additionalProperties\":false}";
    }

    @Override
    public Map<String, Object> execute(CapabilityContext ctx, Map<String, Object> args) {
        String text = validateText(args);
        String formKey = validateFormKey(args);
        int limit = OaCapabilitySupport.intArg(args, "limit", 5, 1, 20);
        // 处理器被注册表直接调用时同样强制租户上下文；SQL 再用 bigint 租户号过滤。
        OaCapabilitySupport.requireTenant(ctx);
        long tenantNum = OaCapabilitySupport.tenantIdNumeric(ctx);

        List<Map<String, Object>> extracted = new ArrayList<>();
        Map<String, Map<String, Object>> byKey = new LinkedHashMap<>();
        addField(extracted, byKey, extractTitle(text));
        addField(extracted, byKey, extractReason(text));
        addField(extracted, byKey, extractApplicant(text));
        AmountExtraction amountExtraction = extractAmountDetailed(text);
        addField(extracted, byKey, amountExtraction == null ? null : amountExtraction.field);
        String amountRejectNotice = amountExtraction == null ? null : amountExtraction.rejectNotice;
        addField(extracted, byKey, extractQuantity(text));
        addField(extracted, byKey, extractDateTime(text, LocalDate.now()));

        List<IntentCategory> categories = detectCategories(text);
        IntentCategory primary = categories.isEmpty() ? null : categories.get(0);
        // 意图字段：命中词典为规则推断 0.6；未命中时按通用申请推断，同样 needsConfirm。
        Map<String, Object> intentField = field("intent", "申请类型",
                primary == null ? "通用申请" : primary.label(), 0.6d, "rule", false, true);
        addField(extracted, byKey, intentField);

        // 必填画像：合并所有命中意图的必填键（title 始终必填）。
        List<String> requiredKeys = new ArrayList<>(DEFAULT_REQUIRED);
        for (IntentCategory c : categories) {
            for (String k : c.requiredKeys()) {
                if (!requiredKeys.contains(k)) {
                    requiredKeys.add(k);
                }
            }
        }
        for (Map<String, Object> f : extracted) {
            f.put("required", requiredKeys.contains(f.get("key")));
        }

        // 只读查询真实流程定义并评分（无数据时返回空列表，不编造）。
        List<Map<String, Object>> definitions = fetchDefinitions(tenantNum, limit);
        List<Map<String, Object>> candidates = rankTemplates(text, categories, formKey, definitions, limit);

        List<String> notices = new ArrayList<>();
        if (amountRejectNotice != null) {
            notices.add(amountRejectNotice);
        }
        Map<String, Object> recommended = null;
        if (!candidates.isEmpty()) {
            Map<String, Object> top = candidates.get(0);
            double score = ((Number) top.get("score")).doubleValue();
            if (score >= 0.6d) {
                recommended = recommendedTemplate(top);
            }
        }
        if (formKey != null && !formKey.isBlank()
                && candidates.stream().noneMatch(c -> Boolean.TRUE.equals(c.get("exactMatch")))) {
            notices.add("入参 formKey=\"" + formKey + "\" 未精确匹配到当前租户可用流程定义，已改为按文本关键词推荐，请核对。");
        }
        if (recommended == null) {
            if (formKey != null && !formKey.isBlank()) {
                notices.add("未在当前租户查询到 formKey=\"" + formKey + "\" 的可用流程定义（fe_wf_process_definition），"
                        + "请确认流程已发布且未删除，或从经典发起页 /workflow/workflow/start 选择模板。");
            } else {
                notices.add("未根据文本匹配到当前租户已发布的流程模板（fe_wf_process_definition 无数据或无关键词命中），"
                        + "已返回确定性抽取字段供参考，请在经典发起页 /workflow/workflow/start 选择流程。");
            }
        }

        // 缺失必填：source=missing、value=""、confidence=0，并进入 missingRequired。
        List<String> missingRequired = new ArrayList<>();
        for (String key : requiredKeys) {
            if (!byKey.containsKey(key)) {
                String label = fieldLabel(key);
                Map<String, Object> missing = field(key, label, "", 0d, "missing", true, false);
                extracted.add(missing);
                byKey.put(key, missing);
                missingRequired.add(key);
            }
        }
        if (!missingRequired.isEmpty() && recommended != null) {
            List<String> labels = new ArrayList<>();
            for (String k : missingRequired) {
                labels.add(fieldLabel(k));
            }
            notices.add("以下必填字段未能从文本中确定性抽取，已标记缺失，请在发起页人工补全：" + String.join("、", labels) + "。");
        }

        // 金额折算留痕：原文保留在 notice 中（intentText 亦原样回显），字段对象严格保持契约键集合。
        Map<String, Object> amountField = byKey.get("amount");
        if (amountField != null && amountField.get("rawText") != null) {
            notices.add("金额抽取：原文“" + amountField.get("rawText") + "”已按人民币元折算为 "
                    + amountField.get("value") + " 元，请核对。");
            amountField.remove("rawText");
        }

        boolean hasExtracted = extracted.stream().anyMatch(f -> !"missing".equals(f.get("source")));
        boolean dataReady = recommended != null && hasExtracted;
        if (!hasExtracted) {
            notices.add("未能从文本中抽取到标题、金额、日期、数量等任何可预填字段，请补充发起描述。");
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("dataReady", dataReady);
        out.put("intentText", text);
        out.put("recommendedTemplate", recommended);
        out.put("candidates", stripInternalKeys(candidates));
        out.put("fields", extracted);
        out.put("missingRequired", missingRequired);
        out.put("notices", notices);
        if (!notices.isEmpty()) {
            out.put("notice", String.join("；", notices));
        }
        List<Map<String, Object>> sourceRefs = new ArrayList<>();
        sourceRefs.add(OaCapabilitySupport.sourceRef("route", ACTION_CODE,
                "智能发起-流程发起页", ROUTE_START, null));
        if (recommended != null) {
            sourceRefs.add(OaCapabilitySupport.sourceRef("process_definition",
                    String.valueOf(recommended.get("formKey")),
                    String.valueOf(recommended.get("formName")), ROUTE_START, null));
        }
        out.put("sourceRefs", sourceRefs);
        return out;
    }

    // ============================ 入参校验 ============================

    private static String validateText(Map<String, Object> args) {
        Object v = args == null ? null : args.get("text");
        if (v == null || String.valueOf(v).isBlank()) {
            throw new IllegalArgumentException(INVALID_ARG_CODE + " text 为必填项，且长度需在 1..4000 字符之间");
        }
        String text = String.valueOf(v).trim();
        if (text.isEmpty() || text.length() > 4000) {
            throw new IllegalArgumentException(INVALID_ARG_CODE + " text 长度需在 1..4000 字符之间，当前 " + text.length());
        }
        return text;
    }

    private static String validateFormKey(Map<String, Object> args) {
        Object v = args == null ? null : args.get("formKey");
        if (v == null) {
            return null;
        }
        String formKey = String.valueOf(v).trim();
        if (formKey.isEmpty()) {
            return null;
        }
        if (formKey.length() > 64) {
            throw new IllegalArgumentException(INVALID_ARG_CODE + " formKey 长度不能超过 64 字符，当前 " + formKey.length());
        }
        return formKey;
    }

    // ============================ 只读模板查询 ============================

    /**
     * 包内可见便于单测覆写为假数据；生产路径经统一只读层查真实定义表（只读 SELECT）。
     * 返回行键与历史 mapDefinitionRow 保持一致：id/definitionId/definitionKey/name/
     * description/formKey/modelKey/categoryId/suspensionState/startable。
     */
    List<Map<String, Object>> fetchDefinitions(long tenantNum, int limit) {
        return reader.listDefinitions(tenantNum, limit);
    }

    // ============================ 模板评分（纯函数） ============================

    static List<Map<String, Object>> rankTemplates(String text, List<IntentCategory> categories,
                                                   String formKeyArg, List<Map<String, Object>> definitions, int limit) {
        // 同一流程多版本去重：SQL 已按 version DESC 排序，保留每个有效 Key 的最新一条。
        Map<String, Map<String, Object>> dedup = new LinkedHashMap<>();
        for (Map<String, Object> row : definitions) {
            String effectiveKey = firstNonBlank(str(row.get("formKey")), str(row.get("modelKey")),
                    str(row.get("definitionKey")), str(row.get("definitionId")));
            if (effectiveKey == null || dedup.containsKey(effectiveKey)) {
                continue;
            }
            row.put("effectiveFormKey", effectiveKey);
            dedup.put(effectiveKey, row);
        }

        List<Map<String, Object>> scored = new ArrayList<>();
        for (Map<String, Object> row : dedup.values()) {
            Map<String, Object> candidate = scoreTemplate(text, categories, formKeyArg, row);
            if (candidate != null) {
                scored.add(candidate);
            }
        }
        scored.sort((a, b) -> Double.compare(((Number) b.get("score")).doubleValue(),
                ((Number) a.get("score")).doubleValue()));
        return scored.size() > limit ? new ArrayList<>(scored.subList(0, limit)) : scored;
    }

    static Map<String, Object> scoreTemplate(String text, List<IntentCategory> categories,
                                             String formKeyArg, Map<String, Object> row) {
        String formKey = str(row.get("formKey"));
        String definitionKey = str(row.get("definitionKey"));
        String modelKey = str(row.get("modelKey"));
        String effectiveKey = str(row.get("effectiveFormKey"));
        String name = str(row.get("name"));
        String description = str(row.get("description"));
        String haystack = ((name == null ? "" : name) + " " + (description == null ? "" : description) + " "
                + nz(formKey) + " " + nz(definitionKey) + " " + nz(modelKey) + " " + nz(str(row.get("categoryId"))))
                .toLowerCase();

        boolean exact = formKeyArg != null && !formKeyArg.isBlank()
                && (formKeyArg.equalsIgnoreCase(formKey) || formKeyArg.equalsIgnoreCase(definitionKey)
                || formKeyArg.equalsIgnoreCase(modelKey) || formKeyArg.equalsIgnoreCase(effectiveKey));

        List<String> hitKeywords = new ArrayList<>();
        if (!exact) {
            for (IntentCategory c : CATEGORIES) {
                for (String kw : c.keywords()) {
                    if (text.contains(kw) && haystack.contains(kw.toLowerCase()) && !hitKeywords.contains(kw)) {
                        hitKeywords.add(kw);
                    }
                }
            }
            // 命中意图词典但模板未直接含关键词时，用意图标签做一次兜底匹配（如“采购申请”）。
            for (IntentCategory c : categories) {
                if (text.contains(c.label()) && haystack.contains(c.label().toLowerCase())
                        && !hitKeywords.contains(c.label())) {
                    hitKeywords.add(c.label());
                }
            }
        }

        double score;
        String reason;
        if (exact) {
            score = 0.99d;
            reason = "入参 formKey 精确匹配流程定义（" + effectiveKey + "）";
        } else if (!hitKeywords.isEmpty()) {
            score = Math.min(0.9d, 0.45d + 0.15d * hitKeywords.size());
            reason = "文本与流程名称/说明关键词匹配：" + String.join("、", hitKeywords.stream().limit(5).toList());
        } else {
            return null;
        }

        Map<String, Object> candidate = new LinkedHashMap<>();
        candidate.put("formKey", effectiveKey);
        candidate.put("formName", name == null ? "" : name);
        candidate.put("score", Math.round(score * 100d) / 100d);
        candidate.put("reason", reason);
        candidate.put("exactMatch", exact);
        candidate.put("definitionId", row.get("id"));
        return candidate;
    }

    private static Map<String, Object> recommendedTemplate(Map<String, Object> topCandidate) {
        Map<String, Object> t = new LinkedHashMap<>();
        t.put("formKey", topCandidate.get("formKey"));
        t.put("formName", topCandidate.get("formName"));
        t.put("confidence", topCandidate.get("score"));
        t.put("reason", topCandidate.get("reason"));
        return t;
    }

    /** 输出候选严格只保留契约四键，内部评分辅助键不外泄。 */
    private static List<Map<String, Object>> stripInternalKeys(List<Map<String, Object>> candidates) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> c : candidates) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("formKey", c.get("formKey"));
            item.put("formName", c.get("formName"));
            item.put("score", c.get("score"));
            item.put("reason", c.get("reason"));
            out.add(item);
        }
        return out;
    }

    // ============================ 纯抽取逻辑（包内静态，便于无 DB 单测） ============================

    static List<IntentCategory> detectCategories(String text) {
        List<IntentCategory> hit = new ArrayList<>();
        for (IntentCategory c : CATEGORIES) {
            for (String kw : c.keywords()) {
                if (text.contains(kw)) {
                    hit.add(c);
                    break;
                }
            }
        }
        return hit;
    }

    /** 金额解析结果：field 非空表示有效金额；rejectNotice 非空表示识别到但按规则丢弃（0/负数/超上限）。 */
    static final class AmountExtraction {
        final Map<String, Object> field;
        final String rejectNotice;

        AmountExtraction(Map<String, Object> field, String rejectNotice) {
            this.field = field;
            this.rejectNotice = rejectNotice;
        }
    }

    static Map<String, Object> extractAmount(String text) {
        AmountExtraction extraction = extractAmountDetailed(text);
        return extraction == null ? null : extraction.field;
    }

    static AmountExtraction extractAmountDetailed(String text) {
        Matcher m = AMOUNT_SYMBOL.matcher(text);
        if (m.find()) {
            AmountExtraction ex = buildAmount(m.group(1), m.group().trim());
            if (ex != null) {
                return ex;
            }
        }
        m = AMOUNT_WAN.matcher(text);
        if (m.find()) {
            BigDecimal yuan = new BigDecimal(normalizeNumeric(m.group(1)))
                    .multiply(BigDecimal.valueOf(10000));
            AmountExtraction ex = buildAmount(yuan.toPlainString(), m.group().trim());
            if (ex != null) {
                return ex;
            }
        }
        m = AMOUNT_YUAN.matcher(text);
        if (m.find()) {
            AmountExtraction ex = buildAmount(m.group(1), m.group().trim());
            if (ex != null) {
                return ex;
            }
        }
        m = AMOUNT_KEYWORD.matcher(text);
        if (m.find()) {
            AmountExtraction ex = buildAmount(m.group(1), m.group().trim());
            if (ex != null) {
                return ex;
            }
        }
        return null;
    }

    /** 单笔金额解析上限：1 万亿元（>1e12 视为异常录入，不预填）。 */
    private static final BigDecimal AMOUNT_MAX = new BigDecimal("1000000000000");

    private static String normalizeNumeric(String numeric) {
        // 兼容排版负号 U+2212（−）与千分位逗号。
        return numeric.replace(",", "").replace("−", "-").trim();
    }

    private static AmountExtraction buildAmount(String numeric, String raw) {
        BigDecimal bd;
        try {
            bd = new BigDecimal(normalizeNumeric(numeric));
        } catch (NumberFormatException e) {
            // 正则已限定数字字符，理论不可达；返回 null 让调用方尝试下一模式。
            return null;
        }
        if (bd.signum() <= 0 || bd.compareTo(AMOUNT_MAX) > 0) {
            // 负数/0/超上限不产出 amount 字段，仅给 notice 请人工核对，避免 "-500元" 被抽成 500。
            return new AmountExtraction(null,
                    "识别到金额“" + raw + "”，为 0/负数或超出解析范围（>1 万亿），未预填，请人工核对");
        }
        String value = bd.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
        Map<String, Object> f = field("amount", "金额（元）", value, 0.9d, "text", false, false);
        // 内部留痕键，execute 组装 notice 后移除，不进入最终 fields 契约。
        f.put("rawText", raw);
        return new AmountExtraction(f, null);
    }

    static Map<String, Object> extractQuantity(String text) {
        Matcher m = QUANTITY.matcher(text);
        if (!m.find()) {
            return null;
        }
        String value = m.group(1) + m.group(2);
        return field("quantity", "数量", value, 0.9d, "text", false, false);
    }

    static Map<String, Object> extractDateTime(String text, LocalDate today) {
        Match best = null;

        Matcher abs = DATE_ABS.matcher(text);
        if (abs.find()) {
            try {
                int y = Integer.parseInt(abs.group(1));
                int mo = Integer.parseInt(abs.group(2));
                int d = Integer.parseInt(abs.group(3));
                LocalDate date = LocalDate.of(y, mo, d);
                String value;
                if (abs.group(4) != null) {
                    int hh = Integer.parseInt(abs.group(4));
                    int mm = abs.group(5) == null ? 0 : Integer.parseInt(abs.group(5));
                    int ss = abs.group(6) == null ? 0 : Integer.parseInt(abs.group(6));
                    LocalTime time = LocalTime.of(hh, mm, ss);
                    value = LocalDateTime.of(date, time).format(FMT_DATE_TIME);
                } else {
                    value = date.format(FMT_DATE);
                }
                best = new Match(abs.start(), field("date", "日期/时间", value, 0.9d, "text", false, false));
            } catch (RuntimeException ignore) {
                // 非法日期（如 2026-13-40）跳过，尝试下一模式
            }
        }

        Matcher md = DATE_MONTH_DAY.matcher(text);
        if (md.find() && (best == null || md.start() < best.start)) {
            try {
                LocalDate date = LocalDate.of(today.getYear(), Integer.parseInt(md.group(1)),
                        Integer.parseInt(md.group(2)));
                best = new Match(md.start(), field("date", "日期/时间", date.format(FMT_DATE),
                        0.9d, "text", false, false));
            } catch (RuntimeException ignore) {
                // 非法月日跳过
            }
        }

        Matcher rel = DATE_RELATIVE.matcher(text);
        if (rel.find() && (best == null || rel.start() < best.start)) {
            int offset = switch (rel.group(1)) {
                case "今天", "今日", "今晚" -> 0;
                case "明天", "明日" -> 1;
                case "后天" -> 2;
                default -> 3; // 大后天
            };
            LocalDate date = today.plusDays(offset);
            String value = date.format(FMT_DATE);
            // 相对日期后的时间（如“明天下午3点”）
            String tail = text.substring(rel.end(), Math.min(text.length(), rel.end() + 12));
            Matcher tm = REL_TIME.matcher(tail);
            if (tm.find()) {
                try {
                    int hh = Integer.parseInt(tm.group(2));
                    int mm = tm.group(3) != null ? Integer.parseInt(tm.group(3))
                            : tm.group(4) != null ? Integer.parseInt(tm.group(4)) : 0;
                    String period = tm.group(1);
                    if (period != null && (period.contains("下午") || period.contains("晚上")) && hh < 12) {
                        hh += 12;
                    }
                    if (period != null && period.contains("中午") && hh < 11) {
                        hh += 12;
                    }
                    LocalTime time = LocalTime.of(hh, mm);
                    value = LocalDateTime.of(date, time).format(FMT_DATE_TIME);
                } catch (RuntimeException ignore) {
                    // 时间非法时仅保留日期
                }
            }
            // 相对日期由规则换算，置信度 0.6 且需人工确认。
            best = new Match(rel.start(), field("date", "日期/时间", value, 0.6d, "rule", false, true));
        }

        return best == null ? null : best.field;
    }

    static Map<String, Object> extractTitle(String text) {
        Matcher about = TITLE_ABOUT.matcher(text);
        if (about.find()) {
            String title = cleanTitle(about.group(1));
            if (title != null) {
                return field("title", "标题/事由", title, 0.9d, "text", true, false);
            }
        }
        Matcher direct = TITLE_DIRECT.matcher(text);
        if (direct.find()) {
            String title = cleanTitle(direct.group());
            if (title != null && title.length() >= 2) {
                return field("title", "标题/事由", title, 0.9d, "text", true, false);
            }
        }
        // 兜底：首句作为标题，属于规则推断，需确认。
        String first = text.split("[，。；;,\n！!？?]", 2)[0].trim();
        if (first.length() >= 2) {
            if (first.length() > 40) {
                first = first.substring(0, 40);
            }
            return field("title", "标题/事由", first, 0.6d, "rule", true, true);
        }
        return null;
    }

    static Map<String, Object> extractReason(String text) {
        Matcher m = REASON.matcher(text);
        if (!m.find()) {
            return null;
        }
        String value = m.group(1).trim();
        if (value.isEmpty()) {
            return null;
        }
        if (value.length() > 120) {
            value = value.substring(0, 120);
        }
        return field("reason", "事由说明", value, 0.9d, "text", false, false);
    }

    static Map<String, Object> extractApplicant(String text) {
        Matcher m = APPLICANT.matcher(text);
        if (m.find()) {
            return field("applicant", "申请人", m.group(1), 0.9d, "text", false, false);
        }
        m = APPLICANT_SELF.matcher(text);
        if (m.find()) {
            return field("applicant", "申请人", m.group(1), 0.6d, "rule", false, true);
        }
        return null;
    }

    // ============================ 输出辅助 ============================

    private static Map<String, Object> field(String key, String label, String value, double confidence,
                                             String source, boolean required, boolean needsConfirm) {
        Map<String, Object> f = new LinkedHashMap<>();
        f.put("key", key);
        f.put("label", label);
        f.put("value", value);
        f.put("confidence", confidence);
        f.put("source", source);
        f.put("required", required);
        f.put("needsConfirm", needsConfirm);
        return f;
    }

    private static void addField(List<Map<String, Object>> fields, Map<String, Map<String, Object>> byKey,
                                 Map<String, Object> f) {
        if (f == null || byKey.containsKey(f.get("key"))) {
            return;
        }
        fields.add(f);
        byKey.put(String.valueOf(f.get("key")), f);
    }

    private static String fieldLabel(String key) {
        return switch (key) {
            case "title" -> "标题/事由";
            case "amount" -> "金额";
            case "date" -> "日期/时间";
            case "quantity" -> "数量";
            case "reason" -> "事由说明";
            case "applicant" -> "申请人";
            case "intent" -> "申请类型";
            default -> key;
        };
    }

    private static String cleanTitle(String raw) {
        if (raw == null) {
            return null;
        }
        String t = raw.trim();
        t = t.replaceAll("^[我现]+(?:要|想|打算|准备|现在要)?", "");
        t = t.replaceAll("^(?:申请|请求|恳请|报批|关于)+", "");
        t = t.replaceAll("[，。；;,.\\s]+$", "");
        t = t.replaceAll("(?:一下|麻烦你?|谢谢|感谢| please)$", "");
        t = t.trim();
        if (t.length() > 40) {
            t = t.substring(0, 40);
        }
        return t.isEmpty() ? null : t;
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v.trim();
            }
        }
        return null;
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private static String str(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    /** 意图分类定义（关键词 + 该意图的通用必填画像）。 */
    record IntentCategory(String code, String label, List<String> keywords, List<String> requiredKeys) {
    }

    /** 正则命中位置与字段，用于多模式取最早命中。 */
    private record Match(int start, Map<String, Object> field) {
    }
}
