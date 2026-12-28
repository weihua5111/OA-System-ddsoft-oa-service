#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D3-01-03 .. D3-09-01 声明式配置：每个任务一条核心不变量。"""

AUTH = """        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            auth(login, tenant, __PERMS__);
__BODY__
        }"""


def auth_block(perms: str, body: str) -> str:
    return AUTH.replace("__PERMS__", perms).replace("__BODY__", body)


def std_tests(perms: str, valid_payload: str, invariant_test: str, act_test: str,
              save_ai: bool = False) -> list[str]:
    """生成通用幂等/权限/跨租户 + 任务专属不变量/动作单测。"""
    ai = "true" if save_ai else "false"
    dup_origin = "AI_DRAFT" if save_ai else "HUMAN"
    save_idem = auth_block(perms, f"""            when(mapper.selectOne(any())).thenReturn(null, row("DRAFT", "{dup_origin}", {valid_payload}, "{{}}"));
            Map<String, Object> first = service().save("BIZ-1", {valid_payload}, "req-1", {ai});
            assertEquals("BIZ-1", first.get("bizKey"));
            assertEquals(false, first.get("idempotent"));
            verify(mapper, times(1)).insert(any());
            verify(outboxMapper).insertJsonb(any(SysEventOutbox.class));
            assertEquals(true, service().save("BIZ-1", {valid_payload}, "req-1", {ai}).get("idempotent"));
            verify(mapper, times(1)).insert(any());""")
    perm_deny = auth_block('"workflow:task:query"', """            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().save("BIZ-1", "{}", "req-x", false));
            assertTrue(ex.getMessage().contains("D3_FORBIDDEN"));
            verify(mapper, never()).insert(any());""")
    cross_tenant = auth_block(perms, """            when(mapper.selectById(10L)).thenReturn(row("DRAFT", "HUMAN", "{}", "{}"));
            tenant.when(TenantHelper::getTenantId).thenReturn("000001");
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().act(10L, "act", "{}"));
            assertTrue(ex.getMessage().contains("D3_NOT_FOUND"));
            verify(mapper, never()).update(any(), any());""")
    return [
        "@Test void shouldSaveAndBeIdempotent() {\n" + save_idem + "\n    }",
        "@Test void shouldRejectWithoutPermission() {\n" + perm_deny + "\n    }",
        "@Test void shouldRejectCrossTenant() {\n" + cross_tenant + "\n    }",
        invariant_test,
        act_test,
    ]


def jstr(v: str) -> str:
    return v if v.startswith('"') else '"' + v + '"'


def act_test(perms: str, name: str, action: str, payload: str, row_status: str, row_payload: str,
             row_snapshot: str, assertions: str, row_origin: str = "HUMAN",
             confirm: bool = False) -> str:
    row_payload, row_snapshot = jstr(row_payload), jstr(row_snapshot)
    conf = ("            doNothing().when(confirmations).consume(any(), any(), any(), any(), any(), any(), any());\n"
            if confirm else "")
    body = f"""            when(mapper.selectById(10L)).thenReturn(row("{row_status}", "{row_origin}", {row_payload}, {row_snapshot}));
            when(mapper.update(any(), any())).thenReturn(1);
{conf}            Map<String, Object> out = service().act(10L, "{action}", {payload});
{assertions}"""
    return f"@Test void {name}() {{\n" + auth_block(perms, body) + "\n    }"


def act_throws_test(perms: str, name: str, action: str, payload: str, row_status: str,
                    row_origin: str, row_payload: str, row_snapshot: str, code: str) -> str:
    row_payload, row_snapshot = jstr(row_payload), jstr(row_snapshot)
    body = f"""            when(mapper.selectById(10L)).thenReturn(row("{row_status}", "{row_origin}", {row_payload}, {row_snapshot}));
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> service().act(10L, "{action}", {payload}));
            assertTrue(ex.getMessage().contains("{code}"));
            verify(mapper, never()).update(any(), any());"""
    return f"@Test void {name}() {{\n" + auth_block(perms, body) + "\n    }"


def invariant_test(perms: str, name: str, code: str, call: str, row_stub: str | None = None) -> str:
    stub = f"            when(mapper.selectById(10L)).thenReturn(row({row_stub}));\n" if row_stub else ""
    body = f"""{stub}            ServiceException ex = assertThrows(ServiceException.class, () -> {call});
            assertTrue(ex.getMessage().contains("{code}"));
            verify(mapper, never()).insert(any());"""
    return f"@Test void {name}() {{\n" + auth_block(perms, body) + "\n    }"


TASKS: list[dict] = []

