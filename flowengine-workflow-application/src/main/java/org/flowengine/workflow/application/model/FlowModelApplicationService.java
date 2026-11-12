package org.flowengine.workflow.application.model;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.PageResult;
import org.flowengine.workflow.application.workflow.converter.ModelBusinessFieldConverter;
import org.flowengine.workflow.application.model.dto.FlowCategoryDTO;
import org.flowengine.workflow.application.model.dto.FlowModelDTO;
import org.flowengine.workflow.application.model.dto.FlowModelVersionDTO;
import org.flowengine.workflow.application.model.dto.ModelOpLogDTO;
import org.flowengine.workflow.application.model.request.FlowCategoryCreateRequest;
import org.flowengine.workflow.application.model.request.FlowModelCreateRequest;
import org.flowengine.workflow.application.model.request.FlowModelUpdateRequest;
import org.flowengine.workflow.application.model.request.FlowModelXmlRequest;
import org.flowengine.workflow.application.model.util.BpmnValidationExceptionTranslator;
import org.flowengine.workflow.application.step.dto.WorkflowWorkNameExpressionDTO;
import org.flowengine.workflow.application.step.dto.WorkflowWorkNameExpressionSaveRequest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.domain.model.definition.Category;
import org.flowengine.workflow.domain.model.definition.ModelOpLog;
import org.flowengine.workflow.domain.model.definition.WorkflowModel;
import org.flowengine.workflow.domain.repository.CategoryRepository;
import org.flowengine.workflow.domain.repository.ModelOpLogRepository;
import org.flowengine.workflow.domain.repository.WorkflowModelRepository;
import org.flowengine.workflow.domain.model.definition.ProcInfo;
import org.flowengine.workflow.domain.model.definition.WorkNameExpression;
import org.flowengine.workflow.domain.model.user.SysUser;
import org.flowengine.workflow.domain.repository.ProcInfoRepository;
import org.flowengine.workflow.domain.repository.WorkNameExpressionRepository;
import org.flowengine.workflow.domain.repository.SysUserRepository;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowable.engine.repository.Deployment;
import org.flowable.engine.repository.DeploymentBuilder;
import org.flowable.engine.RepositoryService;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import cn.dev33.satoken.stp.StpUtil;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.XMLConstants;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * 流程模型应用服务
 * 提供流程模型的CRUD、导入导出、部署等操作
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class FlowModelApplicationService {

    // 2026-09-04 DDD 分层整改：Mapper 替换为 Repository 接口
    private final WorkflowModelRepository workflowModelRepository;
    private final ModelOpLogRepository modelOpLogRepository;
    private final CategoryRepository categoryRepository;
    private final ProcInfoRepository procInfoRepository;
    private final FlowableEngineGateway flowableEngineGateway;
    private final RepositoryService repositoryService;
    private final WorkNameExpressionRepository workNameExpressionRepository;
    private final SysUserRepository sysUserRepository;
    private final ObjectMapper objectMapper;
    /**
     * 20260729-版本化部署：复制 step_setting 时使用。
     */
    /**
 * PR #5 状态：所有 step setting 读写统一走 legacy repository
 * （{@code fe_wf_step_setting_legacy}）。
 */
    private final org.flowengine.workflow.domain.repository.StepSettingRepository stepSettingLegacyRepository;

    /**
     * 用于把磁盘IO排除在事务之外后，显式划定数据库部分的边界。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    private final PlatformTransactionManager transactionManager;

    /**
     * 20260730-best practice：Redisson 分布式锁客户端。
     * <p>
     * 用于 deployWithInfo() 跨实例串行化同一 modelKey 的部署。
     * 选用 Redis 锁而非 PG 行锁的原因：
     *   1) 锁粒度可控：tryLock 2s 拿不到立刻返回业务异常，不阻塞连接池
     *   2) 跨数据源/跨服务都生效
     *   3) PG 锁等事务结束才释放，整个 deployWithInfo 可能持锁几十秒
     *   4) Redis 锁租期可控，到期自动释放，PG 锁依赖连接存活
     */
    private final RedissonClient redissonClient;

    /** 发布版本快照仓储：用于按 version 取历史 BPMN XML */
    private final org.flowengine.workflow.domain.repository.ProcessDefinitionVersionRepository processDefinitionVersionRepository;

    /** 部署分布式锁前缀：key = flowengine:deploy:lock:{modelKey} */
    private static final String DEPLOY_LOCK_PREFIX = "flowengine:deploy:lock:";

    /**
     * 分页获取模型列表（SQL 层 keyword/category + OFFSET/LIMIT，避免全表加载后内存分页）
     */
    public PageResult<FlowModelDTO> list(String name, Long categoryId, Integer page, Integer size) {
        int safePage = (page == null || page < 1) ? 1 : page;
        int safeSize = (size == null || size < 1) ? 10 : Math.min(size, 500);
        String keyword = (name != null && !name.isBlank()) ? name.trim() : null;
        Long catId = categoryId;
        int offset = (safePage - 1) * safeSize;

        long total = workflowModelRepository.countByKeywordAndCategory(keyword, catId);
        List<WorkflowModel> modelList = total == 0
                ? List.of()
                : workflowModelRepository.findPage(keyword, catId, offset, safeSize);

        List<FlowModelDTO> rows = new ArrayList<>(modelList.size());
        for (WorkflowModel po : modelList) {
            FlowModelDTO dto = convertToDTO(po);
            if (po.getCategoryId() != null) {
                Category category = categoryRepository.findById(po.getCategoryId()).orElse(null);
                if (category != null) {
                    dto.setCategoryName(category.getCategoryName());
                }
            }
            if (po.getCreateBy() != null) {
                SysUser user = sysUserRepository.findByUserId(parseLong(po.getCreateBy()));
                if (user != null) {
                    dto.setCreateByName(user.getNickName() != null ? user.getNickName() : user.getUserName());
                }
            }
            rows.add(dto);
        }

        return PageResult.of(rows, total, safePage, safeSize);
    }

    /**
     * 获取模型详情
     */
    public FlowModelDTO getById(Long id) {

        WorkflowModel po = workflowModelRepository.findById(id).orElse(null);
        if (po == null) {
            throw new WorkflowBusinessException("模型不存在: " + id);
        }

        FlowModelDTO dto = convertToDTO(po);

        // 获取分类名称（fe_wf_model.category_id 存的是 fe_wf_category.id 主键）
        if (po.getCategoryId() != null) {
            Category category = categoryRepository.findById(po.getCategoryId()).orElse(null);
            if (category != null) {
                dto.setCategoryName(category.getCategoryName());
            }
        }

        return dto;
    }

    /**
     * 获取模型 BPMN XML
     * <p>
     * 优先返回 bpmn_xml 字段（标准 BPMN 2.0 XML），这是 Flowable 8.0.0 部署必需的格式。
     * 降级返回 model_editor_json（Flowable 编辑器 JSON），兼容旧数据。
     */
    /**
     * 获取流程模型的标准 BPMN XML
     * <p>
     * 严格只返回 fe_wf_model.bpmn_xml 字段（标准 BPMN 2.0 XML）——
     * 这是 Flowable 8.0.0 部署所必需的格式。
     * <p>
     * 修复历史：早期版本会降级返回 model_editor_json（Flowable 编辑器 JSON），
     * 但前端拿 JSON 当 XML 喂给 bpmn-js 会直接报错（XML 解析失败 / required args）。
     * 降级判断必须在前端完成，后端只负责"XML 在不在"的事实。
     * <p>
     * 返回 null 表示 bpmn_xml 字段为空（前端应自行决定走 model_editor_json 加载路径还是空白模板）。
     */
    public String getModelXml(Long id) {

        WorkflowModel po = workflowModelRepository.findById(id).orElse(null);
        if (po == null) {
            throw new WorkflowBusinessException("模型不存在: " + id);
        }

        String bpmnXml = po.getBpmnXml();
        if (bpmnXml == null || bpmnXml.isBlank()) {
            return null;
        }
        return bpmnXml;
    }

    /**
     * 创建模型
     */
    @Transactional(rollbackFor = Exception.class)
    public String create(FlowModelCreateRequest request) {

        // 检查Key唯一性
        WorkflowModel existing = workflowModelRepository.findByModelKey(request.getKey()).orElse(null);
        if (existing != null) {
            throw new WorkflowBusinessException("模型KEY已存在: " + request.getKey());
        }

        // 2026-09-04 DDD 分层整改：通过 Repository + 领域模型替代 Mapper + PO
        WorkflowModel model = WorkflowModel.builder()
                .modelName(request.getName())
                .modelKey(request.getKey())
                .description(request.getDescription())
                .categoryId(request.getCategoryId())
                .status("draft")
                .delFlag(0)
                .createTime(LocalDateTime.now())
                .createBy("system")
                .build();
        model = workflowModelRepository.save(model);

        return model.getId() != null ? model.getId().toString() : null;
    }

    /**
     * 更新模型
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, FlowModelUpdateRequest request) {

        WorkflowModel po = workflowModelRepository.findById(id).orElse(null);
        if (po == null) {
            throw new WorkflowBusinessException("模型不存在: " + id);
        }

        if (request.getName() != null && !request.getName().isBlank()) {
            po.setModelName(request.getName());
        }
        if (request.getDescription() != null) {
            po.setDescription(request.getDescription());
        }
        if (request.getCategoryId() != null) {
            po.setCategoryId(request.getCategoryId());
        }
        if (request.getModelEditorJson() != null) {
            po.setModelEditorJson(request.getModelEditorJson());
        }
        if (request.getFormJson() != null) {
            po.setFormJson(request.getFormJson());
        }

        workflowModelRepository.update(po);
    }

    /**
     * 保存模型 XML（前端 BPMN 编辑器 debounce 自动保存路径）
     * <p>
     * 同时写两份内容：
     * <ul>
     *   <li>{@code bpmn_xml}（fe_wf_model.bpmn_xml）：标准 BPMN 2.0 XML，用于部署</li>
     *   <li>{@code model_editor_json}（fe_wf_model.model_editor_json）：bpmn.js 渲染用的 Flowable JSON
     *       （前端同时存两套数据，本方法接收到的 content 字段会原样存到 model_editor_json 以保持兼容）</li>
     * </ul>
     * 修复历史：Flowable 8.0.0 已移除 BpmnJsonConverter，部署必须走 XML 路径，因此新增 bpmn_xml 字段。
     * <p>
     * 20260730-best practice：rev 乐观锁。
     *   - request.getRev() 是客户端拉到这份 XML 时服务端的版本号
     *   - 写库 WHERE id=? AND rev=?，rev=服务端当前值才成功；否则 0 rows → 409
     *   - 成功后 rev 自动 +1，下一次保存必须带新 rev
     * <p>
     * 调用方建议：
     *   - 首次打开编辑器 → 调 getById() 拿到 rev=5 → 用户改 → 自动保存带 rev=5
     *   - 别的客户端 A 中途保存 → 服务端 rev 变成 6
     *   - 本次保存 WHERE rev=5 → 0 rows → 抛 BizException("BPMN 已被修改")
     *   - 前端捕获 409 → 提示用户"已被李四修改，是否加载他的版本？"
     */
    public void saveXml(Long id, FlowModelXmlRequest request) {

        WorkflowModel po = workflowModelRepository.findById(id).orElse(null);
        if (po == null) {
            throw new WorkflowBusinessException("模型不存在: " + id);
        }

        String content = request.getXml();
        String xmlToWrite = null;
        String editorJsonToWrite = null;
        if (content != null && !content.isBlank()) {
            // 判断 content 是 BPMN XML 还是 Flowable 编辑器 JSON
            String trimmed = content.trim();
            if (trimmed.startsWith("<?xml") || trimmed.startsWith("<definitions") || trimmed.startsWith("<bpmn:definitions")) {
                // 是 XML：先做良构性校验再写库（部署源一旦是坏 XML，两个编辑器都打不开）
                assertWellFormedXml(trimmed, id);
                xmlToWrite = content;
            } else {
                // 是 Flowable 编辑器 JSON：写入 model_editor_json 字段（bpmn.js 渲染用）
                editorJsonToWrite = content;
            }
        }
        String svgToWrite = request.getSvgXml();

        // rev 乐观锁：客户端必须带当前 rev
        Integer clientRev = request.getRev();
        if (clientRev == null) {
            // 兼容旧客户端（不带 rev 字段）—— 走旧路径
            // 但记录告警，让前端尽快升级
            log.warn("saveXml 未携带 rev 字段（建议前端升级以支持乐观锁）: modelId={}", id);
            if (xmlToWrite != null) po.setBpmnXml(xmlToWrite);
            if (editorJsonToWrite != null) po.setModelEditorJson(editorJsonToWrite);
            if (svgToWrite != null) po.setModelSvgXml(svgToWrite);
            workflowModelRepository.update(po);
            return;
        }

        // 计算 BPMN XML 的 hash（仅当写入了 XML 时；编辑器 JSON 不算 hash）
        String xmlHash = null;
        if (xmlToWrite != null) {
            try {
                xmlHash = sha256NoWhitespace(xmlToWrite);
            } catch (Exception e) {
                log.warn("计算 bpmn_xml hash 失败，跳过: {}", e.getMessage());
            }
        }

        int rows = workflowModelRepository.updateBpmnXmlWithRev(
                id, clientRev, xmlToWrite, xmlHash, editorJsonToWrite, svgToWrite, request.getUpdateBy());
        if (rows == 0) {
            // 乐观锁失败：当前 rev 已变化
            // 重新读取当前 rev 拼到错误消息里，便于前端调差异
            WorkflowModel current = workflowModelRepository.findById(id).orElse(null);
            Integer currentRev = current == null ? null : current.getRev();
            throw new WorkflowBusinessException(
                    "BPMN 已被他人修改，请刷新后重试（您的版本=" + clientRev + "，当前版本=" + currentRev + "）");
        }
    }

    /**
     * 简单 SHA-256（去空白后），用于 BPMN XML 内容指纹比对。
     * 失败返回 null（不影响主流程）。
     */
    private static String sha256NoWhitespace(String xml) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(xml.replaceAll("\\s+", "").getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 保存流程步骤缓存
     * <p>
     * 由前端 bpmn-editor 保存时同步调用，将提取的步骤列表写入 fe_wf_model.model_step_json。
     * <p>
     * 【关键】使用 REQUIRES_NEW 独立事务：调用方（WorkflowStepSettingCompatController）的 @Transactional
     * 把整个 saveStepSettings 视为一个事务；之前 saveStepsCache 用默认 REQUIRED 传播，失败时整个事务
     * 回滚导致 step_setting 数据丢失（"保存了刷新还是旧配置"）。
     * 改成 REQUIRES_NEW 后：saveStepsCache 即使失败也不会污染主事务，step_setting 仍能落库。
     */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void saveStepsCache(Long modelId, String stepsJson) {
        WorkflowModel po = workflowModelRepository.findById(modelId).orElse(null);
        if (po == null) {
            throw new WorkflowBusinessException("模型不存在: " + modelId);
        }
        // 【2026-07-09】用 bpmn_xml 兜底修正 stepName：
        // 前端 BpmnEditor.getSteps() 在某些时机（properties panel 还未渲染、bpmn-js element.name
        // 默认值为 id、保存时序与 saveXML 竞态等）会把 stepName 提取成 stepId，导致历史 cache
        // 出现"步骤名显示成 Activity_xxx"。在写入前用 bpmn_xml 的真实 name 覆盖。
        String enriched = enrichStepNamesByBpmnXml(po.getBpmnXml(), stepsJson);
        po.setModelStepJson(enriched);
        workflowModelRepository.update(po);
    }

    /**
     * 从 bpmnXml 提取所有元素的 id -> name 映射（仅记录同时有 id/name 的元素）。
     * name 缺失或为空时记录空字符串，调用方据需判断。
     */
    private java.util.Map<String, String> extractIdToName(String bpmnXml) {
        java.util.Map<String, String> id2name = new java.util.LinkedHashMap<>();
        try {
            java.util.regex.Pattern tagP = java.util.regex.Pattern.compile(
                "<bpmn:[A-Za-z]+\\b([^>]*)>", java.util.regex.Pattern.CASE_INSENSITIVE);
            java.util.regex.Matcher tagM = tagP.matcher(bpmnXml);
            java.util.regex.Pattern idP = java.util.regex.Pattern.compile("\\bid=\"([^\"]+)\"");
            java.util.regex.Pattern nameP = java.util.regex.Pattern.compile("\\bname=\"([^\"]+)\"");
            while (tagM.find()) {
                String attrs = tagM.group(1);
                java.util.regex.Matcher im = idP.matcher(attrs);
                if (!im.find()) continue;
                String id = im.group(1);
                java.util.regex.Matcher nm = nameP.matcher(attrs);
                id2name.put(id, nm.find() ? nm.group(1) : "");
            }
        } catch (Exception ignored) {
        }
        return id2name;
    }

    /**
     * 用 bpmn_xml 提取出的真实 id→name 映射，对 stepsJson 中的 stepName 字段做兜底修正：
     * <ul>
     *   <li>stepName 缺失或空 → 用 XML 中的真实 name；XML 也没有则保留为空（前端占位）</li>
     *   <li>stepName 与 stepId 相同（前端未正确提取）→ 用 XML 中的真实 name 替换</li>
     *   <li>stepName 已经有正常值 → 不动（避免覆盖用户编辑）</li>
     * </ul>
     * 解析失败或 XML 为空时，原样返回 stepsJson。
     */
    private String enrichStepNamesByBpmnXml(String bpmnXml, String stepsJson) {
        if (bpmnXml == null || bpmnXml.isBlank() || stepsJson == null || stepsJson.isBlank()) {
            return stepsJson;
        }
        try {
            java.util.Map<String, String> id2name = extractIdToName(bpmnXml);
            if (id2name.isEmpty()) return stepsJson;

            com.fasterxml.jackson.databind.JsonNode root = objectMapper.readTree(stepsJson);
            if (root == null || !root.isArray()) return stepsJson;
            com.fasterxml.jackson.databind.node.ArrayNode arr = (com.fasterxml.jackson.databind.node.ArrayNode) root;
            boolean changed = false;
            for (com.fasterxml.jackson.databind.JsonNode node : arr) {
                if (node == null || !node.isObject()) continue;
                com.fasterxml.jackson.databind.node.ObjectNode obj = (com.fasterxml.jackson.databind.node.ObjectNode) node;
                com.fasterxml.jackson.databind.JsonNode idNode = obj.get("stepId");
                if (idNode == null || idNode.isNull()) {
                    idNode = obj.get("stepKey");
                }
                if (idNode == null || idNode.isNull()) continue;
                String stepId = idNode.asText();
                if (stepId.isEmpty()) continue;
                String realName = id2name.get(stepId);
                if (realName == null) continue;
                com.fasterxml.jackson.databind.JsonNode nameNode = obj.get("stepName");
                String currentName = nameNode == null || nameNode.isNull() ? "" : nameNode.asText();
                boolean needFix = currentName.isBlank()
                    || currentName.equals(stepId)
                    || (!realName.isBlank() && !currentName.equals(realName));
                if (needFix) {
                    obj.put("stepName", realName);
                    changed = true;
                }
            }
            return changed ? objectMapper.writeValueAsString(arr) : stepsJson;
        } catch (Exception e) {
            log.warn("enrichStepNamesByBpmnXml 失败, 保留原 stepsJson: {}", e.getMessage());
            return stepsJson;
        }
    }

    /**
     * 获取流程步骤缓存
     * <p>
     * ProcessDefSet 优先读取，避免重复解析 XML。返回 null 表示没有缓存，调用方应回退解析 XML。
     */
    public List<Map<String, Object>> getStepsCache(Long modelId) {
        WorkflowModel po = workflowModelRepository.findById(modelId).orElse(null);
        if (po == null || po.getModelStepJson() == null || po.getModelStepJson().isBlank()) {
            return null;
        }
        try {
            List<Map<String, Object>> list = objectMapper.readValue(po.getModelStepJson(),
                    objectMapper.getTypeFactory().constructCollectionType(List.class, Map.class));
            //
            // 【2026-07-09】读取时也用 bpmn_xml 兜底修正 stepName：
            //   历史脏数据期间保存进 cache 的 stepName 可能是 stepId（"Activity_xxx"），
            //   读时立刻修正，避免 ProcessDefSet 显示步骤 ID。
            String id2nameXml = po.getBpmnXml();
            java.util.Map<String, String> id2name = id2nameXml == null || id2nameXml.isBlank()
                ? java.util.Collections.emptyMap()
                : extractIdToName(id2nameXml);
            for (Map<String, Object> node : list) {
                Object stepSet = node.get("stepSet");
                if (stepSet == null || (stepSet instanceof String && ((String) stepSet).isEmpty())) {
                    node.put("stepSet", "{}");
                } else if (!(stepSet instanceof String)) {
                    node.put("stepSet", objectMapper.writeValueAsString(stepSet));
                }
                String s = (String) node.get("stepSet");
                //

                // 修正 stepName：空、与 id 相同、或与 XML 真实 name 不一致时用 XML 兜底
                Object sidObj = node.get("stepId");
                if (sidObj == null) sidObj = node.get("stepKey");
                if (sidObj != null) {
                    String sid = sidObj.toString();
                    String realName = id2name.get(sid);
                    if (realName != null && !realName.isBlank()) {
                        Object nameObj = node.get("stepName");
                        String cur = nameObj == null ? "" : nameObj.toString();
                        if (cur.isBlank() || cur.equals(sid) || !cur.equals(realName)) {
                            node.put("stepName", realName);
                        }
                    }
                }
            }
            return list;
        } catch (Exception e) {
            log.warn("解析步骤缓存失败: modelId=" + modelId, e);
            return null;
        }
    }

    /**
     * 部署模型
     */
    /**
     * 部署流程模型
     * <p>
     * 部署源说明：
     * <ul>
     *   <li>{@code bpmn_xml}（fe_wf_model.bpmn_xml）：标准 BPMN 2.0 XML，由前端 bpmn-editor
     *       通过 {@code editorRef.value.getXml()} 生成并保存。部署优先级最高。</li>
     *   <li>{@code model_editor_json}（fe_wf_model.model_editor_json）：bpmn.js 渲染所需的
     *       Flowable 编辑器 JSON（含 stencil/bounds/rootShape 等视图信息）。如果 bpmn_xml 为空，
     *       兼容从该字段解析出 BPMN XML（字段本身就是 XML 时）。</li>
     * </ul>
     * 部署流程：
     * <ol>
     *   <li>校验模型存在、Key/Name/内容非空</li>
     *   <li>优先使用 bpmn_xml；若为空则尝试从 model_editor_json 提取 XML</li>
     *   <li>调用 {@link FlowableEngineService#deployProcess} 完成部署</li>
     *   <li>部署成功后更新模型状态为 'published'（已发布）并自增版本号</li>
     * </ol>
     * 修复历史：Flowable 8.0.0 已移除 {@code BpmnJsonConverter}（官方维护者说明："We no longer
     * support the Flowable UI applications"），{@code flowable-json-converter} 在 8.0.0 不再发布，
     * 因此前端必须同时保存 BPMN XML，后端部署走 XML 路径而非 JSON 转换路径。
     * <p>20260729 重构：版本化部署
     * <ul>
     *   <li>每次部署 = 生成新 model 行（proc_version 自增），不删旧 deployment</li>
     *   <li>运行中和已完成的实例的 proc_def_id 锁在启动那一刻的版本，永远不受新部署影响</li>
     *   <li>新版 step_setting 自动从上一版本"复制"（用户编辑覆盖），实现版本间配置独立</li>
     * </ul>
     *
     * @param id fe_wf_model 表主键
     * @return Flowable 部署 ID
     * @throws WorkflowBusinessException 模型不存在 / 字段为空 / 内容格式错误 / Flowable 部署失败
     */
    public String deploy(Long id) {
        return String.valueOf(deployWithInfo(id).get("deploymentId"));
    }

    /**
     * 部署模型，返回完整版本信息（供前端确认框使用）
     * @return 包含 deploymentId, currentVersion, newVersion, skipped, message 的 Map
     * <p>
     * 20260730-best practice：
     *   - 不再 @Transactional 包整个方法（避免持锁过长）
     *   - 跨实例串行化：Redisson 分布式锁（tryLock 2s/30s）
     *   - 抢号原子化：insertNewVersionIfAbsent → INSERT ON CONFLICT DO NOTHING RETURNING id
     *   - 兜底：unique 索引冲突时重读 MAX 自旋重试（最多 3 次）
     *   - 编辑 BPMN 并发：依赖 rev 乐观锁（BPMN 编辑器自动保存路径，已独立 updateBpmnXmlWithRev）
     */
    public Map<String, Object> deployWithInfo(Long id) {
        Map<String, Object> result = new java.util.LinkedHashMap<>();

        log.info("部署流程模型: id={}", id);

        // 1) 读取模型记录（前置无锁读，不持锁）
        WorkflowModel po = workflowModelRepository.findById(id).orElse(null);
        if (po == null) {
            throw new WorkflowBusinessException("模型不存在: " + id);
        }

        // 2) 校验必要字段
        if (po.getModelKey() == null || po.getModelKey().isBlank()) {
            throw new WorkflowBusinessException("模型Key不能为空，无法部署");
        }
        if (po.getModelName() == null || po.getModelName().isBlank()) {
            throw new WorkflowBusinessException("模型名称不能为空，无法部署");
        }

        // 3) 确定部署源：优先 bpmn_xml，其次 model_editor_json
        String bpmnXml = po.getBpmnXml();
        if (bpmnXml == null || bpmnXml.isBlank()) {
            String editorJson = po.getModelEditorJson();
            if (editorJson != null) {
                String trimmed = editorJson.trim();
                if (trimmed.startsWith("<?xml") || trimmed.startsWith("<definitions") || trimmed.startsWith("<bpmn:definitions")) {
                    bpmnXml = editorJson;
                    log.warn("fe_wf_model.bpmn_xml 为空，降级使用 model_editor_json（XML）部署: id={}", id);
                }
            }
        }
        if (bpmnXml == null || bpmnXml.isBlank()) {
            String editorJson = po.getModelEditorJson();
            if (editorJson == null || editorJson.isBlank()) {
                throw new WorkflowBusinessException(
                        "流程图不存在，请先在流程设计器中创建并保存模型后再部署（id=" + id + "）");
            }
            if (isEmptyCanvasFlowableJson(editorJson)) {
                throw new WorkflowBusinessException(
                        "流程图尚未设计（画布为空），请先在流程设计器中添加节点后再部署（id=" + id + "）");
            }
            throw new WorkflowBusinessException(
                    "模型 BPMN XML 为空，请先在流程设计器中保存模型后再部署（id=" + id + "，" +
                    "需触发 XML 写入 fe_wf_model.bpmn_xml）");
        }

        // 3.5) 重写 BPMN XML 中的 process id 为 modelKey
        bpmnXml = rewriteProcessIdInXml(bpmnXml, po.getModelKey());
        log.info("【部署前】process id 重写完成: modelKey={}, XML长度={}", po.getModelKey(), bpmnXml.length());

        // 3.6) 计算本次 XML 内容的标准化哈希，与数据库已存的哈希比对
        String newHash = sha256Normalized(bpmnXml);
        String oldHash = po.getBpmnXmlHash();
        boolean xmlUnchanged = oldHash != null && newHash.equals(oldHash);

        // 3.7) 内容未变：跳过部署，但也要保证"latest_version=TRUE"指向当前部署
        //       —— 当前 po 就是最新版本（数据库唯一约束 uk_model_key_proc_version 保护），
        //          不需要 INSERT 新行，直接返回 SKIP
        if (xmlUnchanged) {
            log.info("【部署跳过】XML 内容无变化，hash={}，不触发 Flowable 部署，version 保持={}", newHash, po.getProcVersion());
            if (!"published".equals(po.getStatus())) {
                po.setStatus("published");
                workflowModelRepository.update(po);
            }
            result.put("deploymentId", po.getProcDeploymentId());
            result.put("newModelId", po.getId());
            result.put("currentVersion", po.getProcVersion());
            result.put("newVersion", po.getProcVersion());
            result.put("skipped", true);
            result.put("message", "流程内容无变化，已跳过部署");
            return result;
        }

        // ==================== 版本化部署核心 ====================
        // 20260730-best practice：
        //   - 跨实例串行化：Redisson 分布式锁（tryLock 2s/30s）
        //   - 抢号原子化：insertNewVersionIfAbsent（PG ON CONFLICT DO NOTHING RETURNING id）
        //   - 无长事务：方法级无 @Transactional，每步独立 SQL
        //   - 编辑与部署不冲突：编辑路径走 updateBpmnXmlWithRev（rev 乐观锁），不走 deploy 路径
        //
        // Flowable deploy() 必须在锁内执行（否则不同客户端会创建多个 Flowable deployment，
        // 但只有"抢到正确 proc_version 的客户端"最终写 fe_wf_model 成功；其余浪费），
        // 因此整个"读 max + Flowable deploy + 抢号 insert + 写关联表"都在锁里。
        // 锁持时约 1-3 秒（Flowable 部署 + 几张关联表），比 FOR UPDATE 包整个方法少一个数量级。
        String deployLockKey = DEPLOY_LOCK_PREFIX + po.getModelKey();
        RLock deployLock = redissonClient.getLock(deployLockKey);
        boolean lockAcquired = false;
        try {
            // tryLock(waitTime=2s, leaseTime=30s, unit=TimeUnit.SECONDS)
            //   waitTime=2s：拿不到等 2 秒立即返回失败，不阻塞用户太久
            //   leaseTime=30s：极端情况下方法卡死，30 秒后锁自动释放（防止死锁）
            lockAcquired = deployLock.tryLock(2, 30, TimeUnit.SECONDS);
            if (!lockAcquired) {
                throw new WorkflowBusinessException(
                        "有其他部署正在进行（modelKey=" + po.getModelKey() + "），请稍后重试");
            }
            return doDeployWithLock(po, id, bpmnXml, newHash, result);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new WorkflowBusinessException("部署被中断，请重试");
        } finally {
            if (lockAcquired && deployLock.isHeldByCurrentThread()) {
                try {
                    deployLock.unlock();
                } catch (Exception unlockEx) {
                    log.warn("释放部署分布式锁失败: key={}, err={}", deployLockKey, unlockEx.getMessage());
                }
            }
        }
    }

    /**
     * 在 Redisson 分布式锁内执行 deployWithInfo 的真实部署逻辑。
     * <p>
     * 拆分原因：deployWithInfo 自身无 @Transactional；锁逻辑包在这里便于阅读。
     * <p>
     * 流程：
     *   1) 读 MAX(proc_version)（无锁读，Redisson 锁保证串行）
     *   2) Flowable deploy()（同锁内串行；不同 modelKey 不互锁）
     *   3) 抢号 INSERT ON CONFLICT（极端：Redisson 锁失效时仍安全，重试 3 次）
     *   4) 编辑行降级 + 老最新版本降级
     *   5) 复制 step_setting（异步 / 同步均可）
     *   6) 写 proc_info
     */
    private Map<String, Object> doDeployWithLock(WorkflowModel po, Long id, String bpmnXml, String newHash,
                                                  Map<String, Object> result) {
        // 1) 取 MAX(proc_version)：草稿行 (is_draft=TRUE) 不参与，只算已部署版本。
        //    锁内读，无并发竞态（同一 modelKey 已被 Redisson 互斥）。
        Integer currentMaxVersion = workflowModelRepository.findMaxProcVersionByModelKey(po.getModelKey());
        int newProcVersion = currentMaxVersion + 1;

        // 2) 调用 Flowable 引擎部署 —— 不删旧 deployment，保留历史
        Deployment deployment;
        String fixedXml;
        try {
            fixedXml = fixSelfClosingTags(bpmnXml);

            deployment = repositoryService.createDeployment()
                    .key(po.getModelKey())
                    .name(po.getModelName() + " v" + newProcVersion)
                    .category(po.getModelKey())
                    .addInputStream(po.getModelKey() + ".bpmn20.xml",
                            new ByteArrayInputStream(fixedXml.getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                    .deploy();
            log.info("Flowable 部署成功: modelKey={}, deploymentId={}, name={}",
                    po.getModelKey(), deployment.getId(), deployment.getName());
        } catch (Exception e) {
            log.error("部署流程模型失败: id=" + id + ", modelKey=" + po.getModelKey(), e);
            String friendlyMessage = BpmnValidationExceptionTranslator.translate(e.getMessage());
            if (friendlyMessage == null) {
                friendlyMessage = "部署失败: " + (e.getMessage() == null ? "未知错误" : e.getMessage());
            }
            throw new WorkflowBusinessException(friendlyMessage);
        }

        // 3) 查询新创建的 Flowable procdef 记录，得到 version_ / id_
        org.flowable.engine.repository.ProcessDefinition procdef = repositoryService
                .createProcessDefinitionQuery()
                .deploymentId(deployment.getId())
                .processDefinitionKey(po.getModelKey())
                .singleResult();
        if (procdef == null) {
            throw new WorkflowBusinessException("部署后未找到流程定义（部署ID=" + deployment.getId() + "）");
        }
        int newFlowableVersion = procdef.getVersion();  // Flowable 自增版本号（与历史 deployment 数 +1）

        // 4) 创建新版本 fe_wf_model 行
        //    注意：当前行 id=po.id 是"编辑行"，不是部署行。
        //    部署行必须是新 INSERT 的记录，proc_version=currentMaxVersion+1。
        // 2026-09-04 DDD 分层整改：用 builder 构建领域模型，替代 new PO() + setter 链
        // 先解析当前用户，避免 builder 内部条件分支
        String currentUserId = resolveCurrentUserId();
        String effectiveUserId = currentUserId != null ? currentUserId : "system";
        if (currentUserId == null) {
            log.warn("[deploy] 无法解析当前登录用户，新部署行的 createBy/updateBy 兜底设为 'system'");
        }

        WorkflowModel newModelRow = WorkflowModel.builder()
                .modelKey(po.getModelKey())
                .modelName(po.getModelName())
                .categoryId(po.getCategoryId())
                .description(po.getDescription())
                .modelEditorJson(po.getModelEditorJson())
                .bpmnXml(po.getBpmnXml())
                .modelSvgXml(po.getModelSvgXml())
                .formJson(po.getFormJson())
                .formType(po.getFormType())
                .modelStepJson(po.getModelStepJson())
                .tenantId(po.getTenantId())
                .remark(po.getRemark())
                .introduce(po.getIntroduce())
                .cover(po.getCover())
                .preview(po.getPreview())
                .createImage(po.getCreateImage())
                .pricing(po.getPricing())
                .pricingTime(po.getPricingTime())
                .canTry(po.getCanTry())
                .externalUse(po.getExternalUse())
                .marketGroup(po.getMarketGroup())
                .industry(po.getIndustry())
                .type(po.getType())
                .shelvesMarket(po.getShelvesMarket())
                .recommend(po.getRecommend())
                .boutique(po.getBoutique())
                .selectedMark(po.getSelectedMark())
                .useMost(po.getUseMost())
                .justIn(po.getJustIn())
                .dept(po.getDept())
                .autoBeginNumber(po.getAutoBeginNumber())
                .autoNumberLength(po.getAutoNumberLength())
                .workNameExpression(po.getWorkNameExpression())
                .maxNumber(po.getMaxNumber())
                // 关联 Flowable 资源
                // procDefinitionDbId 存 Long → 取纯数字的 deployment.id（可 parseLong），
                // 与 selectByProcDefinitionDbIdOrFallback 的解析逻辑保持一致（先尝试 Long 直接命中）。
                // 不取 procdef.getId()：它是 "model_xxx:version:tenant" 格式，parseLong 会抛 NFE。
                .procDefinitionDbId(Long.parseLong(deployment.getId()))
                .procDeploymentId(deployment.getId())
                // 版本链：parent_model_id 指向"上一版本"（首次部署时 currentMaxVersion=0，parent 为 null）
                .parentModelId(currentMaxVersion > 0 ? po.getId() : null)
                .latestVersion(true)
                .status("published")
                .bpmnXmlHash(newHash)
                .delFlag(0)
                // 20260801-bug-fix：部署动作的发起人 = 当前登录用户
                .createBy(effectiveUserId)
                .updateBy(effectiveUserId)
                // procVersion / version 在下方重试循环内通过 setter 覆盖
                .procVersion(newProcVersion)
                .version(newProcVersion)
                .isDraft(false)
                .rev(0)
                .build();

        // 5) 把"当前编辑行"置为"非最新"（因为新版本已经接管）
        //    并清空它的 hash，确保下次前端编辑保存后再部署能产生新版本（而不是被 "xmlUnchanged" 跳过）
        po.setLatestVersion(false);

        // 6) 提交：插入新版本 + 编辑行降级 + 老最新版本降级（一条 SQL 完成所有同 key 的降级）
        //    20260730-best practice：原子抢号（INSERT ... ON CONFLICT DO NOTHING RETURNING id）
        //    - 抢到号：RETURNING id 不为 null，写库成功
        //    - 没抢到（极端情况，Redisson 锁失效/多 Redis 集群）：id=null → 重读 MAX+1 再 INSERT
        //    - 重试最多 3 次，避免死循环
        //    - 注意：Flowable deploy() 已在 doDeployWithLock 上方执行完成，
        //      这里只重试 fe_wf_model 行号，不会重复创建 Flowable deployment
        //      （newFlowableVersion 用的是 procdef.getVersion()）。
        // newModelRow.id 不在 builder 中设置，默认 null，由 PG 生成（IdType.ASSIGN_ID）
        boolean inserted = false;
        int retryCount = 0;
        int lastDuplicateMaxVersion = currentMaxVersion;
        while (!inserted && retryCount < 3) {
            newModelRow.setProcVersion(newProcVersion);
            newModelRow.setVersion(newProcVersion);
            Long newId = workflowModelRepository.insertNewVersionIfAbsent(newModelRow);
            if (newId != null) {
                newModelRow.setId(newId);
                inserted = true;
                break;
            }
            retryCount++;
            Integer retryMax = workflowModelRepository.findMaxProcVersionByModelKey(po.getModelKey());
            int retryVersion = (retryMax == null ? 0 : retryMax) + 1;
            if (retryVersion == lastDuplicateMaxVersion) {
                log.error("【并发部署重试失败】ON CONFLICT 后 MAX 未变化: modelKey={}, max={}",
                        po.getModelKey(), retryMax);
                throw new WorkflowBusinessException("并发部署版本冲突，请稍后重试（modelKey=" + po.getModelKey() + "）");
            }
            log.warn("【并发部署重试】ON CONFLICT 抢号失败: modelKey={}, oldMax={}, retryMax={}, retryVersion={}, attempt={}",
                    po.getModelKey(), lastDuplicateMaxVersion, retryMax, retryVersion, retryCount);
            lastDuplicateMaxVersion = retryVersion;
            newProcVersion = retryVersion;
        }
        if (!inserted) {
            throw new WorkflowBusinessException("并发部署版本冲突，超过最大重试次数（modelKey=" + po.getModelKey() + "）");
        }
        workflowModelRepository.update(po);  // 编辑行：latest_version=false, hash=null

        // 一条 SQL 把同 model_key 的其他行（编辑行之外的）都置 latest=false
        workflowModelRepository.clearLatestVersion(po.getModelKey(), newModelRow.getId());

        // 7) 复制 step_setting：从"编辑行（po）"或"老最新版本"复制到新版本
        //    优先级：po（同 model_key 多版本下，po 是设计中的"草稿行"，覆盖最新版本）> 老最新版本
        String sourceModelId = String.valueOf(po.getId());
        int sourceVersion = po.getProcVersion() != null ? po.getProcVersion() : 1;
        if (currentMaxVersion > 0) {
            // 取老最新版本作为配置源（po 自己只有它那一步的配置）
            WorkflowModel oldLatest = workflowModelRepository.findByModelKeyAndVersion(po.getModelKey(), currentMaxVersion).orElse(null);
            if (oldLatest != null && oldLatest.getProcVersion() != null) {
                sourceModelId = String.valueOf(oldLatest.getId());
                sourceVersion = oldLatest.getProcVersion();
            }
        }
        try {
            copyStepSettingsToNewVersion(sourceModelId, sourceVersion, String.valueOf(newModelRow.getId()), newProcVersion);
        } catch (Exception e) {
            log.warn("复制 step_setting 到新版本失败（不阻塞部署）: {}", e.getMessage());
        }

        // 8) fe_wf_proc_info 也插一条新行（同 key + 新 version）
        try {
            ProcInfo newProcInfo = ProcInfo.builder()
                    .procId(procdef.getId())
                    .procKey(po.getModelKey())
                    .version(newFlowableVersion)
                    .procVersion(newProcVersion)
                    .name(po.getModelName())
                    // cateid 存 fe_wf_category.id；业务上允许模型不挂分类，兜底给 0L
                    .cateid(po.getCategoryId() != null ? po.getCategoryId() : 0L)
                    .modelid(String.valueOf(newModelRow.getId()))
                    .deployid(deployment.getId())
                    // stepid 是 NOT NULL 字段：取 BPMN XML 中第一个 userTask 的 id 作为"启动步骤ID"
                    // 解析失败兜底为空串（不阻塞部署主流程）；启动流程时仍会按 Flowable 实际 userTask 动态解析
                    .stepid(extractFirstUserTaskIdFromXml(bpmnXml))
                    .latest(1)
                    .status(1)
                    .delFlag(0)
                    .build();
            // 把老 latest=1 的行降级
            procInfoRepository.clearLatest(po.getModelKey());
            procInfoRepository.insert(newProcInfo);
        } catch (Exception e) {
            log.warn("插入 fe_wf_proc_info 新版本失败: {}", e.getMessage());
        }

        log.info("部署流程模型成功: id={}, newModelId={}, newVersion={}, flowableProcdef={}, deployment={}",
                id, newModelRow.getId(), newProcVersion, procdef.getId(), deployment.getId());

        result.put("deploymentId", deployment.getId());
        result.put("newModelId", newModelRow.getId());
        result.put("currentVersion", currentMaxVersion);
        result.put("newVersion", newProcVersion);
        result.put("skipped", false);
        result.put("message", "部署成功");
        return result;
    }

private void copyStepSettingsToNewVersion(String sourceModelId, int sourceVersion,
                                           String targetModelId, int targetVersion) {
        // PR #5 修复：v3 表已 DROP，改走 legacy 表（fe_wf_step_setting_legacy.copyFromVersion）。
        // 传入的 modelId 是 String（如 "2082744405316296706"），与 legacy.modelId varchar(64) 兼容。
        try {
            int inserted = stepSettingLegacyRepository.copyFromVersion(
                    sourceModelId, sourceVersion,
                    targetModelId, targetVersion,
                    "system");
            log.info("【PR #5 版本化复制】legacy.copyFromVersion: source={}v{}, target={}v{}, inserted={}",
                    sourceModelId, sourceVersion, targetModelId, targetVersion, inserted);
        } catch (Exception ex) {
            log.warn("【PR #5 版本化复制】异常: sourceModelId={}, targetModelId={}, err={}",
                    sourceModelId, targetModelId, ex.getMessage());
        }
    }

    /**
     * 计算 BPMN XML 的标准化 SHA-256 哈希。
     * 标准化：去除所有空白字符（trim + 压缩连续空白），确保内容相同但格式细微不同的 XML 产生相同哈希。
     */
    private String sha256Normalized(String xml) {
        if (xml == null || xml.isBlank()) {
            return "";
        }
        String normalized = xml.trim().replaceAll("\\s+", " ");
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(normalized.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            log.warn("SHA-256 计算失败，fallback 到字符串 hashCode: {}", e.getMessage());
            return String.valueOf(normalized.hashCode());
        }
    }

    /**
     * 20260801-bug-fix：解析当前登录用户 ID（用于新部署行的 createBy / updateBy）。
     * <p>
     * 兜底链：SaToken → RuoYi LoginHelper → null（让调用方决定）
     * <p>
     * 注意：返回的是字符串，因为 PO.createBy 是 String（兼容 username 字符）；
     * 列表显示 createByName 时（前端表格）依赖 SysUser 表 join，需要 userId 是数字字符串。
     */
    private String resolveCurrentUserId() {
        try {
            // 1) SaToken 优先
            Object loginId = StpUtil.getLoginIdDefaultNull();
            if (loginId != null) {
                return String.valueOf(loginId);
            }
        } catch (Exception ignore) {
            /* SaToken 上下文可能未初始化，继续尝试 LoginHelper */
        }
        try {
            // 2) RuoYi LoginHelper
            Long uid = org.flowengine.common.satoken.utils.LoginHelper.getUserId();
            if (uid != null) {
                return String.valueOf(uid);
            }
        } catch (Exception ignore) {
            /* LoginHelper 可能抛异常（如未登录），继续 */
        }
        return null;
    }

    /**
     * 更新部署状态
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateDeployStatus(Long id, String deploymentId) {
        WorkflowModel po = workflowModelRepository.findById(id).orElse(null);
        if (po != null) {
            po.setStatus("published");
            workflowModelRepository.update(po);
        }
    }

    /**
     * 取消发布。
     * 只删除 Flowable 中的流程定义（ACT_RE_DEPLOYMENT / ACT_RE_PROCDEF），
     * 不修改 fe_wf_model 的任何字段（status / version / bpmn_xml_hash 均保持不变）。
     * 这样"取消发布"后，模型数据完整保留，用户重新部署时内容不变就不递增版本。
     */
    @Transactional(rollbackFor = Exception.class)
    public void undeploy(Long id) {
        WorkflowModel po = workflowModelRepository.findById(id).orElse(null);
        if (po == null) {
            throw new WorkflowBusinessException("模型不存在: " + id);
        }
        if (po.getDelFlag() != null && po.getDelFlag() == 1) {
            throw new WorkflowBusinessException("模型已删除，无法取消发布: " + id);
        }

        // 删除 Flowable 中的流程定义（如有运行中实例会抛业务异常）
        if (po.getModelKey() != null && !po.getModelKey().isBlank()) {
            try {
                flowableEngineGateway.undeployProcess(po.getModelKey());
            } catch (Exception e) {
                throw new WorkflowBusinessException("存在运行中的流程实例，无法取消发布: " + e.getMessage());
            }
        }

        // 清空哈希：确保下次部署时"内容无变化"判断不干扰重新创建 Flowable 记录
        // 用 Mapper 的直接 UPDATE 写 NULL，不依赖 updateById + po.setNull（MyBatis-Plus 默认忽略 null 字段）
        workflowModelRepository.clearBpmnXmlHash(id);

        log.info("取消发布完成: id={}, modelKey={}", id, po.getModelKey());
    }

    /**
     * 删除模型（幂等：已删除的模型再次删除返回成功，不抛异常）
     *
     * <p>注意：这里不依赖 workflowModelRepository.findById（该方法有 del_flag=0 过滤），
     * 而是用 findByIdIncludeDeleted 直接查，再用 UPDATE SET del_flag=1 绕过过滤，
     * 解决前端传 procdefId / modelKey 时找到的是已删除模型，但 findById 查不到的问题。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id, Long operatorId, String operatorName, String operateIp) {
        // 先用不过滤 del_flag 的查询，确认记录存在
        WorkflowModel po = workflowModelRepository.findByIdIncludeDeleted(id).orElse(null);
        if (po == null) {
            log.warn("删除流程模型: id={} 不存在，幂等返回成功", id);
            return;
        }

        // 如果已经是删除状态，也幂等返回
        if (po.getDelFlag() != null && po.getDelFlag() == 1) {
            log.warn("删除流程模型: id={} 已是删除状态，幂等返回成功", id);
            return;
        }

        // 正常删除：直接 UPDATE del_flag=1，同时清空哈希避免恢复后哈希残留导致部署判断错误
        // （恢复后 del_flag=0，若哈希仍残留，deploy() 会错误认为"内容无变化"而走 SKIP 路径）
        int rows = workflowModelRepository.logicDeleteById(id);
        if (rows == 0) {
            throw new WorkflowBusinessException("删除流程模型失败: " + id);
        }
        // 软删除时同步清哈希
        workflowModelRepository.clearBpmnXmlHash(id);

        // 20260727-级联软删 fe_wf_proc_info（fe_wf_proc_info.key = fe_wf_model.model_key）：
        //   之前只软删 fe_wf_model 表，导致 ProcessInstanceApplicationService.startCore
        //   通过 procInfoRepository 查询（WHERE key=? AND del_flag=0）还能查到记录，
        //   流程发起页能继续发起已被删除的流程。新增的 logicDeleteByModelKey 把同一 modelKey
        //   的所有版本 fe_wf_proc_info 都置 del_flag=1，startCore 拿不到就抛"流程不存在"。
        //   注意：fe_wf_inst_info / fe_wf_inst_step 等运行中实例数据未动，不影响已发起流程继续流转。
        //   Flowable 端 deployment 也不删，避免 cascade 删除运行时实例造成业务中断。
        if (po.getModelKey() != null && !po.getModelKey().isBlank()) {
            try {
                int procInfoRows = procInfoRepository.logicDeleteByModelKey(po.getModelKey());
                log.info("删除流程定义级联软删 fe_wf_proc_info: modelId={}, modelKey={}, rows={}",
                        id, po.getModelKey(), procInfoRows);
            } catch (Exception e) {
                // fe_wf_proc_info 级联软删失败不应阻塞主删除流程（fe_wf_model 已经是 del_flag=1），
                // 仅 WARN 上报即可，避免出现"fe_wf_model 删了 proc_info 没删"的中间态让人困惑。
                log.warn("级联软删 fe_wf_proc_info 失败但 fe_wf_model 已软删: modelId={}, modelKey={}, err={}",
                        id, po.getModelKey(), e.getMessage());
            }
        }

        // 记录操作日志
        recordOpLog(po.getId(), po.getModelKey(), po.getModelName(),
                "delete", operatorId, operatorName, operateIp,
                "逻辑删除模型");
    }

    /**
     * 删除模型（重载，无操作人信息）
     */
    public void delete(Long id) {
        delete(id, null, null, null);
    }

    /**
     * 恢复已删除的模型
     *
     * @param id 模型ID
     * @return 恢复的模型信息
     */
    @Transactional(rollbackFor = Exception.class)
    public FlowModelDTO restoreModel(Long id, Long operatorId, String operatorName, String operateIp) {
        WorkflowModel po = workflowModelRepository.findByIdIncludeDeleted(id).orElse(null);
        if (po == null) {
            throw new WorkflowBusinessException("模型不存在: " + id);
        }

        if (po.getDelFlag() == null || po.getDelFlag() != 1) {
            throw new WorkflowBusinessException("模型未被删除，无需恢复: " + id);
        }

        int rows = workflowModelRepository.restoreById(id);
        if (rows == 0) {
            throw new WorkflowBusinessException("模型恢复失败: " + id);
        }

        // 20260727-级联恢复 fe_wf_proc_info：与 delete() 路径对称，
        // 之前 delete 已把同一 modelKey 的 fe_wf_proc_info 软删过，这里恢复时再恢复回来，
        // 否则模型恢复了但 proc_info 仍是 del_flag=1，流程发起页仍会提示"流程不存在"。
        if (po.getModelKey() != null && !po.getModelKey().isBlank()) {
            try {
                int procInfoRows = procInfoRepository.restoreByModelKey(po.getModelKey());
                log.info("恢复流程定义级联恢复 fe_wf_proc_info: modelId={}, modelKey={}, rows={}",
                        id, po.getModelKey(), procInfoRows);
            } catch (Exception e) {
                log.warn("级联恢复 fe_wf_proc_info 失败但 fe_wf_model 已恢复: modelId={}, modelKey={}, err={}",
                        id, po.getModelKey(), e.getMessage());
            }
        }

        po = workflowModelRepository.findById(id).orElse(null);
        FlowModelDTO dto = convertToDTO(po);

        if (po.getCategoryId() != null) {
            Category category = categoryRepository.findById(po.getCategoryId()).orElse(null);
            if (category != null) {
                dto.setCategoryName(category.getCategoryName());
            }
        }

        // 记录操作日志
        recordOpLog(po.getId(), po.getModelKey(), po.getModelName(),
                "restore", operatorId, operatorName, operateIp,
                "恢复已删除的模型");
        return dto;
    }

    /**
     * 恢复已删除的模型（重载，无操作人信息）
     */
    public FlowModelDTO restoreModel(Long id) {
        return restoreModel(id, null, null, null);
    }

    // ==================== XML 工具方法 ====================

    /**
     * 更新 BPMNDiagram 中 BPMNPlane 的 bpmnElement 属性引用，从 oldId 改为 newId。
     * bpmn-js 导出的 XML 中，BPMNPlane 的 bpmnElement 引用的是 process id，
     * 当 rewriteProcessIdInXml 重写 process id 时必须同步更新此处引用，否则 Flowable 校验失败。
     */
    private static void updateBpmnPlaneReference(Document doc, String oldId, String newId) {
        // 使用 XPath 匹配任意 namespace 下 local name 为 BPMNPlane 且含 bpmnElement 属性的元素。
        // getElementsByTagName 在 namespace-aware DOM 中按 local name 匹配，但 BPMN-DI namespace
        // 前缀可能在某些 JDK/parser 版本下匹配失效，改用 XPath 更可靠。
        //
        // 20261019-安全加固（SEC-03-09）：oldId 改为 XPath **变量绑定**，不再拼进表达式字符串。
        // 原写法 "@bpmnElement='" + oldId + "'" 中 oldId 来自待保存 BPMN XML 的
        // <process id="...">，即用户可控。构造 id="x' or '1'='1" 即可让表达式命中
        // 全部 BPMNPlane 节点，把整份文档的引用改成新 modelKey。
        // 变量绑定后 oldId 只作为**值**参与比较，永远不进入表达式文本，注入路径被彻底关闭。
        // 影响面：正常 id 的匹配结果与原先完全一致。
        try {
            XPathFactory xpf = XPathFactory.newInstance();
            XPath xpath = xpf.newXPath();
            xpath.setNamespaceContext(new javax.xml.namespace.NamespaceContext() {
                public String getNamespaceURI(String prefix) {
                    if ("bpmndi".equals(prefix)) return "http://www.omg.org/spec/BPMN/20100524/DI";
                    if ("bpmn".equals(prefix)) return "http://www.omg.org/spec/BPMN/20100524/MODEL";
                    return "";
                }
                public String getPrefix(String ns) { return null; }
                public java.util.Iterator<String> getPrefixes(String ns) { return java.util.Collections.emptyIterator(); }
            });
            // 绑定 oldId 为 XPath 变量（$oldId），值不进入表达式文本 —— SEC-03-09
            // ⚠️ JDK 25 起 javax.xml.xpath.XPathVariableResolver 的抽象方法已由
            //    resolveXPathVariable(String namespaceURI, String localName)
            //    改为 resolveVariable(javax.xml.namespace.QName)（单参数）。
            //    照旧签名写两参数 lambda 会编译失败：
            //    error: incompatible types: incompatible parameter types in lambda expression
            final String bindOldId = oldId;
            xpath.setXPathVariableResolver(qName ->
                    "oldId".equals(qName.getLocalPart()) ? bindOldId : null);
            NodeList planes = (NodeList) xpath.evaluate(
                    "//*[local-name()='BPMNPlane'][@bpmnElement=$oldId]", doc, XPathConstants.NODESET);
            for (int i = 0; i < planes.getLength(); i++) {
                Element plane = (Element) planes.item(i);
                plane.setAttribute("bpmnElement", newId);
                log.info("【rewriteProcessIdInXml】XPath同步更新 BPMNPlane bpmnElement: '{}' -> '{}'", oldId, newId);
            }
        } catch (Exception e) {
            log.warn("【rewriteProcessIdInXml】XPath更新BPMNPlane引用失败，oldId={}, newId={}, err={}", oldId, newId, e.getMessage());
        }
    }

    /**
     * 关键修复：把 BPMN XML 中 &lt;bpmn:process id="..."&gt; 的 id 强制改为 fe_wf_model.model_key。
     *
     * <p>背景问题：
     * <ul>
     *   <li>bpmn-editor 把 process id 写死成 "Process_1"（或用户自定义值），没有跟着 modelKey 走</li>
     *   <li>Flowable 部署后，act_re_procdef.key_ 来源于这个 id</li>
     *   <li>如果历史数据库里已经有 key="Process_1" 的部署，新部署就会被当成 v16、v17 追加，procdef 仍归属"老流程"</li>
     *   <li>service.list 用 modelKey 查不到 procdef，发起页就空了</li>
     * </ul>
     *
     * <p>20260729 重构：改用 DOM 解析代替正则替换，彻底避免 XML 属性值中的特殊字符导致 regex 失败。
     * 同时完善 XML 字符转义（&、"、'、<、>）。
     *
     * @param xml      原始 BPMN XML
     * @param modelKey fe_wf_model.model_key
     * @return 重写后的 XML
     */
    static String rewriteProcessIdInXml(String xml, String modelKey) {
        if (xml == null || xml.isBlank() || modelKey == null || modelKey.isBlank()) {
            return xml;
        }
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            // 安全：禁止外部实体，防止 XXE 攻击
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(new org.xml.sax.InputSource(new StringReader(xml)));

            // 找到所有 &lt;bpmn:process&gt; 和 &lt;process&gt; 元素（任意 namespace）
            org.w3c.dom.NodeList processNodes = doc.getElementsByTagName("process");
            for (int i = 0; i < processNodes.getLength(); i++) {
                Element process = (Element) processNodes.item(i);
                if (process.hasAttribute("id")) {
                    String oldId = process.getAttribute("id");
                    process.setAttribute("id", modelKey);
                    log.info("【rewriteProcessIdInXml】DOM重写 process id: '{}' -> '{}'", oldId, modelKey);
                    updateBpmnPlaneReference(doc, oldId, modelKey);
                }
            }
            // 如果上面没找到，尝试带前缀（bpmn:）
            if (processNodes.getLength() == 0) {
                org.w3c.dom.NodeList prefixed = doc.getElementsByTagName("bpmn:process");
                for (int i = 0; i < prefixed.getLength(); i++) {
                    Element process = (Element) prefixed.item(i);
                    if (process.hasAttribute("id")) {
                        String oldId = process.getAttribute("id");
                        process.setAttribute("id", modelKey);
                        log.info("【rewriteProcessIdInXml】DOM重写 bpmn:process id: '{}' -> '{}'", oldId, modelKey);
                        updateBpmnPlaneReference(doc, oldId, modelKey);
                    }
                }
            }

            // 序列化回字符串，保留原始 XML 声明
            TransformerFactory tf = TransformerFactory.newInstance();
            // 安全基线：禁止解析外部 DTD / 样式表引用，防御 XXE（即便此处是序列化 DOM，也统一按安全配置收口）
            tf.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            tf.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
            Transformer transformer = tf.newTransformer();
            transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "no");
            transformer.setOutputProperty(OutputKeys.INDENT, "no");
            transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
            StringWriter writer = new StringWriter();
            transformer.transform(new DOMSource(doc), new StreamResult(writer));
            String rewrittenXml = writer.toString();

            // 固化 rewriteProcessIdInXml 出口的 XML，用于对比 fixSelfClosingTags 处理前后
            String rewriteOutFile = System.getProperty("java.io.tmpdir") + "/REWRITE_OUT_" + modelKey + "_" + System.currentTimeMillis() + ".bpmn20.xml";
            java.nio.file.Files.write(java.nio.file.Paths.get(rewriteOutFile), rewrittenXml.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            log.info("【rewriteProcessIdInXml 出口】DOM序列化XML已固化: {}", rewriteOutFile);

            // 【关键】DOM Transformer 会把空子元素（如 <bpmn:userTask .../>）变回 self-closing，
            // 这里用 regex 修复，确保传给 Flowable 的 XML 所有标签都显式闭合。
            String fixed = fixSelfClosingTags(rewrittenXml);
            int utOpen = 0, utClose = 0, p = 0;
            while ((p = fixed.indexOf("<bpmn:userTask", p)) != -1) { utOpen++; p += 14; }
            p = 0;
            while ((p = fixed.indexOf("</bpmn:userTask>", p)) != -1) { utClose++; p += 16; }
            log.info("【rewriteProcessIdInXml 出口 fixSelfClosingTags 后】userTask开={}闭={}, 总长度={}", utOpen, utClose, fixed.length());
            return fixed;
        } catch (Exception e) {
            // DOM 解析失败时退化到原始 XML（避免阻塞部署），并记录详细日志
            log.error("【rewriteProcessIdInXml】DOM重写失败，退化为原始XML: modelKey={}, xml长度={}, 错误={}",
                    modelKey, xml.length(), e.getMessage());
            return xml;
        }
    }

    // ==================== 操作日志记录 ====================

    /**
     * 记录操作日志
     * <p>
     * 2026-11-02 由 private 开放为 public：流程定义页（/workflow/workflow/definition）
     * 的按钮审计埋点需要在 Controller 层调用（发布/取消发布/编辑/步骤/引导/权限/
     * 名称/属性/编号/画流程图/外部使用等入口分散在 ModelController 与前端交互中，
     * 只有 Controller 能同时拿到 HttpServletRequest 以取真实客户端 IP）。
     * <p>
     * 内部整体 try/catch 吞异常仅记 WARN —— 审计日志属于旁路能力，绝不允许因为
     * 写日志失败而让用户的业务操作回滚或报错。
     *
     * @param modelId     模型ID
     * @param modelKey    模型Key
     * @param modelName   模型名称
     * @param operation   操作类型码，取值见 {@link #getOperationLabel(String)}
     * @param operatorId  操作人ID
     * @param operatorName 操作人姓名
     * @param operateIp   操作人IP
     * @param remark      备注
     */
    public void recordOpLog(Long modelId, String modelKey, String modelName,
                            String operation, Long operatorId, String operatorName,
                            String operateIp, String remark) {
        try {
            // 2026-09-04 DDD 分层整改：通过 Repository + 领域模型替代 Mapper + PO
            ModelOpLog opLog = ModelOpLog.builder()
                    .modelId(modelId)
                    .modelKey(modelKey)
                    .modelName(modelName)
                    .operation(operation)
                    .operatorId(operatorId)
                    .operatorName(operatorName)
                    .operateIp(operateIp)
                    .operateTime(LocalDateTime.now())
                    .remark(remark)
                    .build();
            modelOpLogRepository.save(opLog);
        } catch (Exception e) {
            log.warn("记录模型操作日志失败: modelId={}, operation={}, error={}", modelId, operation, e.getMessage());
        }
    }

    /**
     * 彻底删除模型（物理删除）
     *
     * @param id           模型ID
     * @param operatorId   操作人ID
     * @param operatorName 操作人姓名
     * @param operateIp    操作人IP
     */
    @Transactional(rollbackFor = Exception.class)
    public void purgeModel(Long id, Long operatorId, String operatorName, String operateIp) {
        WorkflowModel po = workflowModelRepository.findByIdIncludeDeleted(id).orElse(null);
        if (po == null) {
            throw new WorkflowBusinessException("模型不存在: " + id);
        }

        if (po.getDelFlag() == null || po.getDelFlag() != 1) {
            throw new WorkflowBusinessException("仅能彻底删除已删除的模型: " + id);
        }

        // 记录操作日志
        recordOpLog(po.getId(), po.getModelKey(), po.getModelName(),
                "purge", operatorId, operatorName, operateIp,
                "彻底删除模型，版本=" + po.getVersion());

        // 20260727-物理删除 fe_wf_proc_info：purgeModel 之前只删 fe_wf_model，
        //   fe_wf_proc_info 中对应 modelKey 的所有版本记录残留，导致流程发起能查到孤儿 proc_info。
        //   这里与软删 delete() 的逻辑对称：purge 必须把 proc_info 也清掉，
        //   才能保证"不管软删还是真删都不能发起新实例"。
        if (po.getModelKey() != null && !po.getModelKey().isBlank()) {
            try {
                int procInfoRows = procInfoRepository.deleteByModelKey(po.getModelKey());
                log.info("彻底删除流程定义级联物理删除 fe_wf_proc_info: modelId={}, modelKey={}, rows={}",
                        id, po.getModelKey(), procInfoRows);
            } catch (Exception e) {
                log.warn("级联物理删除 fe_wf_proc_info 失败但 fe_wf_model 已彻底删除: modelId={}, modelKey={}, err={}",
                        id, po.getModelKey(), e.getMessage());
            }
        }

        // 物理删除
        workflowModelRepository.deleteById(id);
    }

    /**
     * 查询操作日志（分页）
     */
    public PageResult<ModelOpLogDTO> listOpLogs(String keyword, String operation,
                                                  LocalDateTime startTime, LocalDateTime endTime,
                                                  Integer page, Integer size) {
        int offset = (page - 1) * size;
        List<ModelOpLog> list = modelOpLogRepository.findPage(keyword, operation, startTime, endTime, offset, size);
        long total = modelOpLogRepository.countPage(keyword, operation, startTime, endTime);

        List<ModelOpLogDTO> dtoList = new ArrayList<>();
        for (ModelOpLog po : list) {
            dtoList.add(convertToOpLogDTO(po));
        }

        return PageResult.of(dtoList, total, page, size);
    }

    /**
     * 导出操作日志
     */
    public List<ModelOpLogDTO> exportOpLogs(String keyword, String operation,
                                              LocalDateTime startTime, LocalDateTime endTime) {
        List<ModelOpLog> list = modelOpLogRepository.findAllForExport(keyword, operation, startTime, endTime);
        List<ModelOpLogDTO> dtoList = new ArrayList<>();
        for (ModelOpLog po : list) {
            dtoList.add(convertToOpLogDTO(po));
        }
        return dtoList;
    }

    private ModelOpLogDTO convertToOpLogDTO(ModelOpLog po) {
        ModelOpLogDTO dto = new ModelOpLogDTO();
        dto.setId(po.getId());
        dto.setModelId(po.getModelId());
        dto.setModelKey(po.getModelKey());
        dto.setModelName(po.getModelName());
        dto.setOperation(po.getOperation());
        dto.setOperationLabel(getOperationLabel(po.getOperation()));
        dto.setOperatorId(po.getOperatorId());
        dto.setOperatorName(po.getOperatorName());
        dto.setOperateIp(po.getOperateIp());
        dto.setOperateTime(po.getOperateTime());
        dto.setRemark(po.getRemark());
        return dto;
    }

    /**
     * 操作类型码 → 中文标签。
     * <p>
     * 2026-11-02 扩展：流程定义页要做全量按钮审计，除原有 5 个码外补齐
     * 新建/编辑/查看/步骤设置/引导配置/权限设置/名称表达式/属性设置/编号设置/
     * 画流程图/外部使用等埋点码。
     * <p>
     * default 分支原样返回码值：新增埋点码若忘了在这里登记，前端仍能看到原始英文码，
     * 而不是显示空白或被误标成「未知」，便于第一时间发现漏配。
     *
     * @param operation 操作类型码
     * @return 中文标签
     */
    private String getOperationLabel(String operation) {
        if (operation == null) return "未知";
        return switch (operation) {
            case "create" -> "新建";
            case "update" -> "编辑";
            case "view" -> "查看";
            case "delete" -> "删除";
            case "restore" -> "恢复";
            case "purge" -> "彻底删除";
            case "deploy" -> "发布";
            case "undeploy" -> "取消发布";
            case "steps" -> "步骤设置";
            case "guide" -> "引导配置";
            case "authority" -> "权限设置";
            case "workName" -> "名称表达式";
            case "property" -> "属性设置";
            case "number" -> "编号设置";
            // 2026-11-09 chenweihua：「应用看板」从步骤设置页移到定义列表「更多」，更名「应用配置」
            case "appConfig" -> "应用配置";
            case "bpmnEditor" -> "画流程图";
            case "externalUse" -> "外部使用";
            default -> operation;
        };
    }

    /**
     * 获取已删除模型列表
     *
     * @param name   模型名称（模糊查询）
     * @param page   页码
     * @param size   每页数量
     * @return 已删除模型分页列表
     */
    public PageResult<FlowModelDTO> listDeleted(String name, Integer page, Integer size) {
        List<WorkflowModel> modelList = workflowModelRepository.findDeletedList();

        // 过滤名称
        if (name != null && !name.isBlank()) {
            modelList = modelList.stream()
                    .filter(m -> m.getModelName() != null && m.getModelName().contains(name))
                    .toList();
        }

        // 分页处理
        int total = modelList.size();
        int start = (page - 1) * size;
        int end = Math.min(start + size, total);

        List<FlowModelDTO> rows = new ArrayList<>();
        if (start < total) {
            for (WorkflowModel po : modelList.subList(start, end)) {
                rows.add(convertToDTO(po));
            }
        }

        return PageResult.of(rows, (long) total, page, size);
    }

    /**
     * 获取版本历史
     * <p>开发时间：2026-09-11 — 合并 fe_wf_model 同行版本 + 发布快照版本列表
     */
    public List<FlowModelVersionDTO> getVersions(Long id) {
        List<FlowModelVersionDTO> versions = new ArrayList<>();

        WorkflowModel po = workflowModelRepository.findById(id).orElse(null);
        if (po == null) {
            return versions;
        }

        String modelKey = po.getModelKey();
        // 1) 发布快照表中的历史版本
        try {
            var published = processDefinitionVersionRepository.findAllVersionsByKey(modelKey);
            if (published != null) {
                for (var v : published) {
                    FlowModelVersionDTO dto = new FlowModelVersionDTO();
                    dto.setId(v.getId() != null ? String.valueOf(v.getId()) : null);
                    dto.setVersion(v.getVersion() != null ? v.getVersion() : 1);
                    dto.setName(v.getName() != null ? v.getName() : po.getModelName());
                    dto.setXml(v.getBpmnXmlSnapshot());
                    dto.setCreateTime(v.getPublishedTime() != null ? v.getPublishedTime() : v.getCreateTime());
                    versions.add(dto);
                }
            }
        } catch (Exception e) {
            log.warn("[getVersions] 读发布快照失败: modelKey={}, err={}", modelKey, e.getMessage());
        }

        // 2) 当前模型行（若版本号未出现在快照中则补一条）
        int currentVer = po.getVersion() != null ? po.getVersion() : 1;
        boolean hasCurrent = versions.stream().anyMatch(v -> v.getVersion() != null && v.getVersion() == currentVer);
        if (!hasCurrent) {
            FlowModelVersionDTO dto = new FlowModelVersionDTO();
            dto.setId(String.valueOf(po.getId()));
            dto.setVersion(currentVer);
            dto.setName(po.getModelName());
            dto.setXml(po.getBpmnXml() != null && !po.getBpmnXml().isBlank() ? po.getBpmnXml() : po.getModelEditorJson());
            dto.setCreateBy(po.getCreateBy() != null ? parseLong(po.getCreateBy()) : null);
            dto.setCreateTime(po.getCreateTime());
            versions.add(dto);
        }

        versions.sort((a, b) -> Integer.compare(
                b.getVersion() != null ? b.getVersion() : 0,
                a.getVersion() != null ? a.getVersion() : 0));
        return versions;
    }

    /**
     * 导出模型
     */
    public void export(Long id, jakarta.servlet.http.HttpServletResponse response) throws IOException {
        WorkflowModel po = workflowModelRepository.findById(id).orElse(null);
        if (po == null) {
            throw new WorkflowBusinessException("模型不存在: " + id);
        }

        String xml = po.getModelEditorJson();
        if (xml == null || xml.isBlank()) {
            xml = generateDefaultBpmnXml(po);
        }

        // 设置响应头
        String fileName = po.getModelKey() + ".bpmn20.xml";
        response.setContentType("application/xml");
        response.setHeader("Content-Disposition", "attachment; filename=\"" + fileName + "\"");
        response.getOutputStream().write(xml.getBytes(StandardCharsets.UTF_8));
        response.getOutputStream().flush();
    }

    /**
     * 导入模型
     *
     * 逐字节读取上传文件属不可回滚的磁盘IO，原实现把它包在事务里，
     * 数据库连接要一直占用到文件读完为止；这里把文件读取移到事务外，
     * 仅保留「查重 + 落库」这一段需要原子性的数据库操作。
     * 事务粒度由 TransactionTemplate 显式划定，回滚语义与原先的 rollbackFor=Exception.class 一致。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    public String importModel(MultipartFile file, Long categoryId) throws IOException {
        // 事务外：读取并解析文件内容
        String xml = new String(file.getBytes(), StandardCharsets.UTF_8);

        return new TransactionTemplate(transactionManager).execute(status -> {
            // 解析基本XML信息
            String key = extractModelKey(xml);
            String name = extractModelName(xml);
            if (name == null || name.isBlank()) {
                name = file.getOriginalFilename().replace(".bpmn20.xml", "");
            }

            // 检查Key唯一性
            WorkflowModel existing = workflowModelRepository.findByModelKey(key).orElse(null);
            if (existing != null) {
                throw new WorkflowBusinessException("模型KEY已存在: " + key);
            }

            // 2026-09-04 DDD 分层整改：通过 Repository + 领域模型替代 Mapper + PO
            WorkflowModel model = WorkflowModel.builder()
                    .modelName(name)
                    .modelKey(key != null ? key : "imported_" + System.currentTimeMillis())
                    .modelEditorJson(xml)
                    .categoryId(categoryId)
                    .status("draft")
                    .delFlag(0)
                    .createTime(LocalDateTime.now())
                    .createBy("system")
                    .build();
            model = workflowModelRepository.save(model);
            return String.valueOf(model.getId());
        });
    }

    /**
     * 获取分类列表
     */
    public List<FlowCategoryDTO> getCategoryList() {
        List<Category> categories = categoryRepository.findAllActive();
        return categories.stream().map(this::convertToCategoryDTO).toList();
    }

    /**
     * 创建分类
     */
    @Transactional(rollbackFor = Exception.class)
    public void createCategory(FlowCategoryCreateRequest request) {
        // 2026-09-04 DDD 分层整改：通过 Repository + 领域模型替代 Mapper + PO
        Category category = Category.builder()
                .categoryName(request.getName())
                .categoryCode(request.getCode())
                .parentId(request.getParentId())
                .sort(request.getSort() != null ? request.getSort() : 0)
                .status(request.getStatus() != null ? request.getStatus() : 0)
                .build();
        categoryRepository.save(category);
    }

    // ========== 工作名称表达式方法 ==========

    /**
     * 获取工作名称表达式列表
     *
     * @param procId 流程定义ID
     * @return 工作名称表达式DTO列表
     */
    public List<WorkflowWorkNameExpressionDTO> getWorkNameExpressions(String procId) {
        List<WorkNameExpression> poList = workNameExpressionRepository.findByProcId(procId);
        return poList.stream()
            .map(po -> new WorkflowWorkNameExpressionDTO(
                po.getId(),
                po.getProcId(),
                po.getExpressionText(),
                po.getExpressionName(),
                po.getIsDefault(),
                po.getCreateUser(),
                po.getCreateTime(),
                po.getUpdateTime()
            ))
            .toList();
    }

    /**
     * 获取默认工作名称表达式
     *
     * @param procId 流程定义ID
     * @return 默认工作名称表达式DTO
     */
    public WorkflowWorkNameExpressionDTO getDefaultWorkNameExpression(String procId) {
        List<WorkNameExpression> poList = workNameExpressionRepository.findByProcId(procId);
        WorkNameExpression defaultExpr = poList.stream()
            .filter(po -> Boolean.TRUE.equals(po.getIsDefault()))
            .findFirst()
            .orElse(null);

        if (defaultExpr == null && !poList.isEmpty()) {
            defaultExpr = poList.get(0);
        }

        if (defaultExpr != null) {
            return new WorkflowWorkNameExpressionDTO(
                defaultExpr.getId(),
                defaultExpr.getProcId(),
                defaultExpr.getExpressionText(),
                defaultExpr.getExpressionName(),
                defaultExpr.getIsDefault(),
                defaultExpr.getCreateUser(),
                defaultExpr.getCreateTime(),
                defaultExpr.getUpdateTime()
            );
        }
        return null;
    }

    /**
     * 保存工作名称表达式
     *
     * @param request   保存请求
     * @param createUser 创建人ID
     * @return 表达式ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveWorkNameExpression(WorkflowWorkNameExpressionSaveRequest request, Long createUser) {
        if (request.getId() != null) {
            // 更新
            if (Boolean.TRUE.equals(request.getIsDefault())) {
                workNameExpressionRepository.clearDefaultByProcId(request.getProcId());
            }
            workNameExpressionRepository.updateExpression(
                request.getId(),
                request.getExpressionText(),
                request.getExpressionName(),
                request.getIsDefault()
            );
            return request.getId();
        } else {
            // 新增
            if (Boolean.TRUE.equals(request.getIsDefault())) {
                workNameExpressionRepository.clearDefaultByProcId(request.getProcId());
            }
            workNameExpressionRepository.insertExpression(
                request.getProcId(),
                request.getExpressionText(),
                request.getExpressionName(),
                request.getIsDefault(),
                createUser
            );
            // 获取刚插入的记录ID
            List<WorkNameExpression> list = workNameExpressionRepository.findByProcId(request.getProcId());
            return list.isEmpty() ? null : list.get(list.size() - 1).getId();
        }
    }

    /**
     * 删除工作名称表达式
     *
     * @param id 表达式ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteWorkNameExpression(Long id) {
        workNameExpressionRepository.deleteById(id);
    }

    // ========== 私有方法 ==========

    private FlowModelDTO convertToDTO(WorkflowModel po) {
        // 20261015-统一映射：业务字段搬运改由 ModelBusinessFieldConverter 按 ModelBusinessFields
        // 字段清单自动生成，不再手写 21 行 setXxx(getXxx())。
        // 该转换器对 DTO 用 unmappedTargetPolicy=ERROR：领域模型新增字段而本 DTO 未暴露时直接编译失败，
        // 杜绝「存进去了但编辑框不回显」这类静默不一致。
        return ModelBusinessFieldConverter.INSTANCE.toFlowModelDTO(po);
    }

    private FlowCategoryDTO convertToCategoryDTO(Category po) {
        FlowCategoryDTO dto = new FlowCategoryDTO();
        dto.setId(String.valueOf(po.getId()));
        dto.setName(po.getCategoryName());
        dto.setCode(po.getCategoryCode());
        dto.setParentId(po.getParentId());
        dto.setSort(po.getSort());
        dto.setStatus(po.getStatus());
        return dto;
    }

    private String extractModelKey(String xml) {
        int idStart = xml.indexOf("id=\"");
        if (idStart > 0) {
            idStart += 4;
            int idEnd = xml.indexOf("\"", idStart);
            if (idEnd > idStart) {
                return xml.substring(idStart, idEnd);
            }
        }
        return null;
    }

    private String extractModelName(String xml) {
        int nameStart = xml.indexOf("name=\"");
        if (nameStart > 0) {
            nameStart += 6;
            int nameEnd = xml.indexOf("\"", nameStart);
            if (nameEnd > nameStart) {
                return xml.substring(nameStart, nameEnd);
            }
        }
        return null;
    }

    private String generateDefaultBpmnXml(WorkflowModel po) {
        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL"
                        xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI"
                        xmlns:dc="http://www.omg.org/spec/DD/20100524/DC"
                        targetNamespace="http://flowable.org/bpmn">
              <process id="%s" name="%s" isExecutable="true">
                <startEvent id="startEvent1"/>
              </process>
            </definitions>
            """.formatted(po.getModelKey(), po.getModelName());
    }

    private Long parseLong(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ==================== 版本管理（简化版） ====================

    /**
     * 另存为新版本
     * <p>
     * 当前实现：基于旧模型数据创建新 fe_wf_model 记录，version 在旧版本基础上 +1。
     * 后续若有真正的版本历史表（fe_wf_model_version），可平滑迁移。
     *
     * @return 新模型 VO（含新 id 和 version）
     */
    public org.flowengine.workflow.application.model.dto.FlowModelDTO saveAsNewVersion(
            Long modelId, String bpmnXml, String newName) {
        WorkflowModel old = workflowModelRepository.findById(modelId).orElse(null);
        if (old == null) {
            throw new WorkflowBusinessException("模型不存在: " + modelId);
        }

        if (bpmnXml == null || bpmnXml.isBlank()) {
            throw new WorkflowBusinessException("BPMN XML 不能为空");
        }

        int nextVersion = (old.getVersion() == null ? 0 : old.getVersion()) + 1;
        // 2026-09-04 DDD 分层整改：通过 Repository + 领域模型替代 Mapper + PO
        WorkflowModel nw = WorkflowModel.builder()
                .modelKey(old.getModelKey() + "_v" + nextVersion)
                .modelName(newName != null && !newName.isBlank() ? newName : old.getModelName())
                .version(nextVersion)
                .categoryId(old.getCategoryId())
                .description(old.getDescription())
                .bpmnXml(bpmnXml)
                .formJson(old.getFormJson())
                .status("draft")
                .delFlag(0)
                .createBy(old.getCreateBy())
                .createTime(LocalDateTime.now())
                .build();
        nw = workflowModelRepository.save(nw);
        return convertToDTO(nw);
    }

    /**
     * 获取指定版本的 BPMN XML
     * <p>
     * 开发时间：2026-09-11 — 按 version 解析：同行 modelKey+version → 发布快照 → 当前版兜底（仅 version 匹配时）
     */
    public String getVersionXml(Long modelId, Integer version) {
        WorkflowModel current = workflowModelRepository.findById(modelId).orElse(null);
        if (current == null) {
            throw new WorkflowBusinessException("模型不存在: " + modelId);
        }
        if (version == null) {
            return getModelXml(modelId);
        }
        Integer currentVer = current.getVersion() != null ? current.getVersion() : 1;
        if (version.equals(currentVer)) {
            return getModelXml(modelId);
        }

        // 1) 同 modelKey 的其它版本行
        try {
            var byVer = workflowModelRepository.findByModelKeyAndVersion(current.getModelKey(), version);
            if (byVer.isPresent()) {
                String xml = byVer.get().getBpmnXml();
                if (xml != null && !xml.isBlank()) {
                    return xml;
                }
                return getModelXml(byVer.get().getId());
            }
        } catch (Exception e) {
            log.warn("[getVersionXml] 按 modelKey+version 查询失败: modelId={}, version={}, err={}",
                    modelId, version, e.getMessage());
        }

        // 2) 发布快照表
        try {
            var snap = processDefinitionVersionRepository.findByKeyAndVersion(current.getModelKey(), version);
            if (snap.isPresent() && snap.get().getBpmnXmlSnapshot() != null
                    && !snap.get().getBpmnXmlSnapshot().isBlank()) {
                return snap.get().getBpmnXmlSnapshot();
            }
        } catch (Exception e) {
            log.warn("[getVersionXml] 读发布快照失败: modelKey={}, version={}, err={}",
                    current.getModelKey(), version, e.getMessage());
        }

        throw new WorkflowBusinessException(
                "指定版本不存在: modelId=" + modelId + ", version=" + version);
    }

    /**
     * 判断 Flowable 编辑器 JSON 是否对应"空画布"流程图。
     * <p>
     * 触发条件（任一即视为空画布）：
     * <ul>
     *   <li>解析失败（非 JSON）</li>
     *   <li>没有 childShapes 数组</li>
     *   <li>childShapes 数组为空</li>
     * </ul>
     * 用于 deploy() 在 bpmn_xml 缺失时给用户更精准的提示（"画布为空，请先设计"），
     * 而非含糊的"BPMN XML 为空"。
     */
    private boolean isEmptyCanvasFlowableJson(String editorJson) {
        if (editorJson == null || editorJson.isBlank()) {
            return true;
        }
        try {
            JsonNode root = objectMapper.readTree(editorJson);
            // Flowable 编辑器 JSON 结构：{ "modelId":..., "name":..., "model":{ "childShapes":[...], "stencil":{...} } }
            // 兼容：根直接是 childShapes
            JsonNode shapes = root.path("model").path("childShapes");
            if (shapes.isMissingNode() || shapes.isNull()) {
                shapes = root.path("childShapes");
            }
            if (shapes.isMissingNode() || shapes.isNull()) {
                return true;
            }
            if (!shapes.isArray()) {
                return false;
            }
            return shapes.size() == 0;
        } catch (Exception e) {
            log.warn("解析 Flowable 编辑器 JSON 失败，按空画布处理: {}", e.getMessage());
            return true;
        }
    }

    /**
     * 保存前的 XML 良构性校验（真正的 SAX 解析，不是标签名配对）。
     * <p>为什么要加：前端曾用 "<$1></$1>" 处理自闭合标签，而 $1 里连带属性一起捕获，
     * 产出 {@code <bpmn:userTask id="A" name="B" ></bpmn:userTask id="A" name="B" >}
     * 这种带属性的闭标签。语法非法但"标签名能配上"，粗粒度自检照样通过，
     * 于是一路写进库，bpmn-js 与 Flowable 双双报 closing tag mismatch，
     * 只能手工订正数据。宁可这次保存失败并给出具体行号，也不让坏 XML 落库。
     */
    private void assertWellFormedXml(String xml, Long modelId) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            // 安全基线：与 extractFirstUserTaskIdFromXml 一致，禁止 DTD 与外部实体（防 XXE）
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            DocumentBuilder builder = factory.newDocumentBuilder();
            builder.parse(new org.xml.sax.InputSource(new StringReader(xml)));
        } catch (Exception e) {
            log.warn("[saveXml] BPMN XML 良构性校验失败，拒绝入库: modelId={}, err={}", modelId, e.getMessage());
            throw new WorkflowBusinessException("BPMN XML 格式非法，已拒绝保存：" + e.getMessage());
        }
    }

    /**
     * 将 BPMN XML 中所有自闭合的任务节点和 Flowable 扩展标签改为显式闭合。
     * bpmn-js 18.21.0 + moddle-xml 会将无子元素的 UserTask/ServiceTask 等序列化为
     * 自闭合标签 &lt;bpmn:userTask .../&gt;，但 Flowable XML parser 要求必须配对闭合。
     *
     * <p>属性段必须用 {@code [^>]*}，不能用历史上的 {@code [^/]*}：
     * {@code [^/]} 允许匹配 '&gt;' 与换行，正则会从 {@code <bpmn:process ...>} 一路吃穿到
     * 下一个自闭合标签的 '/&gt;'，产出 {@code <bpmn:startEvent ...></bpmn:process>} 这种错配闭标签，
     * bpmn-js 与 Flowable 都会报 closing tag mismatch（曾导致库里多条模型永久打不开）。
     * 限定 {@code [^>]} 后只在单个标签内匹配，重复执行幂等。
     */
    private static String fixSelfClosingTags(String xml) {
        String result = xml
                .replaceAll("<(bpmn:[a-zA-Z]+)([^>]*)/>", "<$1$2></$1>")
                .replaceAll("<(flowable:[a-zA-Z]+)([^>]*)/>", "<$1$2></$1>");
        return result;
    }

    /**
     * 从 BPMN XML 中提取"第一个用户任务节点"的 id。
     * <p>
     * 用途：{@code fe_wf_proc_info.stepid} 是 NOT NULL 字段，部署新版本时必须写入。
     * 历史数据（首次部署）尚无 step_setting 可参考，因此直接从 BPMN XML 的 {@code <bpmn:userTask id="..."/>}
     * 节点中按文档顺序取第一个，匹配 {@link org.flowengine.workflow.application.workflow.service.WorkflowStartStepApplicationService#findFirstTaskFromBpmnModel} 的语义。
     * <p>
     * 解析失败（XML 不合法 / 没有 userTask / 异常）→ 返回空字符串，调用方需自行兜底；
     * <strong>不能抛异常阻塞部署主流程</strong>。
     */
    static String extractFirstUserTaskIdFromXml(String xml) {
        if (xml == null || xml.isBlank()) {
            return "";
        }
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(false);
            // 安全：禁止外部实体，防止 XXE 攻击
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(new org.xml.sax.InputSource(new StringReader(xml)));

            // 按文档顺序遍历，找第一个带 id 的 userTask
            NodeList userTasks = doc.getElementsByTagName("userTask");
            for (int i = 0; i < userTasks.getLength(); i++) {
                Element ut = (Element) userTasks.item(i);
                String id = ut.getAttribute("id");
                if (id != null && !id.isBlank()) {
                    return id;
                }
            }
            // 兼容带 bpmn: 前缀（namespace-aware 关闭后也以 localName 匹配，但保险起见再匹配一次）
            if (userTasks.getLength() == 0) {
                NodeList prefixed = doc.getElementsByTagName("bpmn:userTask");
                for (int i = 0; i < prefixed.getLength(); i++) {
                    Element ut = (Element) prefixed.item(i);
                    String id = ut.getAttribute("id");
                    if (id != null && !id.isBlank()) {
                        return id;
                    }
                }
            }
            log.warn("【extractFirstUserTaskIdFromXml】BPMN 中未找到任何 userTask 节点");
            return "";
        } catch (Exception e) {
            log.warn("【extractFirstUserTaskIdFromXml】解析失败: err={}", e.getMessage());
            return "";
        }
    }
}
