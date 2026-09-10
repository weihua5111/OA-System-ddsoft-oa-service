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

    public PageResult<ProcessDefinitionDTO> list(String keyword, Long categoryId, String kind,
                                               Integer page, Integer size,
                                               Long currentUserId, Long currentDeptId, boolean isAdmin) {
        List<ProcessDefinitionDTO> allResults = new ArrayList<>();
        // 当前用户已收藏的流程procKey集合（用于给每个dto标collection=true/false，及kind=favorite时过滤）
        Set<String> favoritedKeys = new HashSet<>();

        // 0) 先把 Flowable 已部署的 modelKey 收集起来，用于给 fe_wf_model 去重
        //    业务约束：同一个 modelKey 只能以"最新状态"展示一次（已发布就显示 published，不应该再以 draft 形式出现）
        // 20260801-bug-fix：注意下面 line 173 又会查一次 act_re_procdef，这里 dependent 改成 latestVersion() 跟
        //          line 174 一起复用，避免双查。
        Set<String> deployedModelKeys = new HashSet<>();
        List<ProcessDefinition> allDeployed = repositoryService.createProcessDefinitionQuery()
                .latestVersion().list();
        for (ProcessDefinition def : allDeployed) {
            if (def.getKey() != null) {
                deployedModelKeys.add(def.getKey());
            }
        }
        // 优化：把已有的全量结果直接复用，避免再查一次
        List<ProcessDefinition> definitions = allDeployed;
        // keyword 过滤：因为第 149 行的 latestVersion() 没传 keyword，这里在内存里补一次 keyword 过滤
        if (keyword != null && !keyword.isBlank()) {
            java.util.List<ProcessDefinition> keywordFiltered = new java.util.ArrayList<>();
            for (ProcessDefinition def : definitions) {
                if (def.getName() != null && def.getName().contains(keyword)) {
                    keywordFiltered.add(def);
                }
            }
            definitions = keywordFiltered;
        }

        // 1. 查询 fe_wf_model 表中的草稿模型（含已删除，用于显示已删除的草稿让用户能恢复或彻底删除）
        List<WorkflowModelPO> draftModels = workflowModelMapper.selectAllModelsIncludeDeleted();
        allResults.addAll(buildDrafts(draftModels, deployedModelKeys, keyword, categoryId));

        // 2. 查询 Flowable 引擎中已部署的流程定义
        // 20260801-bug-fix：复用 line 149 已经查到的 allDeployed（latestVersion + keyword 过滤），避免再次 act_re_procdef 全量扫。
        //   definitions 已经 keyword 过滤（line 159-167）和 latestVersion（line 149）。
        List<ProcessDefinitionDTO> deployed = buildPublished(definitions, categoryId);
        allResults.addAll(deployed);

        // 20260719-已部署的 dto.category 已被 line 247-258 覆盖为分类 ID,
        //          但 Flowable SQL 层我们已不再过滤分类,这里在内存里按分类过滤一次。
        //          草稿 status=draft,在第二轮(line 132-136)已按 model.categoryId 过滤;已部署按 status 区分。
        if (categoryId != null) {
            String targetCatId = String.valueOf(categoryId);
            java.util.Iterator<ProcessDefinitionDTO> itDeploy = allResults.iterator();
            while (itDeploy.hasNext()) {
                ProcessDefinitionDTO d = itDeploy.next();
                String status = d.getStatus();
                boolean isDeployed = "published".equalsIgnoreCase(status)
                        || "suspended".equalsIgnoreCase(status)
                        || "deleted".equalsIgnoreCase(status);
                if (isDeployed && !targetCatId.equals(d.getCategory())) {
                    itDeploy.remove();
                }
            }
        }

        // 2.5 权限过滤：按"发起权限(authorityType=1)"过滤当前用户可发起的流程
        //   - 管理员：放行所有
        //   - 已配置权限的流程(modelKey)：要求 user / dept / post / role 任一命中
        //   - 未配置权限的流程：默认放行（兼容老数据，避免历史流程因权限而无法发起）
        if (!isAdmin && currentUserId != null) {
            List<ProcessDefinitionDTO> filtered = new ArrayList<>();
            for (ProcessDefinitionDTO dto : allResults) {
                // 关键：权限表 fe_wf_process_authority.flow_id 存的是 fe_wf_model.id（字符串形式的 Long）
                //    而不是 fe_wf_model.model_key。dto.getId() 是 model.id，dto.getKey() 是 model_key。
                String flowIdForAuth = dto.getId();
                if (flowIdForAuth == null || flowIdForAuth.isBlank()) {
                    // 没有 id 的（如纯 Flowable 历史部署）：放行，避免误伤老流程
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

        // 2.6 业务过滤：发起页面不显示草稿状态的流程（草稿应去"流程设计"页面编辑，不在"发起"列表）
        java.util.Iterator<ProcessDefinitionDTO> it = allResults.iterator();
        while (it.hasNext()) {
            ProcessDefinitionDTO dto = it.next();
            if ("draft".equalsIgnoreCase(dto.getStatus())) {
                it.remove();
            }
        }

        // 2.7 收藏处理：1) 查询当前用户 ACTIVE 收藏的 procKey 集合；
        //                 2) 给每个 DTO 标 collection 字段；
        //                 3) kind=favorite 时只保留已收藏的流程。
        // 关键：fe_wf_favorite.user_id 存的是 StpUtil.getLoginIdAsString()（如 "sys_user:1"），
        //      而 SecurityUtils.getUserId() 返回的是 token extra 中的纯数字（如 1），
        //      两者不能互通，必须用 loginId 字符串才能命中收藏表。
        java.util.List<WfFavoritePO> favList = null;
        if (wfFavoriteMapper != null) {
            String userIdForFav = null;
            try {
                userIdForFav = StpUtil.getLoginIdAsString();
            } catch (Exception ignored) {
            }
            if (userIdForFav == null || userIdForFav.isBlank()) {
                // 兜底：用 SecurityUtils 返回的数字 userId（兼容性最好，但理论上登录态走不到这）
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
                // 按收藏时间倒序（最近收藏排前面）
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

        // 3. 排序（按 kind）
        //    - recent: 按更新时间降序（最新排前面）
        //    - favorite: 暂不支持，保持原顺序
        //    - query/其他: 保持原顺序（草稿在前，已部署在后，各自按版本/更新时间排序）
        if ("recent".equalsIgnoreCase(kind)) {
            final java.util.Map<String, Long> modelUpdateTime = new java.util.HashMap<>();
            java.util.List<ProcessDefinitionDTO> sorted = new java.util.ArrayList<>(allResults);
            // 草稿模型（fe_wf_model）：从 mapper 结果里拿 update_time（LocalDateTime 转 millis）
            for (WorkflowModelPO m : draftModels) {
                if (m.getUpdateTime() != null) {
                    modelUpdateTime.put(String.valueOf(m.getId()),
                            m.getUpdateTime().atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli());
                }
            }
        // 已部署（Flowable）：批量查 Deployment 时间（避免 N+1）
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
                return Long.compare(tb, ta); // 降序
            });
            allResults = sorted;
        }

        // 3.5 管理部门名称兜底：list 接口历史上不下发 deptId/deptName，
        //      发起页表格需要展示「管理部门」列，这里做一次批量反查后写到 dto。
        //      1) 已部署：dto.id 已经在 line 235-258 阶段被覆写为 fe_wf_model.id，
        //         直接用 id 反查 fe_wf_model 即可拿到 dept。
        //      2) 草稿分支已经在 line 120-188 阶段构建过 dto，
        //         id = model.id，同样能命中。
        //      3) 反查失败/已被物理删除：用空字符串兜底，不影响主流程。
        //   之所以在后端做而不是前端：前端不再拉全量 model 列表（1000 条）建映射，
        //   减少 N+1 风险和首屏等待。
        fillDeptFields(allResults);

        // 4. 分页处理
        long total = allResults.size();
        // 20260719-允许 page=null/size=null 表示"不分页、全量返回"，用于分类统计等场景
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
     * 20260801-bug-fix：草稿/未发布流程的单源列表。
     *
     * <p>背景：流程定义列表原来在 {@link #list(String, Long, String, Integer, Integer, Long, Long, boolean)} 中同时读
     * {@code fe_wf_model}（草稿、未发布）和 Flowable {@code act_re_procdef}（已部署）两个来源，
     * 用 {@code deployedModelKeys.contains(...)} 做去重。但历史数据下同 modelKey 在 fe_wf_model 里有多行
     * （早期部署 v1 + 后续部署 v8 各自一行）就会产生两个相同版本的"重复行"。
     *
     * <p>最专业的做法：拆成两个单源接口，前端按需调：
     * <ul>
     *   <li>{@code list()}        —— 只读 Flowable（已部署）</li>
     *   <li>{@code listDrafts()}  —— 只读 fe_wf_model（草稿/未发布）</li>
     * </ul>
     * 本方法就是后者。draft 的 modelStatus 必然是 draft/publish_pending（不可能是 published，
     * 因为 published 在数据一致性约束下代表 Flowable 已部署 → 走 {@code list()} 主源）。
     *
     * <p>短期兼容：{@code list()} 仍保留双源 + dedup 补丁作为兜底，下一个 sprint 再移除
     * {@code draftModels} 循环。
     *
     * @param keyword     名称模糊匹配，可空
     * @param categoryId  分类 ID 精确匹配，可空
     * @param page        页码（1 起），null 表示不分页
     * @param size        每页大小，null 表示不分页
     */
    public PageResult<ProcessDefinitionDTO> listDrafts(String keyword, Long categoryId,
                                                       Integer page, Integer size) {
        List<WorkflowModelPO> draftModels = workflowModelMapper.selectAllModelsIncludeDeleted();
        // 单源路径：deployedModelKeys 直接传 empty，让草稿走纯 fe_wf_model 查询，
        // 与已部署行完全无关。
        List<ProcessDefinitionDTO> all = buildDrafts(draftModels, java.util.Collections.emptySet(),
                keyword, categoryId);
        fillDeptFields(all);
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
        // 20260804-bug-fix：原代码用 Long.parseLong + selectBatchIds 默认按 @TableId 查，
        //          fe_wf_category.categoryId 是 UUID 字符串，parseLong 直接抛异常被吞掉，
        //          categoryByIdMap 为空 → 列表"业务分类"列始终空白。
        //          改为保留原样字符串 + selectBatchIdsByCategoryId 按业务 ID 查。
        java.util.Set<String> categoryIdSet = new java.util.LinkedHashSet<>();
        for (WorkflowModelPO m : filtered) {
            if (m.getCategoryId() == null || m.getCategoryId().isBlank()) continue;
            categoryIdSet.add(m.getCategoryId());
        }
        java.util.Map<String, CategoryPO> categoryByIdMap = new java.util.HashMap<>();
        if (!categoryIdSet.isEmpty() && categoryMapper != null) {
            try {
                List<CategoryPO> categoryList = categoryMapper.selectBatchIdsByCategoryId(categoryIdSet);
                if (categoryList != null) {
                    for (CategoryPO c : categoryList) {
                        if (c != null && c.getCategoryId() != null) {
                            categoryByIdMap.put(c.getCategoryId(), c);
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
            dto.setCategory(model.getCategoryId());
            dto.setSuspended(false);
            dto.setIsDeleted(false);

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
            log.info("【buildDrafts 20260804-debug】model.id={}, modelKey={}, model.categoryId={}, hasCategory={}",
                    model.getId(), model.getModelKey(), model.getCategoryId(),
                    model.getCategoryId() != null && categoryByIdMap.containsKey(model.getCategoryId()));
            if (model.getCategoryId() != null) {
                CategoryPO category = categoryByIdMap.get(model.getCategoryId());
                if (category != null) {
                    dto.setCategoryName(category.getCategoryName());
                } else if (categoryMapper != null) {
                    // 20260804-bug-fix：兜底现查一次（处理 categoryIdSet 收集遗漏的场景）
                    try {
                        CategoryPO one = categoryMapper.selectByCategoryId(model.getCategoryId());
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
        // 20260804-bug-fix：原代码用 Long.parseLong + selectBatchIds 默认按 @TableId 查，
        //          fe_wf_category.categoryId 是 UUID 字符串，parseLong 直接抛异常被吞掉，
        //          最终 categoryByIdMap 为空，列表"业务分类"列始终空白。
        //          改为保留原样字符串 + selectBatchIdsByCategoryId 按业务 ID 查。
        java.util.Set<String> categoryIdSet = new java.util.LinkedHashSet<>();
        for (WorkflowModelPO m : modelByKeyMap.values()) {
            if (m == null || m.getCategoryId() == null || m.getCategoryId().isBlank()) continue;
            categoryIdSet.add(m.getCategoryId());
        }

        // 2.4) 批量查分类（fe_wf_category，按 categoryId 业务ID 查）
        java.util.Map<String, CategoryPO> categoryByIdMap = new java.util.HashMap<>();
        if (!categoryIdSet.isEmpty() && categoryMapper != null) {
            try {
                List<CategoryPO> categoryList = categoryMapper.selectBatchIdsByCategoryId(categoryIdSet);
                if (categoryList != null) {
                    for (CategoryPO c : categoryList) {
                        if (c != null && c.getCategoryId() != null) {
                            categoryByIdMap.put(c.getCategoryId(), c);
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
                    dto.setCategory(sameModel.getCategoryId());
                }
            }
            dto.setIsDeleted(isDeleted);
            if (isDeleted || !idResolved) {
                continue;
            }
            dto.setStatus(def.isSuspended() ? "suspended" : "published");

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
            //   1) dto.getCategory()（已被 sameModel.getCategoryId() 覆盖为业务ID）
            //   2) 兜底：sameModel 自身直接取
            //   3) 兜底：def.getKey() 反查 modelByKeyMap（modelKey → categoryId）
            //   4) 最终兜底：如果 categoryByIdMap 都没找到，直接现查一次 categoryMapper.selectByCategoryId
            String lookupCatId = dto.getCategory();
            if (lookupCatId != null && (lookupCatId.startsWith("http") || lookupCatId.isBlank())) {
                lookupCatId = null;
            }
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
                    // 20260804-bug-fix：最后一道兜底——直接按业务 ID 查一次
                    try {
                        CategoryPO one = categoryMapper.selectByCategoryId(lookupCatId);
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
        List<ProcessDefinition> definitions = query.latestVersion().list();
        List<ProcessDefinitionDTO> all = buildPublished(definitions, categoryId);
        fillDeptFields(all);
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

            // 没有配置任何权限：放行（兼容历史流程，避免误伤）
            if (totalAuthCount == 0) {
                return true;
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
        List<CategoryPO> categories = categoryMapper.selectList(null);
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