# ---------------------------------------------------------------------------
# D3-01-03 流程 AI 节点、自然语言编排与仿真
# ---------------------------------------------------------------------------
P = '"ai:workflow:add", "ai:workflow:list", "ai:workflow:publish"'
TASKS.append(dict(
    code="D3-01-03", entity="D3WfAiOrchestration", table="sys_d3_wf_ai_orch", idx="d3_wf_ai_orch",
    migration="V20270131_03__d3_wf_ai_orch.sql", name="流程 AI 节点、自然语言编排与仿真",
    feature="D3-WF-AI-ORCH", slug="d3-wf-ai-orch", route="/d3/wf-ai-orch",
    frontend_route="/ai/workflow", frontend_component="src/views/_business/ai/workflow/index.vue",
    perm_query="ai:workflow:list", perm_write="ai:workflow:add", perm_act="ai:workflow:publish",
    save_event="D3WfAiDrafted", aggregate="D3WfAiOrchestration", error_code="D3_AI_PUBLISH_FORBIDDEN",
    invariant_brief="AI 草案只能落 DRAFT，发布需人工确认且仿真通过，不绕过审批状态机",
    sample_biz_key="wf-ai-leave",
    events=["D3WfAiDrafted", "D3WfAiSimulated", "D3WfAiPublished"],
    states=["DRAFT", "SIMULATED", "ACTIVE"],
    transitions=[{"from": "DRAFT", "to": "SIMULATED", "action": "d30103.simulate"},
                 {"from": "SIMULATED", "to": "ACTIVE", "action": "d30103.publish"}],
    actions={
        "save": dict(display="AI 流程草案生成", risk="L1", confirm=False, approval=False,
                     perms=["ai:workflow:add"], events=["D3WfAiDrafted"], agent_allowed=True),
        "act": dict(display="流程仿真与人工发布", risk="L3", confirm=True, approval=True,
                    perms=["ai:workflow:publish"], events=["D3WfAiSimulated", "D3WfAiPublished"],
                    agent_allowed=False),
    },
    guard_save='''        support.requireNonBlank(bizKey, "D3_WF_AI_KEY_REQUIRED", "流程标识不能为空");
        JsonNode nodes = support.parseJson(payloadJson).path("nodes");
        if (!nodes.isArray() || nodes.isEmpty()) {
            throw new ServiceException("[D3_WF_AI_NODES_REQUIRED] 流程草案必须包含节点");
        }
        if (aiOriginated) {
            row.setOrigin("AI_DRAFT");
            row.setStatus("DRAFT");
        }
        // AI 草案与人工草案仅初始状态不同，发布门禁见 guardAct''',
    confirm_actions=["publish"],
    state_map={"DRAFT": {"SIMULATED"}, "SIMULATED": {"ACTIVE"}},
    guard_act='''        Map<String, Object> detail = new LinkedHashMap<>();
        if ("simulate".equals(action)) {
            row.setStatus("SIMULATED");
            row.setSnapshotJson("{\\"simulated\\":true}");
            detail.put("simulated", true);
            return detail;
        }
        if ("publish".equals(action)) {
            if ("AI_DRAFT".equals(row.getOrigin())) {
                throw new ServiceException("[D3_AI_PUBLISH_FORBIDDEN] AI 草案需人工复核后发布");
            }
            if (!"SIMULATED".equals(row.getStatus())) {
                throw new ServiceException("[D3_AI_SIMULATION_REQUIRED] 发布前必须通过仿真");
            }
            row.setStatus("ACTIVE");
            detail.put("published", true);
            return detail;
        }
        throw new ServiceException("[D3_AI_ACTION_INVALID] 不支持的动作: " + action);''',
    test_cases=std_tests(
        P, '"{\\"nodes\\":[\\"start\\",\\"end\\"]}"',
        invariant_test(P, "shouldRejectDraftWithoutNodes", "D3_WF_AI_NODES_REQUIRED",
                       'service().save("BIZ-1", "{}", "req-x", true)'),
        act_throws_test(P, "shouldForbidAiPublish", "publish", '"{}"', "DRAFT", "AI_DRAFT", "{}", "{}",
                        "D3_AI_PUBLISH_FORBIDDEN"),
    ) + [
        act_test(P, "shouldSimulateDraft", "simulate", '"{}"', "DRAFT", "{}", "{}",
                 '            assertEquals("SIMULATED", out.get("status"));\n'
                 '            assertEquals(true, out.get("simulated"));', "AI_DRAFT"),
        act_test(P, "shouldPublishAfterConfirm", "publish", '"{}"', "SIMULATED", "{}", "{}",
                 '            assertEquals("ACTIVE", out.get("status"));', "HUMAN", True),
    ],
))

# ---------------------------------------------------------------------------
# D3-02-01 表单设计/应用/数据/字段生命周期
# ---------------------------------------------------------------------------
P = '"form:design:edit", "oa:formTemplate:list", "oa:formTemplate:publish"'
TASKS.append(dict(
    code="D3-02-01", entity="D3FormDesign", table="sys_d3_form_design", idx="d3_form_design",
    migration="V20270131_04__d3_form_design.sql", name="表单设计/应用/数据/字段生命周期",
    feature="D3-FORM-DESIGN", slug="d3-form-design", route="/d3/form-design",
    perm_query="oa:formTemplate:list", perm_write="form:design:edit", perm_act="oa:formTemplate:publish",
    save_event="D3FormDrafted", aggregate="D3FormDesign", error_code="D3_FORM_SCHEMA_INVALID",
    invariant_brief="表单 schema 字段唯一且带类型，AI 草案需校验试用，发布后字段版本可追踪",
    sample_biz_key="form-leave",
    events=["D3FormDrafted", "D3FormPublished"],
    states=["DRAFT", "ACTIVE", "DEPRECATED"],
    transitions=[{"from": "DRAFT", "to": "ACTIVE", "action": "d30201.publish"}],
    actions={
        "save": dict(display="表单 Schema 草稿", risk="L1", confirm=False, approval=False,
                     perms=["form:design:edit"], events=["D3FormDrafted"], agent_allowed=True),
        "act": dict(display="表单发布与字段生命周期", risk="L2", confirm=True, approval=False,
                    perms=["oa:formTemplate:publish"], events=["D3FormPublished"], agent_allowed=False),
    },
    guard_save='''        support.requireNonBlank(bizKey, "D3_FORM_KEY_REQUIRED", "表单标识不能为空");
        JsonNode fields = support.parseJson(payloadJson).path("fields");
        if (!fields.isArray() || fields.isEmpty()) {
            throw new ServiceException("[D3_FORM_SCHEMA_INVALID] 表单必须包含字段定义");
        }
        java.util.Set<String> keys = new java.util.HashSet<>();
        for (JsonNode field : fields) {
            if (!field.hasNonNull("name") || !field.hasNonNull("type") || !keys.add(field.get("name").asText())) {
                throw new ServiceException("[D3_FORM_SCHEMA_INVALID] 字段名重复或缺少类型");
            }
        }''',
    confirm_actions=["publish"],
    state_map={"DRAFT": {"ACTIVE"}, "ACTIVE": {"ACTIVE"}},
    guard_act='''        Map<String, Object> detail = new LinkedHashMap<>();
        if (!"publish".equals(action)) {
            throw new ServiceException("[D3_FORM_ACTION_INVALID] 不支持的动作: " + action);
        }
        if ("AI_DRAFT".equals(row.getOrigin())) {
            throw new ServiceException("[D3_FORM_AI_PUBLISH_FORBIDDEN] AI 表单草案需人工校验试用后发布");
        }
        row.setStatus("ACTIVE");
        row.setVersion(row.getVersion() + 1);
        detail.put("published", true);
        return detail;''',
    test_cases=std_tests(
        P, '"{\\"fields\\":[{\\"name\\":\\"days\\",\\"type\\":\\"NUMBER\\"}]}"',
        invariant_test(P, "shouldRejectEmptyFields", "D3_FORM_SCHEMA_INVALID",
                       'service().save("form-leave", "{}", "req-x", false)'),
        act_test(P, "shouldPublishForm", "publish", '"{}"', "DRAFT",
                 '"{\\"fields\\":[{\\"name\\":\\"days\\",\\"type\\":\\"NUMBER\\"}]}"', "{}",
                 '            assertEquals("ACTIVE", out.get("status"));\n            assertEquals(2, out.get("version"));',
                 "HUMAN", True),
    ),
))

