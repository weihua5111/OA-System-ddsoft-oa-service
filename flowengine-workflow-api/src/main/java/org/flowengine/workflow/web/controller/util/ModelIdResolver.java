package org.flowengine.workflow.web.controller.util;

import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowModelMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO;
import org.flowable.engine.RepositoryService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j

/**
 * 通用 modelId 解析器 —— 把前端传来的 id 解析为 fe_wf_model.id（Long）。
 *
 * <h3>主路径（99% 场景）</h3>
 * 前端 list() 接口返回的 row.id 是 fe_wf_model.id 的字符串形式（如 "2065119089227857921"），
 * 通过 axios 拦截器（safeBigIntToString）保证 String 类型。controller 走"纯数字"分支，
 * parseLong 后 selectById 查 fe_wf_model 即得。
 *
 * <h3>兜底路径（防御性，1% 场景）</h3>
 * 为了防止 list() 回归 bug、前端某个页面漏掉 String 转换、或者老接口被别处调用，
 * 这里额外兼容：
 * <ul>
 *   <li>Flowable processDefinitionId（如 "modelKey:1:2506"）→ 查 procdef 拿 deploymentId → deployment.category_ → modelKey → modelId</li>
 *   <li>Flowable deploymentId（如 "7503"）→ deployment.category_ → modelKey → modelId</li>
 *   <li>fe_wf_model.model_key（如 "model_b4bb6668639b4805"）→ 直接查 fe_wf_model（含已删除，用于删除兜底解析）</li>
 *   <li>漂移后的 Number（如 "2065119089227858000"）→ 命中"纯数字"分支但 selectById 找不到，会降级为 null 让 controller 报"无法解析"</li>
 * </ul>
 *
 * <h3>不要新增更多兼容分支</h3>
 * 后端不应该承担"前端传任何奇怪 id 都能解析"的责任。遇到未知形态请先排查
 * 前端为什么没发标准 modelId 字符串，再决定是否扩展本解析器。
 *
 * 用法：在 controller 里 @Autowired ModelIdResolver，直接调 resolve(modelId)。
 */
@Component
public class ModelIdResolver {

    private final FlowableEngineService flowableEngineService;
    private final WorkflowModelMapper workflowModelMapper;
    private final RepositoryService repositoryService;

    public ModelIdResolver(FlowableEngineService flowableEngineService,
                           WorkflowModelMapper workflowModelMapper,
                           RepositoryService repositoryService) {
        this.flowableEngineService = flowableEngineService;
        this.workflowModelMapper = workflowModelMapper;
        this.repositoryService = repositoryService;
    }

    /**
     * 解析输入为 fe_wf_model.id（Long）。
     * @return 解析出来的 modelId，解析不出返回 null
     */
    public Long resolve(String input) {
        if (input == null || input.isBlank()) {
            return null;
        }
        String s = input.trim();
        log.info("[ModelIdResolver] input='{}'", s);

        // 1) 纯数字 → 可能是 fe_wf_model.id（Long），也可能是漂移后的 Number。
        //    这两种情况在 Java 端无法区分，所以对纯数字都返回 parseLong 结果。
        //    注意：如果前端传的是漂移后的 Number（如 2065119089227858000），后端会拿到错误的 id，
        //    需要用户在 SQL 端修复（已部署的 model 不能漂移，因为已发布的 model 在 fe_wf_model 中保留 id）。
        if (s.matches("^[0-9]+$")) {
            try {
                Long directId = Long.parseLong(s);
                // 校验：真的存在这个 modelId 才返回（避免漂移 Number 直接通过）
                WorkflowModelPO model = workflowModelMapper.selectById(directId);
                if (model != null) {
                    return directId;
                }
                // 尝试把数字当 deploymentId 反查（含已删除，用于删除操作兜底）
                String deploymentCategory = flowableEngineService.getDeploymentCategory(s);
                if (deploymentCategory != null && !deploymentCategory.isBlank()
                        && !deploymentCategory.startsWith("http")) {
                    WorkflowModelPO sameModel = workflowModelMapper.selectByModelKeyIncludeDeleted(deploymentCategory);
                    if (sameModel != null) {
                        return sameModel.getId();
                    }
                }
                // 实在找不到，返回 null（让 controller 报错，不抛错到外面）
                return null;
            } catch (NumberFormatException ignored) {
                return null;
            }
        }

        // 2) Flowable processDefinitionId 格式 "modelKey:version:xxx" → 先查 procdef 拿 deploymentId
        String deploymentId = s;
        if (s.contains(":")) {
            String[] parts = s.split(":");
            String modelKey = parts[0];
            try {
                org.flowable.engine.repository.ProcessDefinition def = repositoryService
                        .createProcessDefinitionQuery()
                        .processDefinitionId(s)
                        .singleResult();
                if (def != null) {
                    deploymentId = def.getDeploymentId();
                    log.info("[ModelIdResolver] 通过 Flowable procdefId='{}' 查到 deploymentId='{}'", s, deploymentId);
                } else {
                    log.info("[ModelIdResolver] Flowable 中 procdefId='{}' 不存在，尝试直接用 modelKey='{}' 查", s, modelKey);
                    WorkflowModelPO byKey = workflowModelMapper.selectByModelKeyIncludeDeleted(modelKey);
                    log.info("[ModelIdResolver] selectByModelKeyIncludeDeleted('{}') 结果={}", modelKey, byKey);
                    if (byKey != null) {
                        log.info("[ModelIdResolver] 命中！返回 modelId={}", byKey.getId());
                        return byKey.getId();
                    }
                }
            } catch (Exception e) {
                log.info("[ModelIdResolver] Flowable 查询 procdefId='{}' 异常 '{}'，尝试直接用 modelKey='{}' 查", s, e.getMessage(), modelKey);
                WorkflowModelPO byKey = workflowModelMapper.selectByModelKeyIncludeDeleted(modelKey);
                log.info("[ModelIdResolver] selectByModelKeyIncludeDeleted('{}') 结果={}", modelKey, byKey);
                if (byKey != null) {
                    log.info("[ModelIdResolver] 命中！返回 modelId={}", byKey.getId());
                    return byKey.getId();
                }
            }
        }

        // 3) 通过 deploymentId 查 deployment.category_（= fe_wf_model.model_key，含已删除，用于删除操作兜底）
        String deploymentCategory = flowableEngineService.getDeploymentCategory(deploymentId);
        if (deploymentCategory != null && !deploymentCategory.isBlank()
                && !deploymentCategory.startsWith("http")) {
            WorkflowModelPO sameModel = workflowModelMapper.selectByModelKeyIncludeDeleted(deploymentCategory);
            if (sameModel != null) {
                return sameModel.getId();
            }
        }

        // 4) 兜底：可能传进来的是 modelKey（直接拿 modelKey 查 fe_wf_model，含已删除）
        WorkflowModelPO directModel = workflowModelMapper.selectByModelKeyIncludeDeleted(s);
        if (directModel != null) {
            return directModel.getId();
        }

        return null;
    }
}