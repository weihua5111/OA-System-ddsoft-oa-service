package org.flowengine.workflow.application.workflow.service;

import cn.dev33.satoken.stp.StpUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.PageResult;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.dto.ModelCategoryDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessDefinitionDTO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessAuthorityPO;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessAuthorityMapper;
import org.flowengine.workflow.application.workflow.vo.ProcessDefinitionVO;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.CategoryMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.WfFavoriteMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowModelMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.CategoryPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.WfFavoritePO;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO;
import org.flowable.bpmn.model.BpmnModel;
import org.flowable.engine.ProcessEngine;
import org.flowable.engine.RepositoryService;
import org.flowable.engine.repository.Deployment;
import org.flowable.engine.repository.ProcessDefinition;
import org.flowable.engine.repository.ProcessDefinitionQuery;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

    @Service
    @RequiredArgsConstructor
    @Slf4j
    public class ProcessDefinitionApplicationService {

    private final RepositoryService repositoryService;
    private final ProcessEngine processEngine;
    private final FlowableEngineService flowableEngineService;
    private final ProcessInstanceRepository processInstanceRepository;
    private final CategoryMapper categoryMapper;
    private final ProcInfoMapper procInfoMapper;
    private final WorkflowModelMapper workflowModelMapper;
    private final ProcessAuthorityMapper processAuthorityMapper;
    private final WfFavoriteMapper wfFavoriteMapper;
    private final org.flowengine.workflow.infrastructure.sys.mapper.SysDeptMapper sysDeptMapper;
    private final org.flowengine.workflow.infrastructure.sys.mapper.SysRoleMapper sysRoleMapper;
    private final org.flowengine.workflow.infrastructure.sys.mapper.SysUserMapper sysUserMapper;

    /**
     * 无发起权限配置时的策略：deny（默认，新产品）/ allow（历史兼容）。
     * 开发时间：2026-09-11
     */
    @Value("${flowengine.workflow.start-authority.empty-policy:deny}")
    private String emptyAuthPolicy;

    /**
     * 20261107-chenweihua-单次扫描已部署定义的上限（条）。
     *
     * <p>为什么必须有上限：{@code latestVersion().list()} 是无界查询，流程定义随版本迭代
     * 只增不减，最终会把整张 act_re_procdef 拉进内存再在应用层分页——列表接口的耗时和堆占用
     * 随历史数据线性增长，且不影响单页 20 行的体验，属于典型的「今天没问题、明天忽然很慢」。
     *
     * <p>为什么不能直接改成 Flowable 分页（listPage(sum, size)）：本接口返回前要按
     * fe_wf_model 反查过滤「孤儿 deployment」和「软删 model」，过滤后行数不等于 Flowable 的
     * count，DB 层分页会让某些页空着、某些页少几条。要做到真正精确分页，必须把
     * fe_wf_model 的关联下推到 SQL —— Flowable 的 ProcessDefinitionQuery 不支持 join，
     * 那是接口层重构（新写一条 act_re_procdef ⋈ fe_wf_model 的分页查询），不在本次范围。
     *
     * <p>取值推导：单页 20 行、列表页最多翻到第 25 页（500 行）即可覆盖日常操作；
     * 2000 条留 4 倍余量，同时把最坏情况的内存占用锁在可控量级。超过上限时按前 2000 条
     * 分页并 WARN，行为可预期（有界但可能不全），而不是无界扫描。
     */
    private static final int MAX_PROC_DEF_SCAN = 2000;

    public List<ProcessDefinitionVO> getDefinitionList(Long cateid) {
        List<ProcInfoPO> list;
        if (cateid != null) {
            list = procInfoMapper.selectByCateid(cateid);
        } else {
            list = procInfoMapper.selectAllActive();
        }
        List<ProcessDefinitionDTO> dtoList = WorkflowPOConverter.INSTANCE.toProcessDefinitionDTOList(list);
        return convertDtoToVoList(dtoList);
    }

    public ProcessDefinitionVO getDefinition(String procId) {
        ProcInfoPO po = procInfoMapper.selectByProcId(procId);
        if (po == null) {
            throw new WorkflowBusinessException("流程定义不存在: " + procId);
        }
        ProcessDefinitionDTO dto = WorkflowPOConverter.INSTANCE.toProcessDefinitionDTO(po);
        return convertDtoToVo(dto);
    }

    public ProcessDefinitionVO getDefinitionByKey(String key) {
        ProcInfoPO po = procInfoMapper.selectLatestByKey(key);
        if (po == null) {
            throw new WorkflowBusinessException("流程不存在: " + key);
        }
        ProcessDefinitionDTO dto = WorkflowPOConverter.INSTANCE.toProcessDefinitionDTO(po);
        return convertDtoToVo(dto);
    }

    public List<ProcessDefinitionVO> getVersions(String key) {
        List<ProcInfoPO> versions = procInfoMapper.selectByKey(key);
        List<ProcessDefinitionDTO> dtoList = WorkflowPOConverter.INSTANCE.toProcessDefinitionDTOList(versions);
        return convertDtoToVoList(dtoList);
    }

    /**
     * 20260805-fix：根据 modelId 获取流程版本列表
     * <p>
     * 背景：前端传入的 modelKey 可能与 fe_wf_proc_info.key 不一致，
     * 导致 /key/{key}/versions 返回空。通过 modelId 先查到 modelKey，
     * 再查询所有版本。
     *
     * @param modelId 前端传入的模型ID（fe_wf_model.id）
     * @return 版本列表
     */
    public List<ProcessDefinitionVO> getVersionsByModelId(String modelId) {
        if (modelId == null || modelId.isBlank()) {
            return Collections.emptyList();
        }
        try {
            // 先通过 modelId 查到 modelKey
            WorkflowModelPO model = workflowModelMapper.selectById(Long.parseLong(modelId));
            if (model == null || model.getModelKey() == null) {
                log.warn("[getVersionsByModelId] 未找到 model, modelId={}", modelId);
                return Collections.emptyList();
            }
            String modelKey = model.getModelKey();
            log.info("[getVersionsByModelId] modelId={} -> modelKey={}", modelId, modelKey);

            // 再通过 modelKey 查询所有版本（使用 Flowable 的最新方法）
            List<ProcessDefinitionDTO> dtoList = getVersionsByKey(modelKey);
            return convertDtoToVoList(dtoList);
        } catch (NumberFormatException e) {
            log.warn("[getVersionsByModelId] modelId 格式错误: {}", modelId);
            return Collections.emptyList();
        }
    }

    /**
     * 20260801-bug-fix：取 Flowable 真实已部署的最新版本号
     *
     * <p>背景：fe_wf_model.proc_version / fe_wf_proc_info.version 与 Flowable.act_re_procdef.version_
     * 历史上不一致（FlowableModelEditorService.publishModel 不维护业务表）。前端 BPMN 编辑器、流程定义页
     * 显示的版本号常落后于 Flowable 实际部署。本方法直接查 Flowable 的 latestVersion，作为单一可信源。
     *
     * @param modelKey 流程 modelKey（fe_wf_model.model_key）
     * @return Map 包含 key（modelKey）、version（Flowable 真实版本，未部署时为 0）、deploymentId
     */
    public Map<String, Object> getLatestDeployedVersion(String modelKey) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("key", modelKey);
        result.put("version", 0);
        result.put("deploymentId", null);
        if (modelKey == null || modelKey.isBlank()) {
            return result;
        }
        try {
            ProcessDefinition latest = repositoryService.createProcessDefinitionQuery()
                    .processDefinitionKey(modelKey)
                    .latestVersion()
                    .singleResult();
            if (latest != null) {
                int v = latest.getVersion();
                result.put("version", v);
                result.put("deploymentId", latest.getDeploymentId());
            }
        } catch (Exception e) {
            log.warn("[getLatestDeployedVersion] 查询 Flowable 失败: modelKey={}, err={}",
                    modelKey, e.getMessage());
        }
        return result;
    }

    /**
     * 发起/查询用流程定义列表（单源：仅 Flowable 已部署 + 发起权限/收藏过滤）。
     * <p>
     * 草稿请走 {@link #listDrafts}；已发布无权限过滤请走 {@link #listPublished}。
     * 历史上本方法会先拼 fe_wf_model 草稿再剔除，造成无意义全表扫描，已去掉。
     */
    public PageResult<ProcessDefinitionDTO> list(String keyword, Long categoryId, String kind,
                                               Integer page, Integer size,
                                               Long currentUserId, Long currentDeptId, boolean isAdmin) {
        List<ProcessDefinitionDTO> allResults = new ArrayList<>();
        Set<String> favoritedKeys = new HashSet<>();

        List<ProcessDefinition> allDeployed = repositoryService.createProcessDefinitionQuery()
                .latestVersion().list();
        List<ProcessDefinition> definitions = allDeployed;
        if (keyword != null && !keyword.isBlank()) {
            java.util.List<ProcessDefinition> keywordFiltered = new java.util.ArrayList<>();
            for (ProcessDefinition def : definitions) {
                if (def.getName() != null && def.getName().contains(keyword)) {
                    keywordFiltered.add(def);
                }
            }
            definitions = keywordFiltered;
        }

        allResults.addAll(buildPublished(definitions, categoryId));

        if (categoryId != null) {
            String targetCatId = String.valueOf(categoryId);
            java.util.Iterator<ProcessDefinitionDTO> itDeploy = allResults.iterator();
            while (itDeploy.hasNext()) {
                ProcessDefinitionDTO d = itDeploy.next();
                if (!targetCatId.equals(d.getCategory())) {
                    itDeploy.remove();
                }
            }
        }

        // 权限过滤：按"发起权限(authorityType=1)"过滤当前用户可发起的流程
        if (!isAdmin && currentUserId != null) {
            List<ProcessDefinitionDTO> filtered = new ArrayList<>();
            for (ProcessDefinitionDTO dto : allResults) {
                String flowIdForAuth = dto.getId();
                if (flowIdForAuth == null || flowIdForAuth.isBlank()) {
                    filtered.add(dto);
                    continue;
                }
                boolean allowed = checkStartAuthority(flowIdForAuth, currentUserId, currentDeptId);
                if (allowed) {
                    filtered.add(dto);
                }
            }
            allResults = filtered;
        }

        // 收藏处理
        java.util.List<WfFavoritePO> favList = null;
        if (wfFavoriteMapper != null) {
            String userIdForFav = null;
            try {
                userIdForFav = StpUtil.getLoginIdAsString();
            } catch (Exception ignored) {
            }
            if (userIdForFav == null || userIdForFav.isBlank()) {
                if (currentUserId != null) {
                    userIdForFav = String.valueOf(currentUserId);
                }
            }
            if (userIdForFav != null && !userIdForFav.isBlank()) {
                try {
                    favList = wfFavoriteMapper.selectByUserIdAndStatus(
                            userIdForFav, "ACTIVE");
                    if (favList != null) {
                        for (WfFavoritePO fav : favList) {
                            if (!"PROCESS_DEF".equals(fav.getFavoriteType())) {
                                continue;
                            }
                            if (fav.getProcKey() != null && !fav.getProcKey().isBlank()) {
                                favoritedKeys.add(fav.getProcKey());
                            }
                        }
                    }
                } catch (Exception e) {
                    log.warn("【收藏】查询用户收藏失败: userId={}, err={}", userIdForFav, e.getMessage());
                }
            }

            for (ProcessDefinitionDTO dto : allResults) {
                dto.setCollection(dto.getKey() != null && favoritedKeys.contains(dto.getKey()));
            }

            if ("favorite".equalsIgnoreCase(kind)) {
                java.util.Iterator<ProcessDefinitionDTO> favIt = allResults.iterator();
                while (favIt.hasNext()) {
                    ProcessDefinitionDTO dto = favIt.next();
                    if (dto.getKey() == null || !favoritedKeys.contains(dto.getKey())) {
                        favIt.remove();
                    }
                }
                final java.util.Map<String, java.time.LocalDateTime> favTimeMap = new java.util.HashMap<>();
                if (favList != null) {
                    for (WfFavoritePO fav : favList) {
                        if (fav.getProcKey() != null && fav.getFavoriteTime() != null) {
                            favTimeMap.put(fav.getProcKey(), fav.getFavoriteTime());
                        }
                    }
                }
                java.util.List<ProcessDefinitionDTO> sorted = new java.util.ArrayList<>(allResults);
                sorted.sort((a, b) -> {
                    java.time.LocalDateTime ta = favTimeMap.getOrDefault(a.getKey(), java.time.LocalDateTime.MIN);
                    java.time.LocalDateTime tb = favTimeMap.getOrDefault(b.getKey(), java.time.LocalDateTime.MIN);
                    return tb.compareTo(ta);
                });
                allResults = sorted;
            }
        }

        if ("recent".equalsIgnoreCase(kind)) {
            final java.util.Map<String, Long> modelUpdateTime = new java.util.HashMap<>();
            java.util.List<ProcessDefinitionDTO> sorted = new java.util.ArrayList<>(allResults);
            final java.util.Map<String, Long> flowableDeploymentTimeMap = new java.util.HashMap<>();
            java.util.Set<String> deploymentIds = new java.util.LinkedHashSet<>();
            for (ProcessDefinition def : definitions) {
                if (def.getDeploymentId() != null) deploymentIds.add(def.getDeploymentId());
            }
            if (!deploymentIds.isEmpty() && flowableEngineService != null) {
                flowableDeploymentTimeMap.putAll(flowableEngineService.getDeploymentTimeBatch(deploymentIds));
            }
            for (ProcessDefinition def : definitions) {
                String resolvedId = resolveModelId(def);
                if (resolvedId != null) {
                    Long t = flowableDeploymentTimeMap.get(def.getDeploymentId());
                    if (t != null) modelUpdateTime.put(resolvedId, t);
                }
            }
            sorted.sort((a, b) -> {
                Long ta = modelUpdateTime.getOrDefault(a.getId(), 0L);
                Long tb = modelUpdateTime.getOrDefault(b.getId(), 0L);
                return Long.compare(tb, ta);
            });
            allResults = sorted;
        }

        fillDeptFields(allResults);

        long total = allResults.size();
        if (page == null || size == null || page < 1 || size < 1) {
            int fallbackSize = Math.max((int) total, 1);
            return PageResult.of(allResults, total, 1, fallbackSize);
        }
        int start = (page - 1) * size;
        int end = Math.min(start + size, allResults.size());

        List<ProcessDefinitionDTO> pageResult = new ArrayList<>();
        if (start < allResults.size()) {
            pageResult = allResults.subList(start, end);
        }

        return PageResult.of(pageResult, total, page, size);
    }
    /**
     * 草稿/未发布流程的单源列表（fe_wf_model，SQL 分页）。
     * <p>
     * 已部署到 Flowable 的 model_key 会被排除，避免与 {@link #listPublished}/{@link #list} 重复。
     * 前端定义页：published → {@code /published}，drafts → {@code /drafts}。
     */
    public PageResult<ProcessDefinitionDTO> listDrafts(String keyword, Long categoryId,
                                                       Integer page, Integer size) {
        Set<String> deployedModelKeys = new HashSet<>();
        try {
            // 20261107-chenweihua：这里只为拿「已部署 modelKey 集合」做排除，同样不能无界扫描
            // （理由见 MAX_PROC_DEF_SCAN 注释）。超上限时集合不全，表现为少量本该被排除的
            // 草稿行会在列表里多出现一次，属可接受的降级，由 WARN 留痕。
            List<ProcessDefinition> deployed = repositoryService.createProcessDefinitionQuery()
                    .latestVersion().listPage(0, MAX_PROC_DEF_SCAN);
            if (deployed.size() >= MAX_PROC_DEF_SCAN) {
                log.warn("[listDrafts] 已部署流程定义达到扫描上限 {} 条，草稿排除集合可能不全", MAX_PROC_DEF_SCAN);
            }
            for (ProcessDefinition def : deployed) {
                if (def.getKey() != null && !def.getKey().isBlank()) {
                    deployedModelKeys.add(def.getKey());
                }
            }
        } catch (Exception e) {
            log.warn("[listDrafts] 查询已部署 modelKey 失败，将不做排除: {}", e.getMessage());
        }

        String kw = (keyword != null && !keyword.isBlank()) ? keyword.trim() : null;
        Long catId = categoryId;
        boolean paged = page != null && size != null && page >= 1 && size >= 1;
        int safePage = paged ? page : 1;
        int safeSize = paged ? Math.min(size, 500) : 5000;
        int offset = (safePage - 1) * safeSize;

        long total = workflowModelMapper.countDraftModels(kw, catId, deployedModelKeys);
        List<WorkflowModelPO> draftModels = total == 0
                ? java.util.Collections.emptyList()
                : workflowModelMapper.selectDraftModelsPage(kw, catId, deployedModelKeys, offset, safeSize);

        // SQL 已过滤 keyword/category/excludeKeys/latest/del；buildDrafts 传入 empty exclude 避免二次过滤
        List<ProcessDefinitionDTO> all = buildDrafts(draftModels, java.util.Collections.emptySet(), null, null);
        fillDeptFields(all);
        fillCreatorNames(all);
        if (!paged) {
            int fallbackSize = Math.max((int) total, 1);
            return PageResult.of(all, total, 1, fallbackSize);
        }
        return PageResult.of(all, total, safePage, safeSize);
    }
    /**
     * 20260801-bug-fix：从 fe_wf_model 行构造 draft 流程定义 DTO。
     * dedup 规则：
     *   - latest_version=false：历史行，跳过
     *   - del_flag=2：硬删，跳过
     *   - del_flag=1：软删，不返回（恢复走独立接口）
     *   - model.status='published' 且 deployedModelKeys 命中：published（双源场景下让 list() 走 Flowable）
     *   - model.status='published' 但 Flowable 没部署：publish_pending（数据不一致警告）
     *   - 其他：draft
     */
    private List<ProcessDefinitionDTO> buildDrafts(List<WorkflowModelPO> draftModels,
                                                   Set<String> deployedModelKeys,
                                                   String keyword, Long categoryId) {
        List<ProcessDefinitionDTO> out = new ArrayList<>();
        if (draftModels == null || draftModels.isEmpty()) {
            return out;
        }

        // === Phase 1: 过滤（不动 DB） ===
        List<WorkflowModelPO> filtered = new ArrayList<>();
        for (WorkflowModelPO model : draftModels) {
            if (Boolean.FALSE.equals(model.getLatestVersion())) continue;
            if (model.getDelFlag() != null && model.getDelFlag() == 2) continue;
            if (model.getDelFlag() != null && model.getDelFlag() == 1) continue; // 软删草稿不展示
            if (!deployedModelKeys.isEmpty() && deployedModelKeys.contains(model.getModelKey())) continue;
            if (keyword != null && !keyword.isBlank()) {
                if (model.getModelName() == null || !model.getModelName().contains(keyword)) continue;
            }
            if (categoryId != null) {
                if (model.getCategoryId() == null
                        || !model.getCategoryId().equals(String.valueOf(categoryId))) continue;
            }
            filtered.add(model);
        }

        // === Phase 2: 批量查分类 ===
        // 20261017-chenweihua：fe_wf_model.category_id 已迁移为 bigint，存的就是 fe_wf_category.id 主键。
        // 因此这里必须按主键批量查（BaseMapper.selectBatchIds），而不是 20260804 那次修的
        // selectBatchIdsByCategoryId（那是按 fe_wf_category.category_id 业务 UUID 查的）——
        // 两者键不同源，模型里的值永远匹配不上业务 UUID，列表"业务分类"列会一直是空的。
        java.util.Set<Long> categoryIdSet = new java.util.LinkedHashSet<>();
        for (WorkflowModelPO m : filtered) {
            if (m.getCategoryId() == null) continue;
            categoryIdSet.add(m.getCategoryId());
        }
        java.util.Map<Long, CategoryPO> categoryByIdMap = new java.util.HashMap<>();
        if (!categoryIdSet.isEmpty() && categoryMapper != null) {
            try {
                List<CategoryPO> categoryList = categoryMapper.selectBatchIds(categoryIdSet);
                if (categoryList != null) {
                    for (CategoryPO c : categoryList) {
                        if (c != null && c.getId() != null) {
                            categoryByIdMap.put(c.getId(), c);
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("【buildDrafts】批量查分类失败: count={}, err={}", categoryIdSet.size(), e.getMessage());
            }
        }

        // === Phase 3: 内存组装 DTO ===
        for (WorkflowModelPO model : filtered) {
            ProcessDefinitionDTO dto = new ProcessDefinitionDTO();
            dto.setId(String.valueOf(model.getId()));
            dto.setKey(model.getModelKey());
            dto.setName(model.getModelName());
            dto.setVersion(0);
            dto.setDescription(model.getDescription());
            dto.setCategory(model.getCategoryId() == null ? null : String.valueOf(model.getCategoryId()));
            dto.setSuspended(false);
            dto.setIsDeleted(false);

            // 20261015-bug-fix：原先只 set 了 id/key/name/version/description/category，
            // 导致列表页「创建日期」「创建人」「外部使用」三列对草稿行全部渲染为空
            // （外部使用永远不勾选，用户在弹窗里设了外部使用也看不出生效）。
            // 业务表单保存的字段必须能在列表里读回来，这里按 fe_wf_model 原值透传。
            dto.setCreateTime(model.getCreateTime());
            dto.setCreateBy(model.getCreateBy());
            dto.setExternalUse(model.getExternalUse());

            String modelStatus = model.getStatus();
            if ("published".equals(modelStatus) && deployedModelKeys.contains(model.getModelKey())) {
                dto.setStatus("published");
            } else if ("published".equals(modelStatus)) {
                log.warn("【发起流程】数据不一致: model.id={}, modelKey={} 状态为 published 但 Flowable 无部署记录",
                        model.getId(), model.getModelKey());
                dto.setStatus("publish_pending");
            } else {
                dto.setStatus("draft");
            }
            if (model.getCategoryId() != null) {
                CategoryPO category = categoryByIdMap.get(model.getCategoryId());
                if (category != null) {
                    dto.setCategoryName(category.getCategoryName());
                } else if (categoryMapper != null) {
                    // 20260804-bug-fix：兜底现查一次（处理 categoryIdSet 收集遗漏的场景）
                    try {
                        CategoryPO one = categoryMapper.selectById(model.getCategoryId());
                        if (one != null && one.getCategoryName() != null) {
                            dto.setCategoryName(one.getCategoryName());
                        }
                    } catch (Exception ignore) {
                        // 静默失败
                    }
                }
            }
            // 20260801-bug-fix：来源标识
            dto.setSource("model");
            out.add(dto);
        }
        return out;
    }

    /**
     * 20260801-bug-fix：从 Flowable {@code ProcessDefinition} 构造已部署流程定义 DTO。
     *
     * <p>逻辑要点：
     * <ul>
     *   <li>id 必须解析为 fe_wf_model.id（Long 字符串），否则前端调 /flow/model/{id} 拿不到</li>
     *   <li>多重兜底反查：deployment.category_ → def.key → def.category</li>
     *   <li>孤儿 deployment（fe_wf_model 无对应行）直接 continue</li>
     *   <li>软删 model（del_flag=1）也直接 continue，避免发起页出现"我删了还能发起"</li>
     *   <li>分类过滤在反查之后用 resolvedModel.getCategoryId() 做精确匹配</li>
     *   <li>status='suspended' / 'published' / 'deleted'</li>
     * </ul>
     */
    /**
     * 20260801-bug-fix：从 Flowable {@code ProcessDefinition} 构造已部署流程定义 DTO。
     *
     * <p><b>批量优化（高性能版）</b>：
     * <ul>
     *   <li>收集所有 deploymentId → 一次查 act_re_deployment 一大批（避免循环 100 次 SQL）</li>
     *   <li>收集所有 modelKey（deploymentCategory / def.key / def.category）→ 一次 selectByModelKeyIncludeDeletedBatch</li>
     *   <li>收集所有 model.id → 一次 BaseMapper.selectBatchIds</li>
     *   <li>收集所有 categoryId → 一次 CategoryMapper.batchSelect</li>
     * </ul>
     *
     * <p>100 个流程定义：原版 600+ 次 SQL → 优化版 4 次 SQL。
     */
    private List<ProcessDefinitionDTO> buildPublished(List<ProcessDefinition> definitions, Long categoryId) {
        List<ProcessDefinitionDTO> out = new ArrayList<>();
        if (definitions == null || definitions.isEmpty()) {
            return out;
        }

        // === Phase 1: 收集候选集合 ===
        java.util.Set<String> deploymentIdSet = new java.util.LinkedHashSet<>();
        java.util.Set<String> modelKeyCandidates = new java.util.LinkedHashSet<>();
        for (ProcessDefinition def : definitions) {
            if (def.getDeploymentId() != null && !def.getDeploymentId().isBlank()) {
                deploymentIdSet.add(def.getDeploymentId());
            }
            if (def.getKey() != null && !def.getKey().isBlank()) {
                modelKeyCandidates.add(def.getKey());
            }
            if (def.getCategory() != null && !def.getCategory().isBlank()
                    && !def.getCategory().startsWith("http")) {
                modelKeyCandidates.add(def.getCategory());
            }
        }

        // === Phase 2: 批量查数据库 ===

        // 2.1) 批量查 deployment.category_（必须在 Flowable 数据源查）
        java.util.Map<String, String> deploymentCategoryMap = new java.util.HashMap<>();
        if (flowableEngineService != null && !deploymentIdSet.isEmpty()) {
            deploymentCategoryMap = flowableEngineService.getDeploymentCategoryBatch(deploymentIdSet);
        }
        // 把 deploymentCategory 里有效的 modelKey 也加入候选
        for (String cat : deploymentCategoryMap.values()) {
            if (cat != null && !cat.isBlank() && !cat.startsWith("http")) {
                modelKeyCandidates.add(cat);
            }
        }

        // 2.2) 批量查 fe_wf_model（按 modelKey 集合）
        // 20260804-bug-fix：fe_wf_model 同一 modelKey 多行（已部署多版本 + 草稿 + 历史），原代码用 HashMap 直接 put 会被末位行覆盖。
        //          应用层按以下规则判优，只保留"最权威"那一行：
        //          1) del_flag != 0（软删）直接跳过
        //          2) latest_version=TRUE 行优先于 FALSE
        //          3) proc_version 大的优先（已部署最新）
        //          4) 同条件下取 id 大的（最晚写入）
        //          配合 mapper 已 ORDER BY latest_version DESC, proc_version DESC, id DESC，应用层只在同 modelKey 第二次出现时做判优。
        java.util.Map<String, WorkflowModelPO> modelByKeyMap = new java.util.HashMap<>();
        if (!modelKeyCandidates.isEmpty()) {
            List<WorkflowModelPO> found = workflowModelMapper
                    .selectByModelKeyIncludeDeletedBatch(modelKeyCandidates);
            if (found != null) {
                for (WorkflowModelPO m : found) {
                    if (m == null || m.getModelKey() == null) continue;
                    if (m.getDelFlag() != null && m.getDelFlag() != 0) continue; // 跳过软删
                    WorkflowModelPO existing = modelByKeyMap.get(m.getModelKey());
                    if (existing == null) {
                        modelByKeyMap.put(m.getModelKey(), m);
                    } else {
                        // 判优：latest_version=TRUE 优先
                        boolean newIsLatest = Boolean.TRUE.equals(m.getLatestVersion());
                        boolean oldIsLatest = Boolean.TRUE.equals(existing.getLatestVersion());
                        if (newIsLatest && !oldIsLatest) {
                            modelByKeyMap.put(m.getModelKey(), m);
                        } else if (newIsLatest == oldIsLatest) {
                            // 同 latest 状态：proc_version 大的优先
                            int newPv = m.getProcVersion() == null ? 0 : m.getProcVersion();
                            int oldPv = existing.getProcVersion() == null ? 0 : existing.getProcVersion();
                            if (newPv > oldPv) {
                                modelByKeyMap.put(m.getModelKey(), m);
                            }
                        }
                    }
                }
            }
        }

        // 2.3) 收集所有 model 的 categoryId（用于批量查 fe_wf_category）
        // 20261017-chenweihua：category_id 已迁移为 bigint，存的就是 fe_wf_category.id 主键，
        // 因此按主键批量查；原 selectBatchIdsByCategoryId 走的是业务 UUID 列，键不同源永远匹配不上。
        java.util.Set<Long> categoryIdSet = new java.util.LinkedHashSet<>();
        for (WorkflowModelPO m : modelByKeyMap.values()) {
            if (m == null || m.getCategoryId() == null) continue;
            categoryIdSet.add(m.getCategoryId());
        }

        // 2.4) 批量查分类（fe_wf_category，按主键 id 查）
        java.util.Map<Long, CategoryPO> categoryByIdMap = new java.util.HashMap<>();
        if (!categoryIdSet.isEmpty() && categoryMapper != null) {
            try {
                List<CategoryPO> categoryList = categoryMapper.selectBatchIds(categoryIdSet);
                if (categoryList != null) {
                    for (CategoryPO c : categoryList) {
                        if (c != null && c.getId() != null) {
                            categoryByIdMap.put(c.getId(), c);
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("【buildPublished】批量查分类失败: count={}, err={}", categoryIdSet.size(), e.getMessage());
            }
        }

        // === Phase 3: 内存组装 DTO（零 SQL） ===
        for (ProcessDefinition def : definitions) {
            ProcessDefinitionDTO dto = convertToDTO(def);

            // 多重兜底反查：deployment.category_ → def.key → def.category
            WorkflowModelPO sameModel = null;
            String deploymentCategory = def.getDeploymentId() == null
                    ? null : deploymentCategoryMap.get(def.getDeploymentId());
            if (deploymentCategory != null && !deploymentCategory.isBlank()) {
                sameModel = modelByKeyMap.get(deploymentCategory);
            }
            if (sameModel == null && def.getKey() != null) {
                sameModel = modelByKeyMap.get(def.getKey());
            }
            if (sameModel == null && def.getCategory() != null && !def.getCategory().isBlank()) {
                sameModel = modelByKeyMap.get(def.getCategory());
            }

            boolean idResolved = sameModel != null;
            boolean isDeleted = sameModel != null
                    && sameModel.getDelFlag() != null && sameModel.getDelFlag() == 1;
            if (idResolved) {
                dto.setId(String.valueOf(sameModel.getId()));
                if (sameModel.getModelKey() != null) {
                    dto.setKey(sameModel.getModelKey());
                }
                if (sameModel.getCategoryId() != null) {
                    dto.setCategory(String.valueOf(sameModel.getCategoryId()));
                }
            }
            dto.setIsDeleted(isDeleted);
            if (isDeleted || !idResolved) {
                continue;
            }
            dto.setStatus(def.isSuspended() ? "suspended" : "published");

            // 20261015-bug-fix：已部署行同样补业务表单字段，否则列表页「创建人」「外部使用」两列
            // 对已部署行恒为空，用户在弹窗里打开「外部使用」后列表里看不到任何变化。
            // createTime 原先取的是 Flowable 部署时间，与草稿行的模型创建时间语义不一致，
            // 这里统一以 fe_wf_model.create_time 为准，缺失时保留部署时间兜底。
            if (sameModel.getCreateTime() != null) {
                dto.setCreateTime(sameModel.getCreateTime());
            }
            dto.setCreateBy(sameModel.getCreateBy());
            dto.setExternalUse(sameModel.getExternalUse());

            // 分类过滤（内存）
            if (categoryId != null) {
                String targetCatId = String.valueOf(categoryId);
                if (!targetCatId.equals(dto.getCategory())) {
                    continue;
                }
            }
            // 20260801-bug-fix：分类名兜底用 model.categoryId（不是 BPMN targetNamespace）
            // 20260804-bug-fix：dto.getCategory() 在反查失败时仍是 http targetNamespace，
            //   会导致 categoryByIdMap 永远查不到。多个兜底源：
            //   1) dto.getCategory()（已被 sameModel.getCategoryId() 覆盖为分类主键）
            //   2) 兜底：sameModel 自身直接取
            //   3) 兜底：def.getKey() 反查 modelByKeyMap（modelKey → categoryId）
            // 20261017-chenweihua：category_id 已是 fe_wf_category.id 主键，因此按主键查分类；
            //   dto.getCategory() 仍是 String（对外契约），进 map 前统一转回 Long。
            Long lookupCatId = parseCategoryId(dto.getCategory());
            if (lookupCatId == null && sameModel != null) {
                lookupCatId = sameModel.getCategoryId();
            }
            if (lookupCatId == null && def.getKey() != null) {
                WorkflowModelPO viaKey = modelByKeyMap.get(def.getKey());
                if (viaKey != null) lookupCatId = viaKey.getCategoryId();
            }
            if (lookupCatId != null) {
                CategoryPO category = categoryByIdMap.get(lookupCatId);
                if (category != null) {
                    dto.setCategoryName(category.getCategoryName());
                } else if (categoryMapper != null) {
                    // 最后一道兜底——直接按主键查一次
                    try {
                        CategoryPO one = categoryMapper.selectById(lookupCatId);
                        if (one != null && one.getCategoryName() != null) {
                            dto.setCategoryName(one.getCategoryName());
                        }
                    } catch (Exception ignore) {
                        // 静默失败，不影响列表展示
                    }
                }
            }
            dto.setSource("flowable");
            out.add(dto);
        }
        return out;
    }

    /**
     * 把对外的 String 形态分类标识解析成 fe_wf_category.id 主键。
     * <p>
     * 20261017-chenweihua：category_id 迁 bigint 之前，这里拿到的是「业务 UUID」或
     * 「BPMN targetNamespace（http 开头）」两种脏值，靠前缀判断一律当 null 处理。
     * 迁到 bigint 后只有主键形态是有效值，非纯数字（含 http:// 开头）直接返回 null，
     * 前缀判断那套已经多余，一并去掉。
     */
    private Long parseCategoryId(String categoryId) {
        if (categoryId == null || categoryId.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(categoryId.trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    /**
     * 20260801-bug-fix：已部署流程定义列表（单源 Flowable）。
     *
     * <p>对比 {@link #listDrafts} 和 {@link #list}：
     * <ul>
     *   <li>本方法只读 Flowable（act_re_procdef + act_re_deployment），
     *       不读 fe_wf_model。用于发起页"可发起流程"下拉、应用中心"已发布"标签。</li>
     *   <li>keyword 在 Flowable SQL 层过滤（processDefinitionNameLike），categoryId 在内存层过滤。</li>
     *   <li>不含权限过滤/收藏过滤/排序/草稿补漏——这些是 list() / listAll() 的职责。</li>
     * </ul>
     */
    public PageResult<ProcessDefinitionDTO> listPublished(String keyword, Long categoryId,
                                                          Integer page, Integer size) {
        ProcessDefinitionQuery query = repositoryService.createProcessDefinitionQuery();
        if (keyword != null && !keyword.isBlank()) {
            query.processDefinitionNameLike("%" + keyword + "%");
        }
        // 20261107-chenweihua：有界扫描，理由与降级行为见 MAX_PROC_DEF_SCAN 注释。
        List<ProcessDefinition> definitions = query.latestVersion().listPage(0, MAX_PROC_DEF_SCAN);
        if (definitions.size() >= MAX_PROC_DEF_SCAN) {
            log.warn("[listPublished] 已部署流程定义达到扫描上限 {} 条，列表可能不完整", MAX_PROC_DEF_SCAN);
        }
        List<ProcessDefinitionDTO> all = buildPublished(definitions, categoryId);
        fillDeptFields(all);
        fillCreatorNames(all);
        long total = all.size();
        if (page == null || size == null || page < 1 || size < 1) {
            int fallbackSize = Math.max((int) total, 1);
            return PageResult.of(all, total, 1, fallbackSize);
        }
        int start = (page - 1) * size;
        int end = Math.min(start + size, all.size());
        List<ProcessDefinitionDTO> paged = start < all.size() ? all.subList(start, end) : new ArrayList<>();
        return PageResult.of(paged, total, page, size);
    }

    /**
     * 分类计数：返回 map(categoryId -> count)。
     * 调用 list(kind=query) 但跳过权限/草稿过滤逻辑后,按 category 分组累加。
     * 用于"发起页分类树"在每个分类节点上展示可发起流程数(含子分类合计由调用方累加)。
     *
     * @param categoryIds   只统计这些分类下的流程(传 null 表示所有分类)
     * @param currentUserId 权限过滤用户
     * @param currentDeptId 权限过滤部门
     * @param isAdmin       是否管理员(管理员跳过权限过滤)
     */
    public Map<String, Long> countByCategory(List<String> categoryIds,
                                              Long currentUserId, Long currentDeptId, boolean isAdmin) {
        PageResult<ProcessDefinitionDTO> page = list(null, null, "query", null, null,
                currentUserId, currentDeptId, isAdmin);
        Map<String, Long> map = new HashMap<>();
        if (page == null || page.getList() == null) return map;
        for (ProcessDefinitionDTO dto : page.getList()) {
            String catId = dto.getCategory();
            if (catId == null || catId.isBlank()) continue;
            if (categoryIds != null && !categoryIds.contains(catId)) continue;
            map.merge(catId, 1L, Long::sum);
        }
        return map;
    }

    /**
     * 检查当前用户对指定流程是否有发起权限（authorityType=1）
     * 逻辑：
     *   1. 查询该流程下 authorityType=1 的所有权限记录（user/dept/post/role 4 类）
     *   2. user 类：user_id == currentUserId
     *   3. dept 类：dept_id == currentDeptId
     *   4. post 类：当前用户所在的岗位匹配
     *   5. role 类：当前用户的角色匹配
     *   6. 没有任何权限记录：默认放行（兼容历史流程）
     */
    private boolean checkStartAuthority(String modelKey, Long currentUserId, Long currentDeptId) {
        try {
            // 先查 user 类
            List<ProcessAuthorityPO> userAuths = processAuthorityMapper
                    .selectUserByFlowIdAndType(modelKey, 1);
            // 然后 dept 类
            List<ProcessAuthorityPO> deptAuths = processAuthorityMapper
                    .selectDeptByFlowIdAndType(modelKey, 1);
            // 然后 post 类
            List<ProcessAuthorityPO> postAuths = processAuthorityMapper
                    .selectPostByFlowIdAndType(modelKey, 1);
            // 然后 role 类
            List<ProcessAuthorityPO> roleAuths = processAuthorityMapper
                    .selectRoleByFlowIdAndType(modelKey, 1);

            int totalAuthCount = (userAuths == null ? 0 : userAuths.size())
                    + (deptAuths == null ? 0 : deptAuths.size())
                    + (postAuths == null ? 0 : postAuths.size())
                    + (roleAuths == null ? 0 : roleAuths.size());

            // 没有配置任何权限：按策略处理（开发时间：2026-09-11）
            // empty-policy=deny → 新产品默认拒绝；allow → 历史兼容放行
            if (totalAuthCount == 0) {
                if ("allow".equalsIgnoreCase(emptyAuthPolicy)) {
                    log.debug("【权限过滤】无权限配置，empty-policy=allow 放行: modelKey={}", modelKey);
                    return true;
                }
                log.warn("【权限过滤】无权限配置，empty-policy={} 拒绝: modelKey={}", emptyAuthPolicy, modelKey);
                return false;
            }

            String uid = String.valueOf(currentUserId);

            // user 类匹配
            if (userAuths != null) {
                for (ProcessAuthorityPO p : userAuths) {
                    if (uid.equals(p.getUserId())) return true;
                }
            }
            // dept 类匹配
            if (deptAuths != null && currentDeptId != null) {
                String did = String.valueOf(currentDeptId);
                for (ProcessAuthorityPO p : deptAuths) {
                    if (did.equals(p.getDeptId())) return true;
                }
            }
            // 开发时间：2026-09-11 作者：chenweihua — 补齐 post/role 权限匹配
            if (postAuths != null && !postAuths.isEmpty()) {
                List<Long> postIds = sysUserMapper.selectPostIdsByUserId(currentUserId);
                if (postIds != null && !postIds.isEmpty()) {
                    Set<String> postIdSet = postIds.stream().map(String::valueOf).collect(Collectors.toSet());
                    for (ProcessAuthorityPO p : postAuths) {
                        if (p.getPostId() != null && postIdSet.contains(p.getPostId())) {
                            return true;
                        }
                    }
                }
            }
            if (roleAuths != null && !roleAuths.isEmpty()) {
                List<Long> roleIds = sysRoleMapper.selectRoleIdsByUserId(currentUserId);
                if (roleIds != null && !roleIds.isEmpty()) {
                    Set<String> roleIdSet = roleIds.stream().map(String::valueOf).collect(Collectors.toSet());
                    for (ProcessAuthorityPO p : roleAuths) {
                        if (p.getRoleId() != null && roleIdSet.contains(p.getRoleId())) {
                            return true;
                        }
                    }
                }
            }
            return false;
        } catch (Exception e) {
            // 异常时拒绝，避免权限校验失败被绕过
            log.warn("【权限过滤-checkStartAuthority】异常，按拒绝处理: modelKey={}, err={}", modelKey, e.getMessage());
            return false;
        }
    }

    public ProcessDefinitionDTO getById(String id) {
        ProcessDefinition definition = repositoryService.getProcessDefinition(id);
        if (definition == null) {
            throw new WorkflowBusinessException("流程定义不存在: " + id);
        }

        ProcessDefinitionDTO dto = convertToDTO(definition);
        long runningCount = processEngine.getRuntimeService()
                .createProcessInstanceQuery()
                .processDefinitionId(id)
                .active()
                .count();
        dto.setInstanceCount((int) runningCount);

        return dto;
    }

    public String getDefinitionXml(String id) {
        try (InputStream xmlStream = repositoryService.getProcessModel(id)) {
            if (xmlStream == null) {
                throw new WorkflowBusinessException("流程定义XML不存在: " + id);
            }
            return new String(xmlStream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.error("获取流程定义XML失败: id={}", id, e);
            throw new WorkflowBusinessException("获取流程定义XML失败: " + e.getMessage(), e);
        }
    }

    public String getDefinitionSvg(String id) {
        try {
            BpmnModel bpmnModel = repositoryService.getBpmnModel(id);
            if (bpmnModel == null) {
                return "";
            }

            InputStream diagramStream = repositoryService.getProcessDiagram(id);
            if (diagramStream != null) {
                try {
                    return new String(diagramStream.readAllBytes(), StandardCharsets.UTF_8);
                } finally {
                    diagramStream.close();
                }
            }

            return "";
        } catch (Exception e) {
            log.error("获取流程定义SVG失败: id={}", id, e);
            return "";
        }
    }

    public ProcessDefinitionDTO getLatestByKey(String key) {
        ProcessDefinition definition = repositoryService.createProcessDefinitionQuery()
                .processDefinitionKey(key)
                .latestVersion()
                .singleResult();

        if (definition == null) {
            throw new WorkflowBusinessException("流程定义不存在: key=" + key);
        }

        return convertToDTO(definition);
    }

    public List<ProcessDefinitionDTO> getVersionsByKey(String key) {
        List<ProcessDefinition> definitions = repositoryService.createProcessDefinitionQuery()
                .processDefinitionKey(key)
                .orderByProcessDefinitionVersion().desc()
                .list();

        return definitions.stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    public void suspend(String id) {
        repositoryService.suspendProcessDefinitionById(id);
    }

    public void activate(String id) {
        repositoryService.activateProcessDefinitionById(id);
    }

    public void delete(String id, boolean cascade) {
        ProcessDefinition definition = repositoryService.getProcessDefinition(id);
        if (definition == null) {
            throw new WorkflowBusinessException("流程定义不存在: " + id);
        }

        String deploymentId = definition.getDeploymentId();

        if (cascade) {
            repositoryService.deleteDeployment(deploymentId, true);
        } else {
            long count = processEngine.getRuntimeService()
                    .createProcessInstanceQuery()
                    .processDefinitionId(id)
                    .active()
                    .count();

            if (count > 0) {
                throw new WorkflowBusinessException("流程定义有运行中的实例: " + count + "个, 无法删除");
            }

            repositoryService.deleteDeployment(deploymentId, false);
        }
    }

    public List<ModelCategoryDTO> getCategoryList() {
        // 开发时间：2026-09-11 — 使用 selectAll（活跃分类），避免 BaseMapper.selectList(null) 无界全表
        List<CategoryPO> categories = categoryMapper.selectAll();
        return categories.stream().map(this::convertToCategoryDTO).toList();
    }

    public List<ProcessDefinitionDTO> getStartedByMe() {
        List<String> definitionKeys = processEngine.getHistoryService()
                .createHistoricProcessInstanceQuery()
                .startedBy(getCurrentUserId())
                .list()
                .stream()
                .map(hpi -> hpi.getProcessDefinitionKey())
                .filter(key -> key != null && !key.isBlank()) // 过滤掉 null 和空值
                .distinct()
                .collect(Collectors.toList());

        List<ProcessDefinitionDTO> result = new ArrayList<>();
        for (String defKey : definitionKeys) {
            try {
                ProcessDefinitionDTO dto = getLatestByKey(defKey);
                result.add(dto);
            } catch (Exception e) {
                log.warn("获取流程定义失败: key={}", defKey, e);
            }
        }

        return result;
    }

    private String getCurrentUserId() {
        try {
            org.springframework.security.core.Authentication authentication =
                    org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
            if (authentication != null && authentication.isAuthenticated()) {
                return authentication.getName();
            }
            return "admin";
        } catch (Exception e) {
            return "admin";
        }
    }

    private List<ProcessDefinitionVO> convertDtoToVoList(List<ProcessDefinitionDTO> dtoList) {
        if (dtoList == null || dtoList.isEmpty()) {
            return new ArrayList<>();
        }
        return dtoList.stream().map(this::convertDtoToVo).collect(Collectors.toList());
    }

    private ProcessDefinitionVO convertDtoToVo(ProcessDefinitionDTO dto) {
        if (dto == null) {
            return null;
        }
        ProcessDefinitionVO vo = new ProcessDefinitionVO();
        vo.setProcId(dto.getId());
        vo.setProcKey(dto.getKey());
        vo.setProcName(dto.getName());
        vo.setDescription(dto.getDescription());
        vo.setVersion(dto.getVersion());
        if (dto.getCategory() != null) {
            try {
                vo.setCateid(Long.parseLong(dto.getCategory()));
            } catch (NumberFormatException ignored) {
            }
        }
        vo.setCategory(dto.getCategoryName());
        vo.setCreateTime(dto.getCreateTime());
        return vo;
    }

    private ProcessDefinitionDTO convertToDTO(ProcessDefinition definition) {
        if (definition == null) {
            return null;
        }

        ProcessDefinitionDTO dto = new ProcessDefinitionDTO();
        // 不直接用 definition.getId()（Flowable versioned id，如 "model_xxx:2:2506"）。
        // 前端发起流程时需要 fe_wf_model.id，Flowable id 无法使用。
        // id 的正确赋值由调用方在 convertToDTO 之后完成（见 list() 里对 "加入候选(Flowable部署)" 的处理）。
        dto.setId(null);
        dto.setKey(definition.getKey());
        dto.setName(definition.getName());
        dto.setVersion(definition.getVersion());
        dto.setDescription(definition.getDescription());
        dto.setCategory(definition.getCategory());
        dto.setDeploymentId(definition.getDeploymentId());
        dto.setSuspended(definition.isSuspended());
        dto.setResourceName(definition.getResourceName());
        dto.setDiagramResourceName(definition.getDiagramResourceName());

        Deployment deployment = repositoryService.createDeploymentQuery()
                .deploymentId(definition.getDeploymentId())
                .singleResult();
        if (deployment != null && deployment.getDeploymentTime() != null) {
            dto.setCreateTime(LocalDateTime.ofInstant(deployment.getDeploymentTime().toInstant(),
                    java.time.ZoneId.systemDefault()));
        }

        if (definition.getCategory() != null) {
            try {
                Long categoryId = Long.parseLong(definition.getCategory());
                CategoryPO category = categoryMapper.selectById(categoryId);
                if (category != null) {
                    dto.setCategoryName(category.getCategoryName());
                }
            } catch (NumberFormatException ignored) {
            }
        }

        return dto;
    }

    private ModelCategoryDTO convertToCategoryDTO(CategoryPO po) {
        if (po == null) {
            return null;
        }
        ModelCategoryDTO dto = new ModelCategoryDTO();
        dto.setId(po.getId());
        dto.setName(po.getCategoryName());
        dto.setCode(po.getCategoryCode());
        dto.setParentId(po.getParentId());
        dto.setSort(po.getSort());
        dto.setStatus(po.getStatus());
        return dto;
    }

    /**
     * 20261015-bug-fix：批量把 {@code createBy} 解析成创建人名称。
     * <p>
     * 背景：{@link ProcessDefinitionDTO} 此前根本没有 {@code creatorName} 字段，
     * 而列表页「创建人」列就是读它 —— 导致该列对草稿行和已部署行<b>恒为空</b>。
     * <p>
     * {@code fe_wf_model.create_by} 存在两种形态：SaToken 风格 {@code "sys_user:1"}
     * 与早期写法 {@code "1"}，这里统一剥前缀后按 {@code sys_user.user_id} 批量查一次，
     * 避免 N+1 查询。查不到时回退显示原始 ID，异常静默兜底，绝不影响列表返回。
     *
     * @param dtos 待填充的流程定义列表
     */
    private void fillCreatorNames(List<ProcessDefinitionDTO> dtos) {
        if (dtos == null || dtos.isEmpty() || sysUserMapper == null) return;
        try {
            // 1) 收集并归一化 createBy
            Map<String, String> normalizedToRaw = new LinkedHashMap<>();
            for (ProcessDefinitionDTO d : dtos) {
                if (d == null || d.getCreateBy() == null || d.getCreateBy().isBlank()) continue;
                String raw = d.getCreateBy().trim();
                String normalized = raw;
                int colonIdx = normalized.indexOf(':');
                if (colonIdx >= 0 && colonIdx < normalized.length() - 1) {
                    normalized = normalized.substring(colonIdx + 1);
                }
                normalized = normalized.trim();
                // 只收数字型 ID 进批量查询：mapper 端用 CAST(#{id} AS bigint)，
                // 历史数据里的 create_by='system' 这类非数字值若混入会让整批查询报类型错误。
                if (!normalized.isEmpty() && normalized.chars().allMatch(Character::isDigit)) {
                    normalizedToRaw.putIfAbsent(normalized, raw);
                }
            }
            if (normalizedToRaw.isEmpty()) return;

            // 2) 一次批量查 sys_user
            Map<String, String> idToName = new HashMap<>();
            List<org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO> users =
                    sysUserMapper.selectByUserIds(new java.util.ArrayList<>(normalizedToRaw.keySet()));
            if (users != null) {
                for (org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO u : users) {
                    if (u == null || u.getUserId() == null) continue;
                    String name = u.getNickName() != null && !u.getNickName().isBlank()
                            ? u.getNickName() : u.getUserName();
                    if (name != null && !name.isBlank()) {
                        idToName.put(String.valueOf(u.getUserId()), name);
                    }
                }
            }

            // 3) 写回 creatorName，查不到时回退显示原始 createBy
            for (ProcessDefinitionDTO d : dtos) {
                if (d == null || d.getCreateBy() == null || d.getCreateBy().isBlank()) continue;
                String raw = d.getCreateBy().trim();
                String normalized = raw;
                int colonIdx = normalized.indexOf(':');
                if (colonIdx >= 0 && colonIdx < normalized.length() - 1) {
                    normalized = normalized.substring(colonIdx + 1);
                }
                String name = idToName.get(normalized.trim());
                d.setCreatorName(name != null ? name : raw);
            }
        } catch (Exception e) {
            log.warn("【列表-创建人兜底】批量查 sys_user 失败: err={}", e.getMessage());
        }
    }

    /**
     * 给 list 结果统一补齐 deptId / deptName 字段。
     * @description
     *  - 一次 batch 把所有 dto 对应的 fe_wf_model.dept 拉出来
     *  - 一次 batch 把所有涉及的 sys_dept.dept_name 拉出来
     *  - 按逗号分隔的 deptId 列表解析为部门名（顺序保持）
     *  - 全程失败/空值都静默兜底，不影响 list 返回
     */
    private void fillDeptFields(List<ProcessDefinitionDTO> dtos) {
        if (dtos == null || dtos.isEmpty()) return;
        try {
            // 1) 收集需要反查 model 的 id 集合
            java.util.Set<Long> modelIds = new java.util.HashSet<>();
            for (ProcessDefinitionDTO d : dtos) {
                if (d == null || d.getId() == null || d.getId().isBlank()) continue;
                try {
                    modelIds.add(Long.parseLong(d.getId()));
                } catch (NumberFormatException ignored) {
                    // id 不是数字（如 Flowable 历史版本 id），跳过
                }
            }
            if (modelIds.isEmpty()) return;

            // 2) 一次性反查 fe_wf_model（用 BaseMapper.selectBatchIds 一次 SQL 拿全）
            java.util.Map<Long, WorkflowModelPO> modelMap = new java.util.HashMap<>();
            if (!modelIds.isEmpty()) {
                try {
                    List<WorkflowModelPO> found = workflowModelMapper.selectBatchIds(modelIds);
                    if (found != null) {
                        for (WorkflowModelPO po : found) {
                            if (po != null && po.getId() != null) {
                                modelMap.put(po.getId(), po);
                            }
                        }
                    }
                } catch (Exception e) {
                    log.warn("【fillDeptFields】批量查 fe_wf_model 失败: count={}, err={}",
                            modelIds.size(), e.getMessage());
                }
            }

            // 3) 收集所有涉及的 deptId
            java.util.Set<Long> deptIdSet = new java.util.HashSet<>();
            java.util.Map<String, String> rawDeptIds = new java.util.HashMap<>(); // dtoId 字符串 -> 原始逗号串
            for (ProcessDefinitionDTO d : dtos) {
                if (d == null || d.getId() == null) continue;
                Long mid;
                try {
                    mid = Long.parseLong(d.getId());
                } catch (NumberFormatException e) {
                    continue;
                }
                WorkflowModelPO po = modelMap.get(mid);
                if (po == null) continue;
                String deptRaw = po.getDept();
                if (deptRaw == null || deptRaw.isBlank()) continue;
                rawDeptIds.put(d.getId(), deptRaw);
                for (String s : deptRaw.split(",")) {
                    if (s == null) continue;
                    String t = s.trim();
                    if (t.isEmpty()) continue;
                    try {
                        deptIdSet.add(Long.parseLong(t));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }

            // 4) 一次性反查 sys_dept
            java.util.Map<Long, String> deptNameMap = new java.util.HashMap<>();
            if (!deptIdSet.isEmpty() && sysDeptMapper != null) {
                try {
                    java.util.List<org.flowengine.workflow.infrastructure.sys.persistence.SysDeptPO> depts =
                            sysDeptMapper.selectByDeptIds(new java.util.ArrayList<>(deptIdSet));
                    if (depts != null) {
                        for (org.flowengine.workflow.infrastructure.sys.persistence.SysDeptPO d : depts) {
                            if (d != null && d.getDeptId() != null && d.getDeptName() != null) {
                                deptNameMap.put(d.getDeptId(), d.getDeptName());
                            }
                        }
                    }
                } catch (Exception e) {
                    log.warn("【发起页-部门名兜底】批量查 sys_dept 失败: ids={}, err={}",
                            deptIdSet.size(), e.getMessage());
                }
            }

            // 5) 写回 dto
            for (ProcessDefinitionDTO d : dtos) {
                if (d == null || d.getId() == null) continue;
                String raw = rawDeptIds.get(d.getId());
                if (raw == null) {
                    d.setDeptId("");
                    d.setDeptName("");
                    continue;
                }
                d.setDeptId(raw);
                StringBuilder names = new StringBuilder();
                for (String s : raw.split(",")) {
                    if (s == null) continue;
                    String t = s.trim();
                    if (t.isEmpty()) continue;
                    try {
                        Long did = Long.parseLong(t);
                        String name = deptNameMap.get(did);
                        if (name == null || name.isEmpty()) {
                            // 查不到：保留 id，便于前端显示
                            name = t;
                        }
                        if (names.length() > 0) names.append(", ");
                        names.append(name);
                    } catch (NumberFormatException ignored) {
                        if (names.length() > 0) names.append(", ");
                        names.append(t);
                    }
                }
                d.setDeptName(names.toString());
            }
        } catch (Exception e) {
            log.warn("【发起页-部门名兜底】fillDeptFields 整体失败: err={}", e.getMessage());
        }
    }

    /**
     * 根据 Flowable 流程定义反查 fe_wf_model.id（字符串形式）。
     * 与 list() 里"加入候选(Flowable部署)"逻辑一致，用于构建 updateTime 映射。
     */
    private String resolveModelId(ProcessDefinition def) {
        String deploymentId = def.getDeploymentId();
        if (deploymentId != null && !deploymentId.isBlank()) {
            String deploymentCategory = flowableEngineService.getDeploymentCategory(deploymentId);
            if (deploymentCategory != null && !deploymentCategory.isBlank()
                    && !deploymentCategory.startsWith("http")) {
                WorkflowModelPO po = workflowModelMapper.selectByModelKey(deploymentCategory);
                if (po != null) return String.valueOf(po.getId());
            }
        }
        if (def.getKey() != null) {
            WorkflowModelPO po = workflowModelMapper.selectByModelKey(def.getKey());
            if (po != null) return String.valueOf(po.getId());
        }
        return null;
    }
}