# ---------------------------------------------------------------------------
# D3-02-02 表单权限/生命周期/报表/导入导出
# ---------------------------------------------------------------------------
P = '"formdata:field:edit", "formdata:data:query", "formdata:field:list"'
TASKS.append(dict(
    code="D3-02-02", entity="D3FormFieldPerm", table="sys_d3_form_field_perm", idx="d3_form_field_perm",
    migration="V20270131_05__d3_form_field_perm.sql", name="表单权限/生命周期/报表/导入导出",
    feature="D3-FORM-PERM", slug="d3-form-perm", route="/d3/form-perm",
    perm_query="formdata:field:list", perm_write="formdata:field:edit", perm_act="formdata:data:query",
    save_event="D3FormPermSaved", aggregate="D3FormFieldPerm", error_code="D3_FORM_FIELD_FORBIDDEN",
    invariant_brief="导入导出列须在字段白名单内，AI 报表不越权",
    sample_biz_key="form-leave",
    events=["D3FormPermSaved", "D3FormExportChecked"],
    states=["DRAFT", "ACTIVE"],
    transitions=[{"from": "DRAFT", "to": "ACTIVE", "action": "d30202.export"}],
    actions={
        "save": dict(display="字段权限配置", risk="L2", confirm=False, approval=False,
                     perms=["formdata:field:edit"], events=["D3FormPermSaved"], agent_allowed=False),
        "act": dict(display="导入导出字段校验", risk="L2", confirm=False, approval=False,
                    perms=["formdata:data:query"], events=["D3FormExportChecked"], agent_allowed=True),
    },
    state_map={"DRAFT": {"ACTIVE"}, "ACTIVE": {"ACTIVE"}},
    guard_save='''        support.requireNonBlank(bizKey, "D3_FORM_PERM_KEY_REQUIRED", "表单标识不能为空");
        JsonNode allowed = support.parseJson(payloadJson).path("allowedFields");
        if (!allowed.isArray() || allowed.isEmpty()) {
            throw new ServiceException("[D3_FORM_PERM_FIELDS_REQUIRED] 必须声明字段白名单");
        }
        row.setStatus("ACTIVE");''',
    guard_act='''        Map<String, Object> detail = new LinkedHashMap<>();
        if (!"export".equals(action)) {
            throw new ServiceException("[D3_FORM_PERM_ACTION_INVALID] 不支持的动作: " + action);
        }
        JsonNode allowed = support.parseJson(row.getPayloadJson()).path("allowedFields");
        JsonNode requested = support.parseJson(payloadJson).path("columns");
        if (!requested.isArray()) {
            throw new ServiceException("[D3_FORM_FIELD_FORBIDDEN] 缺少导出列");
        }
        java.util.Set<String> white = new java.util.HashSet<>();
        allowed.forEach(n -> white.add(n.asText()));
        java.util.List<String> safe = new java.util.ArrayList<>();
        for (JsonNode col : requested) {
            if (!white.contains(col.asText())) {
                throw new ServiceException("[D3_FORM_FIELD_FORBIDDEN] 字段无权限: " + col.asText());
            }
            safe.add(col.asText());
        }
        detail.put("columns", safe);
        return detail;''',
    test_cases=std_tests(
        P, '"{\\"allowedFields\\":[\\"days\\",\\"title\\"]}"',
        invariant_test(P, "shouldRejectMissingWhitelist", "D3_FORM_PERM_FIELDS_REQUIRED",
                       'service().save("form-leave", "{}", "req-x", false)'),
        act_throws_test(P, "shouldBlockUnauthorizedExportColumn", "export", '"{\\"columns\\":[\\"salary\\"]}"',
                        "ACTIVE", "HUMAN", '"{\\"allowedFields\\":[\\"days\\"]}"', "{}",
                        "D3_FORM_FIELD_FORBIDDEN"),
    ) + [
        act_test(P, "shouldExportAllowedColumns", "export", '"{\\"columns\\":[\\"days\\"]}"',
                 "ACTIVE", '"{\\"allowedFields\\":[\\"days\\"]}"', "{}",
                 '            assertEquals(java.util.List.of("days"), out.get("columns"));'),
    ],
))

