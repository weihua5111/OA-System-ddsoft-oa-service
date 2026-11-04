package org.flowengine.avue.application;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.avue.application.dto.AvueBindingVO;
import org.flowengine.avue.domain.model.entity.FeAvueBinding;
import org.flowengine.avue.domain.repository.FeAvueBindingRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 20261003-chenweihua：Avue 表格 ↔ 数据来源 的绑定读写
 * <p>
 * 每次数据请求都要先解析"这张表的数据从哪来"，所以解析结果按 configId 缓存，
 * 保存绑定时定向失效——避免每页查询都多一次绑定表查询。
 * 缓存值用 Optional 包装：Caffeine 不接受 null，而"未绑定"是合法且高频的结果。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AvueBindingService {

    private static final String NOT_DELETED = "0";
    private static final int MAX_INSTANCE_COLUMNS = 20;
    private static final Set<String> BIND_TYPES = Set.of("none", "form", "flow_step");
    private static final Set<String> BEHAVIORS = Set.of("crud", "freeflow", "process");

    private final FeAvueBindingRepository bindingRepository;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    private final Cache<String, Optional<FeAvueBinding>> bindingCache = Caffeine.newBuilder()
            .expireAfterWrite(30, TimeUnit.MINUTES)
            .maximumSize(5_000)
            .build();

    /**
     * 取绑定（缓存优先），未绑定返回 null
     */
    public FeAvueBinding resolve(String configId) {
        Optional<FeAvueBinding> cached = bindingCache.getIfPresent(configId);
        if (cached != null) {
            return cached.orElse(null);
        }
        FeAvueBinding binding = bindingRepository.selectByConfigId(configId);
        if (binding != null) {
            normalizeFlowStep(binding);
        }
        bindingCache.put(configId, Optional.ofNullable(binding));
        return binding;
    }

    public AvueBindingVO get(String configId) {
        FeAvueBinding binding = resolve(configId);
        return binding == null ? null : toVO(binding);
    }

    /**
     * 旧系统遗留跳转用：按 formId 反查表格配置
     */
    public String findConfigIdByFormId(String formId) {
        FeAvueBinding binding = bindingRepository.selectByFormId(formId);
        return binding == null ? null : binding.getConfigId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void save(AvueBindingVO vo) {
        validate(vo);
        FeAvueBinding existing = bindingRepository.selectByConfigId(vo.getConfigId());
        String userId = LoginHelper.getUserIdStr();
        LocalDateTime now = LocalDateTime.now();
        if (existing == null) {
            FeAvueBinding entity = new FeAvueBinding()
                    .setConfigId(vo.getConfigId())
                    .setCreateBy(userId)
                    .setCreateTime(now)
                    .setDelFlag(NOT_DELETED);
            applyVO(entity, vo);
            bindingRepository.insert(entity);
        } else {
            applyVO(existing, vo);
            existing.setUpdateBy(userId).setUpdateTime(now);
            bindingRepository.updateById(existing);
        }
        bindingCache.invalidate(vo.getConfigId());
    }

    /**
     * 绑定配置的合法性：来源必须真实存在，行为与来源组合必须自洽
     */
    private void validate(AvueBindingVO vo) {
        if (StringUtils.isBlank(vo.getConfigId())) {
            throw new ServiceException("配置ID不能为空");
        }
        String bindType = StringUtils.isBlank(vo.getBindType()) ? "none" : vo.getBindType();
        vo.setBindType(bindType);
        String behavior = StringUtils.isBlank(vo.getAddBehavior()) ? "crud" : vo.getAddBehavior();
        vo.setAddBehavior(behavior);

        if (!BIND_TYPES.contains(bindType)) {
            throw new ServiceException("不支持的绑定类型：" + bindType);
        }
        if (!BEHAVIORS.contains(behavior)) {
            throw new ServiceException("不支持的新建行为：" + behavior);
        }
        if (bindType.equals("form")) {
            if (StringUtils.isBlank(vo.getFormKey())) {
                throw new ServiceException("绑定表单时表单 key 不能为空");
            }
            if (!formExists(vo.getFormKey())) {
                throw new ServiceException("表单不存在或已删除：" + vo.getFormKey());
            }
        }
        if (bindType.equals("flow_step")) {
            if (StringUtils.isBlank(vo.getFlowId()) || StringUtils.isBlank(vo.getStepKey())) {
                throw new ServiceException("绑定流程步骤时流程与步骤不能为空");
            }
            if (!stepExists(vo.getFlowId(), vo.getStepKey())) {
                throw new ServiceException("流程步骤不存在：" + vo.getStepKey());
            }
            // 20261104-chenweihua：流程表单隐含「发起流程」，这里把它做成服务端不变量而不是前端约定。
            // 原先新建行为与列来源是两条独立的轴，能存出"流程表单 + 普通新增"这种不自洽组合：
            // 列来自步骤表单，点新增却直接写业务表，流程根本没人发起。
            // procKey 一律由 flowId 反查流程定义 key，不接受前端传值——否则界面上会出现
            // 顶部选 A 流程做列来源、下面又另选 B 流程发起的错配。
            vo.setAddBehavior("process");
            behavior = "process";
            vo.setProcKey(requiredProcKey(vo.getFlowId()));
        }
        // 自由流是"人传人"，没有流程模型可言，只能挂在常规表单上
        if (behavior.equals("freeflow") && !bindType.equals("form")) {
            throw new ServiceException("自由流只能绑定常规表单");
        }
        if (behavior.equals("process") && StringUtils.isBlank(vo.getProcKey())) {
            throw new ServiceException("发起流程行为必须选择流程");
        }
        if (vo.getInstanceColumns() != null && vo.getInstanceColumns().size() > MAX_INSTANCE_COLUMNS) {
            throw new ServiceException("实例列最多 " + MAX_INSTANCE_COLUMNS + " 个");
        }
    }

    private boolean formExists(String formKey) {
        // 仅剥离前缀 fd_，避免 String.replace 误删字段名中其它位置的 "fd_"
        String formId = formKey.startsWith("fd_") ? formKey.substring(3) : formKey;
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM form_design WHERE CAST(form_id AS TEXT) = ? AND del_flag = 0",
                Integer.class, formId);
        return count != null && count > 0;
    }

    private boolean stepExists(String flowId, String stepKey) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM fe_wf_step_definition WHERE CAST(definition_id AS TEXT) = ? "
                        + "AND step_key = ? AND del_flag = 0", Integer.class, flowId, stepKey);
        return count != null && count > 0;
    }

    /**
     * 20261104-chenweihua：读取侧归一化——历史存量里流程表单的 add_behavior 大多是 crud
     * （当时两条轴互不关联），实时预览据此仍会渲染成普通新增。
     * 在 resolve 这一处出口统一改写，运行时的 AvueDataService 与配置页的 toVO 走的是同一条链，
     * 因此老配置不用重新保存、界面上的「发起流程」按钮和后端行为立即一致；
     * 结果随 configId 缓存 30 分钟，不会每页查询都反查一次流程定义。
     * <p>procKey 解析不到（流程定义已删）时保留原值：宁可沿用旧 key，也不能把它抹成空，
     * 否则绑了流程的表格会直接发起不了。
     */
    private void normalizeFlowStep(FeAvueBinding binding) {
        if (!"flow_step".equals(binding.getBindType())) {
            return;
        }
        binding.setAddBehavior("process");
        String procKey = procKeyOfDefinition(binding.getFlowId());
        if (StringUtils.isNotBlank(procKey)) {
            binding.setProcKey(procKey);
        }
    }

    /** 保存用：解析不到流程 key 就是配置坏了，直接拒绝，避免发起时才报空 */
    private String requiredProcKey(String flowId) {
        String procKey = procKeyOfDefinition(flowId);
        if (StringUtils.isBlank(procKey)) {
            throw new ServiceException("流程表单无法解析流程定义 key，请重新选择流程");
        }
        return procKey;
    }

    /**
     * definitionId → 流程定义 key（发起流程接口认的是 key，不是 definitionId）。
     * <p>直接读 Flowable 的 act_re_procdef：配置页顶部那个流程下拉取的就是
     * /workflow/definition/published，它也只读这张表，所以 id 与 key 必然同源，
     * 不引入第二个数据源，省掉跨模块调用。
     */
    private String procKeyOfDefinition(String flowId) {
        if (StringUtils.isBlank(flowId)) {
            return null;
        }
        List<String> keys = jdbcTemplate.queryForList(
                "SELECT key_ FROM act_re_procdef WHERE id_ = ?", String.class, flowId);
        return keys.isEmpty() ? null : keys.get(0);
    }

    private void applyVO(FeAvueBinding entity, AvueBindingVO vo) {
        entity.setBindType(vo.getBindType())
                .setFormId(vo.getFormId())
                .setFormKey(vo.getFormKey())
                .setFormVersion(vo.getFormVersion())
                .setFlowId(vo.getFlowId())
                .setStepKey(vo.getStepKey())
                .setAddBehavior(vo.getAddBehavior())
                .setProcKey(vo.getProcKey())
                .setRowScope(StringUtils.isBlank(vo.getRowScope()) ? "self" : vo.getRowScope())
                .setInstanceColumns(writeJson(vo.getInstanceColumns()));
    }

    private AvueBindingVO toVO(FeAvueBinding entity) {
        return new AvueBindingVO()
                .setConfigId(entity.getConfigId())
                .setBindType(entity.getBindType())
                .setFormId(entity.getFormId())
                .setFormKey(entity.getFormKey())
                .setFormVersion(entity.getFormVersion())
                .setFlowId(entity.getFlowId())
                .setStepKey(entity.getStepKey())
                .setAddBehavior(entity.getAddBehavior())
                .setProcKey(entity.getProcKey())
                .setRowScope(entity.getRowScope())
                .setInstanceColumns(readJson(entity.getInstanceColumns()));
    }

    private String writeJson(List<String> columns) {
        if (columns == null || columns.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(columns);
        } catch (Exception e) {
            throw new ServiceException("实例列序列化失败");
        }
    }

    private List<String> readJson(String json) {
        if (StringUtils.isBlank(json)) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {
            });
        } catch (Exception e) {
            log.warn("[AvueBinding] 实例列解析失败，按空处理: {}", json);
            return List.of();
        }
    }
}
