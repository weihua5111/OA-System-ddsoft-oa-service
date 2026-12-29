package org.flowengine.workai.application.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Run 结果 → 受控 Blocks 投影（前端 4.0 §6 白名单类型）：
 * 只允许 kpiGrid/dataTable/objectCards/approvalCard/timeline/notice/nextActions/draftDocument，
 * 不输出白名单外类型，不拼 HTML；每块带 id/type/version/title/dataReady/sourceRefs/data/fallbackRoute。
 */
@org.springframework.stereotype.Component
public class AiRunBlockComposer {

    public List<Map<String, Object>> composeReadBlocks(String capabilityId, Map<String, Object> raw,
                                                        List<Object> sourceRefs) {
        if (raw == null) {
            raw = Map.of();
        }
        // 旧 list/detail 分支保持历史口径：dataReady 缺失/非布尔时按 true 处理，避免回归。
        boolean dataReady = !(raw.get("dataReady") instanceof Boolean b) || b;
        String notice = raw.get("notice") == null ? null : String.valueOf(raw.get("notice"));
        String fallback = fallbackRoute(capabilityId);
        // W5 流程超级智能化：5 个新 READ 能力走独立组装分支，复用既有白名单块类型与 sourceRefs/fallbackRoute 约定。
        // W5 新读分支 fail-closed：dataReady 缺失或非布尔一律按 false（数据未就绪）。
        if (W5_READ_CAPABILITIES.contains(capabilityId)) {
            boolean w5DataReady = raw.get("dataReady") instanceof Boolean w5Ready && w5Ready;
            return composeW5ReadBlocks(capabilityId, raw, w5DataReady, notice, sourceRefs, fallback);
        }
        List<Map<String, Object>> blocks = new ArrayList<>();
        if ("workflow.inst.detail".equals(capabilityId)) {
            Map<String, Object> instance = asMap(raw.get("instance"));
            if (instance.isEmpty()) {
                dataReady = false;
                if (notice == null || notice.isBlank()) {
                    notice = "未查询到流程详情数据，可前往经典页查看。";
                }
            }
            List<Map<String, Object>> cards = new ArrayList<>();
            if (!instance.isEmpty()) {
                Map<String, Object> card = new LinkedHashMap<>();
                card.put("type", "workflowInstance");
                card.put("id", str(instance.get("instId")));
                card.put("title", firstNonBlank(str(instance.get("name")), str(instance.get("processName")), "流程实例"));
                card.put("status", str(instance.get("status")));
                List<Map<String, Object>> metrics = new ArrayList<>();
                metrics.add(metric("当前步骤", instance.get("currentStepName")));
                metrics.add(metric("流程编号", instance.get("sn")));
                metrics.add(metric("发起人", instance.get("starter")));
                metrics.add(metric("发起时间", instance.get("startTime")));
                card.put("metrics", metrics);
                card.put("route", fallback);
                cards.add(card);
            }
            blocks.add(block("blk-wf-detail-cards", "objectCards", "流程详情",
                    dataReady, notice, sourceRefs, fallback, Map.of("items", cards)));
            List<Map<String, Object>> timeline = new ArrayList<>();
            for (Map<String, Object> step : asList(raw.get("steps"))) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("at", firstNonBlank(str(step.get("dealTime")), str(step.get("receiveTime")), "—"));
                item.put("actor", firstNonBlank(str(step.get("dealUser")), "未办理"));
                item.put("action", "步骤：" + firstNonBlank(str(step.get("stepName")), "步骤"));
                item.put("detail", "接收：" + firstNonBlank(str(step.get("receiveTime")), "—") + "；办理："
                        + firstNonBlank(str(step.get("dealTime")), "—"));
                timeline.add(item);
            }
            for (Map<String, Object> op : asList(raw.get("opinions"))) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("at", firstNonBlank(str(op.get("postTime")), "—"));
                item.put("actor", firstNonBlank(str(op.get("userName")), "—"));
                item.put("action", firstNonBlank(str(op.get("stepName")), "审批意见")
                        + (op.get("approvalResult") == null ? "" : " · " + str(op.get("approvalResult"))));
                item.put("detail", firstNonBlank(str(op.get("content")), "（无意见内容）"));
                timeline.add(item);
            }
            blocks.add(block("blk-wf-detail-timeline", "timeline", "步骤与审批记录",
                    dataReady, notice, sourceRefs, fallback, Map.of("items", timeline)));
            return blocks;
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        Object listObj = raw.get("todos");
        if (listObj == null) {
            listObj = raw.get("items");
        }
        if (listObj == null) {
            listObj = raw.get("rows");
        }
        for (Map<String, Object> r : asList(listObj)) {
            rows.add(r);
        }
        boolean ready = dataReady && !rows.isEmpty();
        if (!ready && (notice == null || notice.isBlank())) {
            notice = "未查询到数据，可前往经典页查看更多。";
        }
        List<Map<String, Object>> columns = columnsFor(capabilityId);
        List<Map<String, Object>> tableRows = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> row = new LinkedHashMap<>();
            for (Map<String, Object> col : columns) {
                String key = String.valueOf(col.get("key"));
                Object v = r.get(key);
                row.put(key, v == null ? null : String.valueOf(v));
            }
            tableRows.add(row);
        }
        Object countObj = raw.get("count");
        Object count = countObj instanceof Number ? countObj : rows.size();
        List<Map<String, Object>> kpiItems = new ArrayList<>();
        Map<String, Object> kpi = new LinkedHashMap<>();
        kpi.put("key", "count");
        kpi.put("label", kpiLabel(capabilityId));
        kpi.put("value", count);
        kpi.put("unit", "条");
        kpi.put("tone", rows.isEmpty() ? "default" : "warn");
        kpiItems.add(kpi);
        blocks.add(block("blk-wf-list-kpi", "kpiGrid", "数据概览", ready, notice, sourceRefs, fallback,
                Map.of("items", kpiItems)));
        Map<String, Object> tableData = new LinkedHashMap<>();
        tableData.put("columns", columns);
        tableData.put("rows", tableRows);
        Map<String, Object> pagination = new LinkedHashMap<>();
        pagination.put("page", 1);
        pagination.put("pageSize", Math.max(tableRows.size(), 10));
        // R3：total 用能力返回的业务总数（count 不受 limit 截断）；无 count 时才退回本页行数。
        pagination.put("total", count);
        tableData.put("pagination", pagination);
        tableData.put("drillRoute", fallback);
        Map<String, Object> tableBlock = block("blk-wf-list-table", "dataTable", tableTitle(capabilityId),
                ready, notice, sourceRefs, fallback, tableData);
        List<Map<String, Object>> actions = new ArrayList<>();
        Map<String, Object> routeAction = new LinkedHashMap<>();
        routeAction.put("id", "blk-wf-list-classic");
        routeAction.put("label", "打开经典页面");
        routeAction.put("kind", "ROUTE");
        routeAction.put("route", fallback);
        actions.add(routeAction);
        tableBlock.put("actions", actions);
        blocks.add(tableBlock);
        if (!ready || (notice != null && !notice.isBlank())) {
            Map<String, Object> noticeData = new LinkedHashMap<>();
            noticeData.put("level", ready ? "info" : "warn");
            noticeData.put("text", notice == null ? "未查询到数据" : notice);
            blocks.add(block("blk-wf-list-notice", "notice", "提示", ready, notice, sourceRefs, fallback, noticeData));
        }
        return blocks;
    }

    /** W5 新增只读能力（与前端 registry.ts 的 5 个 READ 动作码一致）。 */
    private static final List<String> W5_READ_CAPABILITIES = List.of(
            "workflow.form.prefill",
            "workflow.precheck",
            "workflow.task.brief",
            "workflow.route.evaluate",
            "workflow.post.status");

    /**
     * W5 只读结果组装：只复用 kpiGrid/dataTable/objectCards/timeline/notice/nextActions 白名单块，
     * 每块均带 sourceRefs 与 fallbackRoute；空/不可用数据由 notice 块兜底，不伪造业务数据。
     */
    private List<Map<String, Object>> composeW5ReadBlocks(String capabilityId, Map<String, Object> raw,
                                                          boolean dataReady, String notice,
                                                          List<Object> sourceRefs, String fallback) {
        List<Map<String, Object>> blocks = new ArrayList<>();
        switch (capabilityId) {
            case "workflow.form.prefill" -> composePrefillBlocks(raw, dataReady, notice, sourceRefs, fallback, blocks);
            case "workflow.precheck" -> composePrecheckBlocks(raw, dataReady, notice, sourceRefs, fallback, blocks);
            case "workflow.task.brief" -> composeTaskBriefBlocks(raw, dataReady, notice, sourceRefs, fallback, blocks);
            case "workflow.route.evaluate" -> composeRouteBlocks(raw, dataReady, notice, sourceRefs, fallback, blocks);
            case "workflow.post.status" -> composePostStatusBlocks(raw, dataReady, notice, sourceRefs, fallback, blocks);
            default -> {
                // 入口已按 W5_READ_CAPABILITIES 过滤，理论不可达
            }
        }
        return blocks;
    }

    private void composePrefillBlocks(Map<String, Object> raw, boolean dataReady, String notice,
                                     List<Object> sourceRefs, String fallback, List<Map<String, Object>> blocks) {
        List<Map<String, Object>> cards = new ArrayList<>();
        Map<String, Object> recommended = asMap(raw.get("recommendedTemplate"));
        if (!recommended.isEmpty()) {
            cards.add(formCard(recommended, fallback));
        }
        for (Map<String, Object> candidate : asList(raw.get("candidates"))) {
            cards.add(formCard(candidate, fallback));
        }
        blocks.add(block("blk-wf-prefill-cards", "objectCards", "推荐表单模板",
                dataReady, notice, sourceRefs, fallback, Map.of("items", cards)));

        List<Map<String, Object>> columns = columns(new String[][]{
                {"label", "字段"}, {"value", "预填值"}, {"confidence", "置信度"},
                {"source", "来源"}, {"required", "必填"}, {"needsConfirm", "待确认"}});
        List<Map<String, Object>> rows = projectRows(asList(raw.get("fields")), columns);
        blocks.add(tableBlock("blk-wf-prefill-fields", "智能预填字段（需人工确认）",
                columns, rows, dataReady, notice, sourceRefs, fallback));

        String effective = firstNonBlank(notice, dataReady ? "" : "未能匹配真实流程模板或缺少可抽取内容，可前往经典发起页手动填写。");
        if (!effective.isBlank()) {
            blocks.add(noticeBlock("blk-wf-prefill-notice", effective, dataReady ? "info" : "warn",
                    dataReady, sourceRefs, fallback));
        }
    }

    private Map<String, Object> formCard(Map<String, Object> form, String fallback) {
        String formKey = str(form.get("formKey"));
        Map<String, Object> card = new LinkedHashMap<>();
        card.put("type", "workflowForm");
        card.put("id", formKey.isBlank() ? "recommended-template" : formKey);
        card.put("title", firstNonBlank(str(form.get("formName")), formKey, "推荐模板"));
        card.put("status", "置信度 " + formatConfidence(form.get("confidence")));
        List<Map<String, Object>> metrics = new ArrayList<>();
        metrics.add(metric("模板 Key", formKey.isBlank() ? "—" : formKey));
        metrics.add(metric("推荐理由", firstNonBlank(str(form.get("reason")), "—")));
        card.put("metrics", metrics);
        card.put("route", fallback);
        return card;
    }

    private void composePrecheckBlocks(Map<String, Object> raw, boolean dataReady, String notice,
                                       List<Object> sourceRefs, String fallback, List<Map<String, Object>> blocks) {
        String verdict = firstNonBlank(str(raw.get("verdict")), "UNKNOWN");
        String riskLevel = firstNonBlank(str(raw.get("riskLevel")), "—");
        Object riskScore = raw.get("riskScore");
        List<Map<String, Object>> kpiItems = new ArrayList<>();
        kpiItems.add(kpiItem("verdict", "预审结论", verdict, verdictTone(verdict)));
        kpiItems.add(kpiItem("riskScore", "风险分", riskScore == null ? "—" : riskScore, verdictTone(verdict)));
        kpiItems.add(kpiItem("riskLevel", "风险等级", riskLevel, riskLevelTone(riskLevel)));
        blocks.add(block("blk-wf-precheck-kpi", "kpiGrid", "预审结论",
                dataReady, notice, sourceRefs, fallback, Map.of("items", kpiItems)));

        List<Map<String, Object>> columns = columns(new String[][]{
                {"code", "规则码"}, {"name", "检查项"}, {"result", "结果"},
                {"detail", "说明"}, {"ruleRef", "规则引用"}});
        List<Map<String, Object>> rows = projectRows(asList(raw.get("checks")), columns);
        blocks.add(tableBlock("blk-wf-precheck-table", "确定性规则检查明细",
                columns, rows, dataReady, notice, sourceRefs, fallback));

        String summary = str(raw.get("summary"));
        String effective = firstNonBlank(notice, summary,
                dataReady ? "" : "核心检查数据缺失（如金额），暂无法给出预审结论，请补全后重试或前往经典页办理。");
        if (!effective.isBlank()) {
            blocks.add(noticeBlock("blk-wf-precheck-notice", effective, precheckNoticeLevel(verdict, dataReady),
                    dataReady, sourceRefs, fallback));
        }
    }

    private void composeTaskBriefBlocks(Map<String, Object> raw, boolean dataReady, String notice,
                                        List<Object> sourceRefs, String fallback, List<Map<String, Object>> blocks) {
        Map<String, Object> task = asMap(raw.get("task"));
        Map<String, Object> brief = asMap(raw.get("brief"));
        String taskId = firstNonBlank(str(task.get("taskId")));
        List<Map<String, Object>> cards = new ArrayList<>();
        if (!taskId.isBlank()) {
            Map<String, Object> card = new LinkedHashMap<>();
            card.put("type", "workflowTask");
            card.put("id", taskId);
            card.put("title", firstNonBlank(str(task.get("taskName")), taskId));
            card.put("status", str(task.get("businessType")));
            List<Map<String, Object>> metrics = new ArrayList<>();
            metrics.add(metric("流程实例", firstNonBlank(str(task.get("processInstanceId")), "—")));
            metrics.add(metric("申请人", firstNonBlank(str(task.get("applicant")), "—")));
            metrics.add(metric("金额", brief.get("amount") == null ? "—" : str(brief.get("amount"))));
            metrics.add(metric("到达时间", firstNonBlank(str(task.get("createTime")), "—")));
            card.put("metrics", metrics);
            card.put("route", fallback);
            cards.add(card);
        }
        Map<String, Object> recommendation = asMap(brief.get("recommendation"));
        if (!recommendation.isEmpty()) {
            Map<String, Object> card = new LinkedHashMap<>();
            card.put("type", "workflowTask");
            card.put("id", taskId.isBlank() ? "brief-recommendation" : taskId);
            card.put("title", "审批建议：" + firstNonBlank(str(recommendation.get("suggest")), "REVIEW"));
            card.put("status", "置信度 " + formatConfidence(recommendation.get("confidence")));
            card.put("metrics", List.of(metric("建议理由", firstNonBlank(str(recommendation.get("reason")), "—"))));
            card.put("route", fallback);
            cards.add(card);
        }
        blocks.add(block("blk-wf-brief-cards", "objectCards", "任务摘要与审批建议",
                dataReady, notice, sourceRefs, fallback, Map.of("items", cards)));

        List<Map<String, Object>> timeline = new ArrayList<>();
        for (Map<String, Object> point : asList(brief.get("riskPoints"))) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("at", firstNonBlank(str(point.get("level")), "风险"));
            item.put("actor", firstNonBlank(str(point.get("evidenceRef")), "证据"));
            item.put("action", firstNonBlank(str(point.get("title")), "风险点"));
            item.put("detail", "证据引用：" + firstNonBlank(str(point.get("evidenceRef")), "—"));
            timeline.add(item);
        }
        blocks.add(block("blk-wf-brief-risks", "timeline", "风险点",
                dataReady || !timeline.isEmpty(),
                timeline.isEmpty() ? "暂无结构化风险点，结论以预审与证据表为准。" : notice,
                sourceRefs, fallback, Map.of("items", timeline)));

        List<Map<String, Object>> columns = columns(new String[][]{
                {"type", "类型"}, {"ref", "引用"}, {"label", "说明"}, {"value", "值"}});
        List<Map<String, Object>> rows = projectRows(asList(brief.get("evidenceRefs")), columns);
        blocks.add(tableBlock("blk-wf-brief-evidence", "证据链", columns, rows, dataReady, notice, sourceRefs, fallback));

        String oneLine = str(brief.get("oneLine"));
        String effective = firstNonBlank(notice, oneLine,
                dataReady ? "" : "未查询到该任务（可能不存在或无权查看），可前往经典审批中心核对。");
        if (!effective.isBlank()) {
            blocks.add(noticeBlock("blk-wf-brief-notice", effective, dataReady ? "info" : "warn",
                    dataReady, sourceRefs, fallback));
        }
    }

    private void composeRouteBlocks(Map<String, Object> raw, boolean dataReady, String notice,
                                    List<Object> sourceRefs, String fallback, List<Map<String, Object>> blocks) {
        String riskLevel = firstNonBlank(str(raw.get("riskLevel")), "—");
        Object riskScore = raw.get("riskScore");
        boolean eligible = Boolean.TRUE.equals(raw.get("autoApproveEligible"));
        // 数据未就绪时不得渲染“不符合”（那是已评估后的否定结论），改为中性“未评估”。
        String eligibleValue;
        String eligibleTone;
        if (!dataReady) {
            eligibleValue = "未评估（数据未就绪）";
            eligibleTone = "default";
        } else {
            eligibleValue = eligible ? "符合" : "不符合";
            eligibleTone = eligible ? "success" : "warn";
        }
        List<Map<String, Object>> kpiItems = new ArrayList<>();
        kpiItems.add(kpiItem("riskLevel", "风险等级", riskLevel, riskLevelTone(riskLevel)));
        kpiItems.add(kpiItem("riskScore", "风险分", riskScore == null ? "—" : riskScore, riskLevelTone(riskLevel)));
        kpiItems.add(kpiItem("eligible", "低风险直通资格", eligibleValue, eligibleTone));
        blocks.add(block("blk-wf-route-kpi", "kpiGrid", "路由风险评估",
                dataReady, notice, sourceRefs, fallback, Map.of("items", kpiItems)));

        List<Map<String, Object>> timeline = new ArrayList<>();
        for (Map<String, Object> step : asList(raw.get("path"))) {
            Map<String, Object> item = new LinkedHashMap<>();
            Object sla = step.get("slaHours");
            item.put("at", sla == null ? "步骤 " + firstNonBlank(str(step.get("step")), "—") : "SLA " + str(sla) + "h");
            item.put("actor", firstNonBlank(str(step.get("assigneeRole")), "—"));
            item.put("action", firstNonBlank(str(step.get("node")), "审批节点")
                    + "（" + firstNonBlank(str(step.get("mode")), "SINGLE") + "）");
            item.put("detail", firstNonBlank(str(step.get("reason")), "—"));
            timeline.add(item);
        }
        blocks.add(block("blk-wf-route-path", "timeline", "确定性审批路径预演",
                dataReady || !timeline.isEmpty(),
                timeline.isEmpty() ? "未返回审批路径，可前往经典审批页查看实际流转。" : notice,
                sourceRefs, fallback, Map.of("items", timeline)));

        List<String> reasons = new ArrayList<>();
        if (raw.get("autoApproveBlockReasons") instanceof List<?> list) {
            for (Object o : list) {
                if (o != null && !String.valueOf(o).isBlank()) {
                    reasons.add(String.valueOf(o));
                }
            }
        }
        String reasonText = reasons.isEmpty() ? "" : "低风险直通未满足：" + String.join("；", reasons);
        String effective = firstNonBlank(notice, reasonText,
                dataReady ? "" : "路由评估数据未就绪，可前往经典审批页查看实际审批人。");
        if (!effective.isBlank()) {
            String level = eligible ? "success" : (dataReady ? "info" : "warn");
            blocks.add(noticeBlock("blk-wf-route-notice", effective, level, dataReady, sourceRefs, fallback));
        }
    }

    private void composePostStatusBlocks(Map<String, Object> raw, boolean dataReady, String notice,
                                         List<Object> sourceRefs, String fallback, List<Map<String, Object>> blocks) {
        List<Map<String, Object>> items = asList(raw.get("items"));
        Object count = raw.get("count");
        Object countValue = count instanceof Number ? count : items.size();
        List<Map<String, Object>> kpiItems = List.of(kpiItem("postCount", "台账记录数", countValue,
                items.isEmpty() ? "default" : "warn"));
        blocks.add(block("blk-wf-post-kpi", "kpiGrid", "执行台账概览",
                dataReady, notice, sourceRefs, fallback, Map.of("items", kpiItems)));

        List<Map<String, Object>> columns = columns(new String[][]{
                {"instanceId", "流程实例"}, {"actionType", "执行类型"}, {"status", "状态"},
                {"retries", "重试次数"}, {"detail", "执行明细"},
                {"idempotencyKey", "幂等键"}, {"updatedAt", "更新时间"}});
        List<Map<String, Object>> rows = projectRows(items, columns);
        blocks.add(tableBlock("blk-wf-post-table", "审批后执行台账",
                columns, rows, dataReady, notice, sourceRefs, fallback));

        String effective = firstNonBlank(notice,
                dataReady && items.isEmpty() ? "暂无审批后执行台账记录。" : "",
                dataReady ? "" : "暂无审批后执行台账数据，可前往经典流程监控页查看。");
        if (!effective.isBlank()) {
            blocks.add(noticeBlock("blk-wf-post-notice", effective, dataReady ? "info" : "warn",
                    dataReady, sourceRefs, fallback));
        }
    }

    private static List<Map<String, Object>> columns(String[][] defs) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (String[] d : defs) {
            Map<String, Object> col = new LinkedHashMap<>();
            col.put("key", d[0]);
            col.put("label", d[1]);
            out.add(col);
        }
        return out;
    }

    private static List<Map<String, Object>> projectRows(List<Map<String, Object>> records,
                                                         List<Map<String, Object>> columns) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map<String, Object> r : records) {
            Map<String, Object> row = new LinkedHashMap<>();
            for (Map<String, Object> col : columns) {
                String key = String.valueOf(col.get("key"));
                Object v = r.get(key);
                row.put(key, v == null ? null : String.valueOf(v));
            }
            rows.add(row);
        }
        return rows;
    }

    private Map<String, Object> tableBlock(String id, String title, List<Map<String, Object>> columns,
                                           List<Map<String, Object>> rows, boolean dataReady, String notice,
                                           List<Object> sourceRefs, String fallback) {
        Map<String, Object> tableData = new LinkedHashMap<>();
        tableData.put("columns", columns);
        tableData.put("rows", rows);
        Map<String, Object> pagination = new LinkedHashMap<>();
        pagination.put("page", 1);
        pagination.put("pageSize", Math.max(rows.size(), 10));
        pagination.put("total", rows.size());
        tableData.put("pagination", pagination);
        tableData.put("drillRoute", fallback);
        Map<String, Object> tableBlock = block(id, "dataTable", title, dataReady, notice, sourceRefs, fallback, tableData);
        List<Map<String, Object>> actions = new ArrayList<>();
        Map<String, Object> routeAction = new LinkedHashMap<>();
        routeAction.put("id", id + "-classic");
        routeAction.put("label", "打开经典页面");
        routeAction.put("kind", "ROUTE");
        routeAction.put("route", fallback);
        actions.add(routeAction);
        tableBlock.put("actions", actions);
        return tableBlock;
    }

    private Map<String, Object> noticeBlock(String id, String text, String level, boolean dataReady,
                                            List<Object> sourceRefs, String fallback) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("level", level);
        data.put("text", text);
        return block(id, "notice", "提示", dataReady, text, sourceRefs, fallback, data);
    }

    private static Map<String, Object> kpiItem(String key, String label, Object value, String tone) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("key", key);
        item.put("label", label);
        item.put("value", value);
        item.put("tone", tone);
        return item;
    }

    private static String verdictTone(String verdict) {
        if ("BLOCK".equals(verdict)) {
            return "danger";
        }
        if ("WARN".equals(verdict)) {
            return "warn";
        }
        return "success";
    }

    private static String riskLevelTone(String level) {
        if ("HIGH".equals(level)) {
            return "danger";
        }
        if ("MEDIUM".equals(level)) {
            return "warn";
        }
        if ("LOW".equals(level)) {
            return "success";
        }
        return "default";
    }

    private static String precheckNoticeLevel(String verdict, boolean dataReady) {
        if (!dataReady) {
            return "warn";
        }
        if ("BLOCK".equals(verdict)) {
            return "error";
        }
        if ("WARN".equals(verdict)) {
            return "warn";
        }
        if ("PASS".equals(verdict)) {
            return "success";
        }
        return "info";
    }

    private static String formatConfidence(Object value) {
        if (value == null) {
            return "—";
        }
        try {
            double n = Double.parseDouble(String.valueOf(value));
            if (n >= 0 && n <= 1) {
                return Math.round(n * 100) + "%";
            }
            return String.valueOf(Math.round(n));
        } catch (NumberFormatException e) {
            return String.valueOf(value);
        }
    }

    /** 写操作提案（待确认/待审批）投影为 approvalCard 块。 */
    public List<Map<String, Object>> composeProposalBlocks(Map<String, Object> proposal, List<Object> sourceRefs) {
        String fallback = "/workflow/workflow/task";
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("capabilityId", proposal.get("capabilityId"));
        data.put("actionLabel", proposal.get("actionLabel"));
        data.put("paramsPreview", proposal.get("paramsPreview"));
        data.put("riskLevel", proposal.get("riskLevel"));
        data.put("approvalRoute", proposal.get("approvalRoute"));
        data.put("idempotencyKey", proposal.get("idempotencyKey"));
        data.put("state", proposal.get("state"));
        data.put("reason", proposal.get("reason"));
        if (proposal.get("approvalId") != null) {
            data.put("hitlId", proposal.get("approvalId"));
        }
        List<Map<String, Object>> blocks = new ArrayList<>();
        Map<String, Object> card = block("blk-" + proposal.get("id"), "approvalCard",
                "待确认操作：" + firstNonBlank(str(proposal.get("actionLabel")), str(proposal.get("capabilityId"))),
                true, null, sourceRefs, fallback, data);
        blocks.add(card);
        return blocks;
    }

    /** 写操作执行结果（第二次 tool.completed）投影为 notice 块。 */
    public List<Map<String, Object>> composeExecutionBlocks(String capabilityId, Map<String, Object> proposal,
                                                            boolean success, String notice) {
        String fallback = fallbackRoute(capabilityId);
        String label = proposal == null ? capabilityId : firstNonBlank(str(proposal.get("actionLabel")), capabilityId);
        String text = firstNonBlank(notice, success ? "已执行「" + label + "」" : "执行「" + label + "」失败");
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("level", success ? "success" : "error");
        data.put("text", text);
        List<Map<String, Object>> blocks = new ArrayList<>();
        blocks.add(block("blk-wf-exec-notice", "notice", success ? "执行结果" : "执行失败",
                success, success ? null : text, List.of(), fallback, data));
        return blocks;
    }

    private static Map<String, Object> block(String id, String type, String title, boolean dataReady, String notice,
                                             List<Object> sourceRefs, String fallbackRoute, Map<String, Object> data) {
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("id", id);
        b.put("type", type);
        b.put("version", "1");
        b.put("title", title);
        b.put("dataReady", dataReady);
        if (notice != null) {
            b.put("notice", notice);
        }
        b.put("sourceRefs", sourceRefs == null ? List.of() : sourceRefs);
        b.put("fallbackRoute", fallbackRoute);
        b.put("data", data);
        return b;
    }

    private static List<Map<String, Object>> columnsFor(String capabilityId) {
        List<String[]> defs = new ArrayList<>();
        switch (capabilityId) {
            case "workflow.todo.list" -> {
                // R3：补 instId/currentStepName 列，与前端 projection.ts 表格列一致（「查看详情」需 hex instId）。
                defs.add(new String[]{"taskId", "任务 ID"});
                defs.add(new String[]{"taskName", "任务名称"});
                defs.add(new String[]{"instId", "实例 ID"});
                defs.add(new String[]{"processInstanceId", "流程实例号"});
                defs.add(new String[]{"currentStepName", "当前步骤"});
                defs.add(new String[]{"businessType", "业务类型"});
                defs.add(new String[]{"businessKey", "业务编号"});
                defs.add(new String[]{"createTime", "到达时间"});
            }
            case "workflow.done.list" -> {
                // R3：补 instId 列；状态/时间列保持与前端一致。
                defs.add(new String[]{"taskId", "任务 ID"});
                defs.add(new String[]{"taskName", "任务名称"});
                defs.add(new String[]{"instId", "实例 ID"});
                defs.add(new String[]{"processInstanceId", "流程实例号"});
                defs.add(new String[]{"status", "状态"});
                defs.add(new String[]{"endTime", "办理时间"});
            }
            case "workflow.initiated.list" -> {
                defs.add(new String[]{"instId", "实例 ID"});
                defs.add(new String[]{"name", "标题"});
                defs.add(new String[]{"processName", "流程名称"});
                defs.add(new String[]{"sn", "流程编号"});
                defs.add(new String[]{"status", "状态"});
                defs.add(new String[]{"currentStepName", "当前步骤"});
                defs.add(new String[]{"businessType", "业务类型"});
                defs.add(new String[]{"startTime", "发起时间"});
            }
            default -> {
                defs.add(new String[]{"id", "编号"});
                defs.add(new String[]{"name", "名称"});
                defs.add(new String[]{"status", "状态"});
            }
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (String[] d : defs) {
            Map<String, Object> col = new LinkedHashMap<>();
            col.put("key", d[0]);
            col.put("label", d[1]);
            out.add(col);
        }
        return out;
    }

    private static String kpiLabel(String capabilityId) {
        return switch (capabilityId) {
            case "workflow.todo.list" -> "待办任务数";
            case "workflow.done.list" -> "已办任务数";
            case "workflow.initiated.list" -> "我发起的流程";
            default -> "记录数";
        };
    }

    private static String tableTitle(String capabilityId) {
        return switch (capabilityId) {
            case "workflow.todo.list" -> "我的待办任务";
            case "workflow.done.list" -> "我已办流程";
            case "workflow.initiated.list" -> "我发起的流程";
            default -> "查询结果";
        };
    }

    /** 经典页兜底路由（与前端 semantic/objects.ts 的 WORKFLOW_CLASSIC_ROUTES 一致）。 */
    public static String fallbackRoute(String capabilityId) {
        if (capabilityId == null) {
            return "/workflow/workflow/task";
        }
        return switch (capabilityId) {
            case "workflow.todo.list", "workflow.done.list" -> "/workflow/workflow/task";
            case "workflow.initiated.list", "workflow.inst.detail" -> "/workflow/workflow/mine";
            case "workflow.instance.start", "d30102.start",
                    // W5 发起前能力回经典发起页
                    "workflow.form.prefill", "workflow.precheck" -> "/workflow/workflow/start";
            case "workflow.ai.step", "d30103.save" -> "/ai/workflow";
            case "d30101.save" -> "/workflow/workflow/definition";
            // W5 审批相关能力（摘要/路由预演/直通 handoff）回经典审批中心
            case "workflow.task.brief", "workflow.route.evaluate",
                    "workflow.autoapprove.apply", "workflow.autoapprove.rollback" -> "/workflow/workflow/approval";
            // W5 审批后执行台账/派发回经典流程监控
            case "workflow.post.status", "workflow.post.dispatch" -> "/workflow/workflow/monitor";
            default -> "/workflow/workflow/task";
        };
    }

    private static Map<String, Object> metric(String label, Object value) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("label", label);
        m.put("value", value == null ? "—" : String.valueOf(value));
        return m;
    }

    private static String str(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return "";
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object v) {
        if (v instanceof Map<?, ?> m) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : m.entrySet()) {
                out.put(String.valueOf(e.getKey()), e.getValue());
            }
            return out;
        }
        return new LinkedHashMap<>();
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> asList(Object v) {
        if (!(v instanceof List<?> list)) {
            return List.of();
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object o : list) {
            if (o instanceof Map<?, ?> m) {
                Map<String, Object> item = new LinkedHashMap<>();
                for (Map.Entry<?, ?> e : m.entrySet()) {
                    item.put(String.valueOf(e.getKey()), e.getValue());
                }
                out.add(item);
            }
        }
        return out;
    }
}