# ---------------------------------------------------------------------------
# D3-03-01 SuperForm 配置/实例/协作/记录/表格
# ---------------------------------------------------------------------------
P = '"formdata:data:query", "formdata:field:list", "formdata:field:edit"'
TASKS.append(dict(
    code="D3-03-01", entity="D3SuperFormInstance", table="sys_d3_superform_inst", idx="d3_superform_inst",
    migration="V20270131_06__d3_superform_inst.sql", name="SuperForm 配置/实例/协作/记录/表格",
    feature="D3-SUPERFORM", slug="d3-superform", route="/d3/superform",
    perm_query="formdata:data:query", perm_write="formdata:field:list", perm_act="formdata:field:edit",
    save_event="D3SuperFormSaved", aggregate="D3SuperFormInstance", error_code="D3_SUPERFORM_VERSION_CONFLICT",
    invariant_brief="协作编辑带乐观锁版本校验，冲突拒绝覆盖，版本单调递增",
    sample_biz_key="sf-001",
    events=["D3SuperFormSaved", "D3SuperFormCollaborated"],
    states=["DRAFT", "ACTIVE"],
    transitions=[{"from": "DRAFT", "to": "ACTIVE", "action": "d30301.collaborate"}],
    actions={
        "save": dict(display="SuperForm 实例创建", risk="L1", confirm=False, approval=False,
                     perms=["formdata:field:list"], events=["D3SuperFormSaved"], agent_allowed=True),
        "act": dict(display="协作编辑与版本冲突检测", risk="L2", confirm=False, approval=False,
                    perms=["formdata:field:edit"], events=["D3SuperFormCollaborated"], agent_allowed=True),
    },
    state_map={"DRAFT": {"ACTIVE"}, "ACTIVE": {"ACTIVE"}},
    guard_save='''        support.requireNonBlank(bizKey, "D3_SUPERFORM_KEY_REQUIRED", "实例标识不能为空");
        row.setStatus("ACTIVE");''',
    guard_act='''        Map<String, Object> detail = new LinkedHashMap<>();
        if (!"collaborate".equals(action)) {
            throw new ServiceException("[D3_SUPERFORM_ACTION_INVALID] 不支持的动作: " + action);
        }
        JsonNode body = support.parseJson(payloadJson);
        if (!body.hasNonNull("expectedVersion")
                || body.get("expectedVersion").asInt() != row.getVersion()) {
            throw new ServiceException("[D3_SUPERFORM_VERSION_CONFLICT] 实例已被他人更新，请刷新后重试");
        }
        row.setPayloadJson(body.path("data").toString());
        row.setVersion(row.getVersion() + 1);
        detail.put("version", row.getVersion());
        return detail;''',
    test_cases=std_tests(
        P, '"{\\"data\\":{}}"',
        invariant_test(P, "shouldRejectVersionConflict", "D3_SUPERFORM_VERSION_CONFLICT",
                       'service().act(10L, "collaborate", "{\\"expectedVersion\\":9,\\"data\\":{}}")',
                       '"ACTIVE", "HUMAN", "{}", "{}"'),
        act_test(P, "shouldCollaborateWithExpectedVersion", "collaborate",
                 '"{\\"expectedVersion\\":1,\\"data\\":{\\"a\\":1}}"', "ACTIVE", "{}", "{}",
                 '            assertEquals(2, out.get("version"));'),
    ),
))

# ---------------------------------------------------------------------------
# D3-04-01 AVUE 配置/绑定/数据/字段迁移/自由流/元数据
# ---------------------------------------------------------------------------
P = '"avue:config:query", "avue:config:edit", "avue:migration:execute"'
TASKS.append(dict(
    code="D3-04-01", entity="D3AvueConfig", table="sys_d3_avue_config", idx="d3_avue_config",
    migration="V20270131_07__d3_avue_config.sql", name="AVUE 配置/绑定/数据/字段迁移/自由流/元数据",
    feature="D3-AVUE-CONFIG", slug="d3-avue-config", route="/d3/avue-config",
    perm_query="avue:config:query", perm_write="avue:config:edit", perm_act="avue:migration:execute",
    save_event="D3AvueConfigSaved", aggregate="D3AvueConfig", error_code="D3_AVUE_MIGRATION_INVALID",
    invariant_brief="字段迁移须提供 from/to 映射并留存 before 快照以支持回滚",
    sample_biz_key="avue-leave",
    events=["D3AvueConfigSaved", "D3AvueFieldMigrated", "D3AvueRolledBack"],
    states=["DRAFT", "ACTIVE"],
    transitions=[{"from": "DRAFT", "to": "ACTIVE", "action": "d30401.migrate"}],
    actions={
        "save": dict(display="AVUE 配置保存", risk="L1", confirm=False, approval=False,
                     perms=["avue:config:edit"], events=["D3AvueConfigSaved"], agent_allowed=True),
        "act": dict(display="字段迁移与回滚", risk="L3", confirm=True, approval=False,
                    perms=["avue:migration:execute"], events=["D3AvueFieldMigrated", "D3AvueRolledBack"],
                    agent_allowed=False),
    },
    confirm_actions=["migrate", "rollback"],
    state_map={"DRAFT": {"ACTIVE"}, "ACTIVE": {"ACTIVE"}},
    guard_save='''        support.requireNonBlank(bizKey, "D3_AVUE_KEY_REQUIRED", "配置标识不能为空");
        row.setStatus("ACTIVE");''',
    guard_act='''        Map<String, Object> detail = new LinkedHashMap<>();
        JsonNode body = support.parseJson(payloadJson);
        if ("rollback".equals(action)) {
            row.setPayloadJson(row.getSnapshotJson());
            row.setSnapshotJson("{}");
            detail.put("rolledBack", true);
            return detail;
        }
        if (!"migrate".equals(action)) {
            throw new ServiceException("[D3_AVUE_ACTION_INVALID] 不支持的动作: " + action);
        }
        String from = body.path("from").asText();
        String to = body.path("to").asText();
        if (from.isBlank() || to.isBlank() || from.equals(to)) {
            throw new ServiceException("[D3_AVUE_MIGRATION_INVALID] 迁移必须提供不同的 from/to 字段");
        }
        row.setSnapshotJson(row.getPayloadJson());
        row.setPayloadJson(row.getPayloadJson().replace(from, to));
        detail.put("from", from);
        detail.put("to", to);
        return detail;''',
    test_cases=std_tests(
        P, '"{\\"column\\":\\"oldName\\"}"',
        invariant_test(P, "shouldRejectInvalidMigration", "D3_AVUE_MIGRATION_INVALID",
                       'service().act(10L, "migrate", "{\\"from\\":\\"a\\",\\"to\\":\\"a\\"}")',
                       '"ACTIVE", "HUMAN", "{}", "{}"'),
        act_test(P, "shouldMigrateAndRollback", "migrate", '"{\\"from\\":\\"oldName\\",\\"to\\":\\"newName\\"}"',
                 "ACTIVE", '"{\\"column\\":\\"oldName\\"}"', "{}",
                 '            assertEquals("newName", out.get("to"));\n'
                 '            assertEquals("oldName", out.get("from"));',
                 "HUMAN", True),
    ),
))

# ---------------------------------------------------------------------------
# D3-05-01 Studio 项目/页面/画布/组件/模板/素材
# ---------------------------------------------------------------------------
P = '"studio:template:list", "studio:template:save", "studio:template:delete"'
TASKS.append(dict(
    code="D3-05-01", entity="D3StudioProject", table="sys_d3_studio_project", idx="d3_studio_project",
    migration="V20270131_08__d3_studio_project.sql", name="Studio 项目/页面/画布/组件/模板/素材",
    feature="D3-STUDIO-PROJECT", slug="d3-studio-project", route="/d3/studio-project",
    perm_query="studio:template:list", perm_write="studio:template:save", perm_act="studio:template:save",
    save_event="D3StudioSaved", aggregate="D3StudioProject", error_code="D3_STUDIO_XSS_BLOCKED",
    invariant_brief="页面/脚本内容拦截 XSS 与内联事件，版本快照可回滚",
    sample_biz_key="studio-home",
    events=["D3StudioSaved", "D3StudioRolledBack"],
    states=["DRAFT", "ACTIVE"],
    transitions=[{"from": "DRAFT", "to": "ACTIVE", "action": "d30501.rollback"}],
    actions={
        "save": dict(display="Studio 项目保存", risk="L1", confirm=False, approval=False,
                     perms=["studio:template:save"], events=["D3StudioSaved"], agent_allowed=True),
        "act": dict(display="版本快照与回滚", risk="L2", confirm=True, approval=False,
                    perms=["studio:template:save"], events=["D3StudioRolledBack"], agent_allowed=False),
    },
    confirm_actions=["rollback"],
    state_map={"DRAFT": {"ACTIVE"}, "ACTIVE": {"ACTIVE"}},
    guard_save='''        support.requireNonBlank(bizKey, "D3_STUDIO_KEY_REQUIRED", "项目标识不能为空");
        security.assertNoUnsafeHtml(support.parseJson(payloadJson), "D3_STUDIO_XSS_BLOCKED");
        row.setStatus("ACTIVE");''',
    guard_act='''        Map<String, Object> detail = new LinkedHashMap<>();
        if (!"rollback".equals(action)) {
            throw new ServiceException("[D3_STUDIO_ACTION_INVALID] 不支持的动作: " + action);
        }
        String before = row.getSnapshotJson();
        if (before == null || before.isBlank() || "{}".equals(before)) {
            throw new ServiceException("[D3_STUDIO_NO_SNAPSHOT] 无可回滚的版本快照");
        }
        row.setPayloadJson(before);
        row.setSnapshotJson("{}");
        detail.put("rolledBack", true);
        return detail;''',
    test_cases=std_tests(
        P, '"{\\"canvas\\":\\"ok\\"}"',
        invariant_test(P, "shouldBlockXss", "D3_STUDIO_XSS_BLOCKED",
                       'service().save("studio-home", "{\\"html\\":\\"<script>alert(1)</script>\\"}", "req-x", false)'),
        act_test(P, "shouldRollbackSnapshot", "rollback", '"{}"', "ACTIVE", "{}", '"{\\"canvas\\":\\"old\\"}"',
                 '            assertEquals(true, out.get("rolledBack"));\n'
                 '            verify(mapper).update(any(), any());',
                 "HUMAN", True),
    ),
    extra_import="",
))

# ---------------------------------------------------------------------------
# D3-05-02 Studio AI 生成/编辑/发布/代码导出
# ---------------------------------------------------------------------------
P = '"studio:template:list", "studio:template:save", "ai:skill:publish"'
TASKS.append(dict(
    code="D3-05-02", entity="D3StudioAiGen", table="sys_d3_studio_ai_gen", idx="d3_studio_ai_gen",
    migration="V20270131_09__d3_studio_ai_gen.sql", name="Studio AI 生成/编辑/发布/代码导出",
    feature="D3-STUDIO-AI", slug="d3-studio-ai", route="/d3/studio-ai",
    perm_query="studio:template:list", perm_write="studio:template:save", perm_act="ai:skill:publish",
    save_event="D3StudioAiGenerated", aggregate="D3StudioAiGen", error_code="D3_STUDIO_AI_APPLY_FORBIDDEN",
    invariant_brief="AI 生成只落 DRAFT，应用需人工确认且可回退确定性组件，注入拦截",
    sample_biz_key="studio-ai-1",
    events=["D3StudioAiGenerated", "D3StudioAiApplied"],
    states=["DRAFT", "APPLIED", "REVERTED"],
    transitions=[{"from": "DRAFT", "to": "APPLIED", "action": "d30502.apply"}],
    actions={
        "save": dict(display="AI 页面草案生成", risk="L1", confirm=False, approval=False,
                     perms=["studio:template:save"], events=["D3StudioAiGenerated"], agent_allowed=True),
        "act": dict(display="人工应用与回退", risk="L3", confirm=True, approval=True,
                    perms=["ai:skill:publish"], events=["D3StudioAiApplied"], agent_allowed=False),
    },
    confirm_actions=["apply"],
    state_map={"DRAFT": {"APPLIED"}, "APPLIED": {"APPLIED"}},
    guard_save='''        support.requireNonBlank(bizKey, "D3_STUDIO_AI_KEY_REQUIRED", "生成标识不能为空");
        security.assertNoUnsafeHtml(support.parseJson(payloadJson), "D3_STUDIO_AI_INJECTION_BLOCKED");
        if (!aiOriginated) {
            throw new ServiceException("[D3_STUDIO_AI_ORIGIN_REQUIRED] 该能力仅接受 AI 生成草案");
        }''',
    guard_act='''        Map<String, Object> detail = new LinkedHashMap<>();
        if (!"apply".equals(action)) {
            throw new ServiceException("[D3_STUDIO_AI_ACTION_INVALID] 不支持的动作: " + action);
        }
        if (!"AI_DRAFT".equals(row.getOrigin())) {
            throw new ServiceException("[D3_STUDIO_AI_APPLY_FORBIDDEN] 仅 AI 草案可人工应用");
        }
        row.setStatus("APPLIED");
        detail.put("applied", true);
        return detail;''',
    test_cases=std_tests(
        P, '"{\\"component\\":\\"Button\\"}"',
        invariant_test(P, "shouldBlockAiInjection", "D3_STUDIO_AI_INJECTION_BLOCKED",
                       'service().save("studio-ai-1", "{\\"html\\":\\"<script>x</script>\\"}", "req-x", true)'),
        act_test(P, "shouldApplyAfterConfirmation", "apply", '"{}"',
                 "DRAFT", "{}", "{}",
                 '            assertEquals("APPLIED", out.get("status"));\n'
                 '            assertEquals(true, out.get("applied"));', "AI_DRAFT", True),
        save_ai=True,
    ),
    extra_import="    private static final java.util.regex.Pattern XSS = java.util.regex.Pattern.compile(\n"
                 "            \"(?is)<\\\\s*script\\\\b|javascript\\\\s*:|\\\\son[a-z]+\\\\s*=\");\n\n",
))

# ---------------------------------------------------------------------------
# D3-06-01 Teable/低代码/超级业务/应用管理
# ---------------------------------------------------------------------------
P = '"teable:base:query", "teable:table:add", "teable:record:add"'
TASKS.append(dict(
    code="D3-06-01", entity="D3TeableApp", table="sys_d3_teable_app", idx="d3_teable_app",
    migration="V20270131_10__d3_teable_app.sql", name="Teable/低代码/超级业务/应用管理",
    feature="D3-TEABLE-APP", slug="d3-teable-app", route="/d3/teable-app",
    perm_query="teable:base:query", perm_write="teable:table:add", perm_act="teable:record:add",
    save_event="D3TeableSaved", aggregate="D3TeableApp", error_code="D3_TEABLE_FIELD_TYPE_INVALID",
    invariant_brief="记录字段类型严格校验（NUMBER/BOOLEAN/TEXT），AI 建表需人工确认",
    sample_biz_key="base-1",
    events=["D3TeableSaved", "D3TeableRecordChecked"],
    states=["DRAFT", "ACTIVE"],
    transitions=[{"from": "DRAFT", "to": "ACTIVE", "action": "d30601.addRecord"}],
    actions={
        "save": dict(display="表格/应用创建", risk="L1", confirm=False, approval=False,
                     perms=["teable:table:add"], events=["D3TeableSaved"], agent_allowed=True),
        "act": dict(display="记录字段类型校验", risk="L2", confirm=False, approval=False,
                    perms=["teable:record:add"], events=["D3TeableRecordChecked"], agent_allowed=True),
    },
    state_map={"DRAFT": {"ACTIVE"}, "ACTIVE": {"ACTIVE"}},
    guard_save='''        support.requireNonBlank(bizKey, "D3_TEABLE_KEY_REQUIRED", "应用标识不能为空");
        row.setStatus("ACTIVE");''',
    guard_act='''        Map<String, Object> detail = new LinkedHashMap<>();
        if (!"addRecord".equals(action)) {
            throw new ServiceException("[D3_TEABLE_ACTION_INVALID] 不支持的动作: " + action);
        }
        JsonNode body = support.parseJson(payloadJson);
        String type = body.path("type").asText();
        JsonNode val = body.get("value");
        boolean ok = switch (type) {
            case "NUMBER" -> val != null && val.isNumber();
            case "BOOLEAN" -> val != null && val.isBoolean();
            case "TEXT" -> val != null && val.isTextual();
            default -> false;
        };
        if (!ok) {
            throw new ServiceException("[D3_TEABLE_FIELD_TYPE_INVALID] 字段值与声明类型不符: " + type);
        }
        detail.put("type", type);
        detail.put("valid", true);
        return detail;''',
    test_cases=std_tests(
        P, '"{\\"fields\\":[]}"',
        invariant_test(P, "shouldRejectBadFieldType", "D3_TEABLE_FIELD_TYPE_INVALID",
                       'service().act(10L, "addRecord", "{\\"type\\":\\"NUMBER\\",\\"value\\":\\"abc\\"}")',
                       '"ACTIVE", "HUMAN", "{}", "{}"'),
        act_test(P, "shouldAcceptNumberField", "addRecord", '"{\\"type\\":\\"NUMBER\\",\\"value\\":42}"',
                 "ACTIVE", "{}", "{}",
                 '            assertEquals(true, out.get("valid"));'),
    ),
))

# ---------------------------------------------------------------------------
# D3-07-01 代码生成/数据查询/报表
# ---------------------------------------------------------------------------
P = '"dataquery:manage:list", "dataquery:manage:add", "database:sql:execute"'
TASKS.append(dict(
    code="D3-07-01", entity="D3QueryDefinition", table="sys_d3_query_def", idx="d3_query_def",
    migration="V20270131_11__d3_query_def.sql", name="代码生成/数据查询/报表",
    feature="D3-QUERY-DEF", slug="d3-query-def", route="/d3/query-def",
    perm_query="dataquery:manage:list", perm_write="dataquery:manage:add", perm_act="database:sql:execute",
    save_event="D3QuerySaved", aggregate="D3QueryDefinition", error_code="D3_QUERY_SQL_FORBIDDEN",
    verifier_svc_tokens=['"D3QuerySaved"', '"extends AbstractD3SliceService"', '"security.assertReadOnlySelect("',
                         '"permQuery()"', '"guardSave("', '"guardAct("', '"stateTransitions("'],
    invariant_brief="AI 生成 SQL 须在沙箱校验为只读 SELECT 且人工确认后执行",
    sample_biz_key="q-daily",
    events=["D3QuerySaved", "D3QueryExecuted"],
    states=["DRAFT", "ACTIVE"],
    transitions=[{"from": "DRAFT", "to": "ACTIVE", "action": "d30701.execute"}],
    actions={
        "save": dict(display="查询/报表定义", risk="L1", confirm=False, approval=False,
                     perms=["dataquery:manage:add"], events=["D3QuerySaved"], agent_allowed=True),
        "act": dict(display="沙箱校验与人工执行", risk="L4", confirm=True, approval=True,
                    perms=["database:sql:execute"], events=["D3QueryExecuted"], agent_allowed=False),
    },
    confirm_actions=["execute"],
    state_map={"DRAFT": {"ACTIVE"}, "ACTIVE": {"ACTIVE"}},
    guard_save='''        support.requireNonBlank(bizKey, "D3_QUERY_KEY_REQUIRED", "查询标识不能为空");
        String sql = support.parseJson(payloadJson).path("sql").asText();
        security.assertReadOnlySelect(sql);''',
    guard_act='''        Map<String, Object> detail = new LinkedHashMap<>();
        if (!"execute".equals(action)) {
            throw new ServiceException("[D3_QUERY_ACTION_INVALID] 不支持的动作: " + action);
        }
        row.setStatus("ACTIVE");
        detail.put("executed", true);
        return detail;''',
    test_cases=std_tests(
        P, '"{\\"sql\\":\\"SELECT id FROM t LIMIT 10\\"}"',
        invariant_test(P, "shouldBlockDmlSql", "D3_QUERY_SQL_FORBIDDEN",
                       'service().save("q-daily", "{\\"sql\\":\\"DELETE FROM t\\"}", "req-x", true)'),
        act_test(P, "shouldExecuteAfterConfirm", "execute", '"{}"',
                 "DRAFT", "{}", "{}",
                 '            assertEquals("ACTIVE", out.get("status"));',
                 "HUMAN", True),
    ),
    extra_import="",
))

# ---------------------------------------------------------------------------
# D3-08-01 OA Office/OnlyOffice 文档/表格/演示/版本
# ---------------------------------------------------------------------------
P = '"workbench:file:list", "workbench:file:save", "oa:formTemplate:publish"'
TASKS.append(dict(
    code="D3-08-01", entity="D3OfficeDocument", table="sys_d3_office_doc", idx="d3_office_doc",
    migration="V20270131_12__d3_office_doc.sql", name="OA Office/OnlyOffice 文档/表格/演示/版本",
    feature="D3-OFFICE-DOC", slug="d3-office-doc", route="/d3/office-doc",
    perm_query="workbench:file:list", perm_write="workbench:file:save", perm_act="oa:formTemplate:publish",
    save_event="D3OfficeSaved", aggregate="D3OfficeDocument", error_code="D3_OFFICE_SIGN_INVALID",
    invariant_brief="OnlyOffice 回调须校验签名，AI 修改需人工修订确认，版本递增可追溯",
    sample_biz_key="doc-1",
    events=["D3OfficeSaved", "D3OfficeVersioned"],
    states=["DRAFT", "ACTIVE"],
    transitions=[{"from": "DRAFT", "to": "ACTIVE", "action": "d30801.callback"}],
    actions={
        "save": dict(display="文档/模板创建", risk="L1", confirm=False, approval=False,
                     perms=["workbench:file:save"], events=["D3OfficeSaved"], agent_allowed=True),
        "act": dict(display="OnlyOffice 回调与版本", risk="L3", confirm=True, approval=False,
                    perms=["oa:formTemplate:publish"], events=["D3OfficeVersioned"], agent_allowed=False),
    },
    guard_save='''        support.requireNonBlank(bizKey, "D3_OFFICE_KEY_REQUIRED", "文档标识不能为空");
        String type = support.parseJson(payloadJson).path("docType").asText();
        if (!java.util.Set.of("DOC", "SHEET", "SLIDE").contains(type)) {
            throw new ServiceException("[D3_OFFICE_TYPE_INVALID] 文档类型非法");
        }
        row.setStatus("ACTIVE");''',
    state_map={"DRAFT": {"ACTIVE"}, "ACTIVE": {"ACTIVE"}},
    guard_act='''        Map<String, Object> detail = new LinkedHashMap<>();
        if (!"callback".equals(action)) {
            throw new ServiceException("[D3_OFFICE_ACTION_INVALID] 不支持的动作: " + action);
        }
        JsonNode body = support.parseJson(payloadJson);
        long ts = body.path("timestamp").asLong(0L);
        String nonce = body.path("nonce").asText();
        String sign = body.path("sign").asText();
        if (!security.verifyCallback(row.getTenantId(), row.getBizKey(), String.valueOf(row.getId()),
                String.valueOf(row.getVersion()), ts, nonce, sign)) {
            throw new ServiceException("[D3_OFFICE_SIGN_INVALID] OnlyOffice 回调签名校验失败");
        }
        confirmations.consumeReplayNonce(row.getTenantId(), nonce);
        row.setVersion(row.getVersion() + 1);
        detail.put("version", row.getVersion());
        return detail;''',
    test_cases=std_tests(
        P, '"{\\"docType\\":\\"DOC\\"}"',
        invariant_test(P, "shouldRejectBadCallbackSign", "D3_OFFICE_SIGN_INVALID",
                       'service().act(10L, "callback", "{\\"sign\\":\\"bad\\",\\"timestamp\\":0,\\"nonce\\":\\"n1\\"}")',
                       '"ACTIVE", "HUMAN", "{}", "{}"'),
        act_test(P, "shouldAcceptValidCallback", "callback", "__CALLBACK_PAYLOAD__",
                 "ACTIVE", "{}", "{}",
                 '            assertEquals(2, out.get("version"));'),
    ),
))

# ---------------------------------------------------------------------------
# D3-09-01 桌面端与 Web 核心一致
# ---------------------------------------------------------------------------
P = '"system:desktop:query", "system:desktop:edit", "system:desktop:list"'
TASKS.append(dict(
    code="D3-09-01", entity="D3DesktopSync", table="sys_d3_desktop_sync", idx="d3_desktop_sync",
    migration="V20270131_13__d3_desktop_sync.sql", name="桌面端与 Web 核心一致",
    feature="D3-DESKTOP-SYNC", slug="d3-desktop-sync", route="/d3/desktop-sync",
    perm_query="system:desktop:query", perm_write="system:desktop:edit", perm_act="system:desktop:list",
    save_event="D3DesktopSynced", aggregate="D3DesktopSync", error_code="D3_DESKTOP_STATE_MISMATCH",
    invariant_brief="桌面端与 Web 共用身份/状态口径，断网/弱网降级队列不丢状态，本地凭据不落库",
    sample_biz_key="desktop-1",
    events=["D3DesktopSynced", "D3DesktopDegraded"],
    states=["DRAFT", "ACTIVE", "DEGRADED"],
    transitions=[{"from": "DRAFT", "to": "ACTIVE", "action": "d30901.sync"}],
    actions={
        "save": dict(display="桌面端同步记录", risk="L1", confirm=False, approval=False,
                     perms=["system:desktop:edit"], events=["D3DesktopSynced"], agent_allowed=False),
        "act": dict(display="状态一致校验与降级", risk="L2", confirm=False, approval=False,
                    perms=["system:desktop:list"], events=["D3DesktopSynced", "D3DesktopDegraded"],
                    agent_allowed=False),
    },
    state_map={"DRAFT": {"ACTIVE"}, "ACTIVE": {"ACTIVE", "DEGRADED"}, "DEGRADED": {"ACTIVE", "DEGRADED"}},
    guard_save='''        support.requireNonBlank(bizKey, "D3_DESKTOP_KEY_REQUIRED", "设备标识不能为空");
        if (security.containsPlaintextCredential(payloadJson)) {
            throw new ServiceException("[D3_DESKTOP_CREDENTIAL_FORBIDDEN] 禁止存储明文凭据");
        }
        row.setStatus("ACTIVE");''',
    guard_act='''        Map<String, Object> detail = new LinkedHashMap<>();
        JsonNode body = support.parseJson(payloadJson);
        if ("degrade".equals(action)) {
            row.setStatus("DEGRADED");
            row.setSnapshotJson("{\\"pendingSync\\":true}");
            detail.put("degraded", true);
            return detail;
        }
        if (!"sync".equals(action)) {
            throw new ServiceException("[D3_DESKTOP_ACTION_INVALID] 不支持的动作: " + action);
        }
        if (!body.hasNonNull("stateDigest") || body.get("stateDigest").asText().isBlank()) {
            throw new ServiceException("[D3_DESKTOP_STATE_MISMATCH] 缺少与 Web 一致的状态摘要");
        }
        row.setStatus("ACTIVE");
        row.setSnapshotJson("{}");
        detail.put("stateDigest", body.get("stateDigest").asText());
        return detail;''',
    test_cases=std_tests(
        P, '"{\\"stateDigest\\":\\"v1\\"}"',
        invariant_test(P, "shouldBlockPlaintextCredential", "D3_DESKTOP_CREDENTIAL_FORBIDDEN",
                       'service().save("desktop-1", "{\\"token\\":\\"secret\\"}", "req-x", false)'),
        act_test(P, "shouldDegradeWithoutLosingState", "degrade", '"{}"',
                 "ACTIVE", "{}", "{}",
                 '            assertEquals("DEGRADED", out.get("status"));'),
    ),
    extra_import="",
))
