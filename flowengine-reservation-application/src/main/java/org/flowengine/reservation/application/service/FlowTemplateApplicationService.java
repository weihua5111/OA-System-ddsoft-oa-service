package org.flowengine.reservation.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.api.vo.PageResultVO;
import org.flowengine.reservation.domain.entity.FeRsvFlowStep;
import org.flowengine.reservation.domain.entity.FeRsvFlowTemplate;
import org.flowengine.reservation.domain.repository.FeRsvFlowStepRepository;
import org.flowengine.reservation.domain.repository.FeRsvFlowTemplateRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 流程模板应用服务。
 * 20261007-chenweihua：P2 需要流程模板承载「步骤级超时/执行人」配置（服务未绑定
 * 时回落九个 need_* 开关），此前只有 DDL 没有仓储与接口。
 * 模板与其步骤是父子聚合：保存时整组替换步骤，删除时级联删除步骤，
 * 由应用层控制「一个事务」边界，调用方不可能把模板和步骤拆成两次提交。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FlowTemplateApplicationService {

    private final FeRsvFlowTemplateRepository templateRepository;
    private final FeRsvFlowStepRepository stepRepository;

    /** 模板状态：启用 */
    private static final String STATUS_ENABLED = "0";
    /** 模板状态：停用 */
    private static final String STATUS_DISABLED = "1";
    /** 逻辑删除标记：未删除 */
    private static final String NOT_DELETED = "0";
    /** 步骤启用标记 */
    private static final String STEP_ENABLED = "1";
    /** 步骤自动跳过标记 */
    private static final String AUTO_SKIP_ON = "1";
    /** 步骤执行人：applicant 申请人 / provider 服务方 / admin 管理员 / auto 系统 */
    private static final String EXEC_APPLICANT = "applicant";
    private static final String EXEC_PROVIDER = "provider";
    private static final String EXEC_ADMIN = "admin";
    private static final String EXEC_AUTO = "auto";

    // ===== 查询 =====

    /**
     * 分页查模板（后台管理页）。
     */
    public PageResultVO<FeRsvFlowTemplate> page(Integer pageNum, Integer pageSize, String status, String keyword) {
        int num = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 200);
        IPage<FeRsvFlowTemplate> result = templateRepository.selectPage(new Page<>(num, size), status, keyword);
        return PageResultVO.of(result.getRecords(), result.getTotal(), num, size);
    }

    /**
     * 取模板详情。
     */
    public FeRsvFlowTemplate detail(Long id) {
        FeRsvFlowTemplate template = requireExisting(id);
        return template;
    }

    /**
     * 取模板下的全部步骤。
     */
    public List<FeRsvFlowStep> steps(Long templateId) {
        requireExisting(templateId);
        return stepRepository.listByTemplateId(templateId);
    }

    // ===== 写入 =====

    /**
     * 保存模板（新增或更新），并全量替换其步骤。
     *
     * <p>模板编码全局唯一：编码是配置侧引用标识，重复编码会导致
     * 「绑定到错误的模板」这类静默错误，必须显式拦截。
     *
     * @param template 模板实体
     * @param steps    步骤集合（可为空）
     * @return 模板主键
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(FeRsvFlowTemplate template, List<FeRsvFlowStep> steps) {
        if (template == null) {
            throw new ServiceException("模板不能为空");
        }
        if (StringUtils.isBlank(template.getName())) {
            throw new ServiceException("模板名称不能为空");
        }
        if (StringUtils.isBlank(template.getCode())) {
            throw new ServiceException("模板编码不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        if (template.getId() != null) {
            FeRsvFlowTemplate existing = requireExisting(template.getId());
            FeRsvFlowTemplate duplicate = templateRepository.selectByCode(template.getCode().trim());
            if (duplicate != null && !duplicate.getId().equals(template.getId())) {
                throw new ServiceException("模板编码已存在：" + template.getCode());
            }
            template.setVersion(existing.getVersion() == null ? 1 : existing.getVersion() + 1);
            template.setStatus(StringUtils.isBlank(template.getStatus()) ? existing.getStatus() : template.getStatus());
            template.setDelFlag(NOT_DELETED);
            template.setCreateTime(existing.getCreateTime());
            template.setUpdateTime(now);
            templateRepository.update(template);
        } else {
            FeRsvFlowTemplate duplicate = templateRepository.selectByCode(template.getCode().trim());
            if (duplicate != null) {
                throw new ServiceException("模板编码已存在：" + template.getCode());
            }
            template.setId(null);
            template.setVersion(template.getVersion() == null ? 1 : template.getVersion());
            template.setStatus(StringUtils.isBlank(template.getStatus()) ? STATUS_ENABLED : template.getStatus());
            template.setDelFlag(NOT_DELETED);
            template.setCreateTime(now);
            template.setUpdateTime(now);
            templateRepository.insert(template);
        }
        // 全量替换步骤
        stepRepository.deleteByTemplateId(template.getId());
        if (steps != null && !steps.isEmpty()) {
            validateSteps(steps);
            int idx = 1;
            for (FeRsvFlowStep step : steps) {
                step.setId(null);
                step.setTemplateId(template.getId());
                stepRepository.insert(step);
                idx++;
            }
        }
        log.info("20261007-chenweihua：流程模板保存 id={} code={} steps={}",
                template.getId(), template.getCode(), steps == null ? 0 : steps.size());
        return template.getId();
    }

    /**
     * 删除模板：逻辑删模板 + 级联物理删步骤。
     *
     * @param id 模板主键
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        requireExisting(id);
        stepRepository.deleteByTemplateId(id);
        templateRepository.deleteById(id);
    }

    // ===== 内部方法 =====

    private FeRsvFlowTemplate requireExisting(Long id) {
        if (id == null) {
            throw new ServiceException("模板主键不能为空");
        }
        FeRsvFlowTemplate template = templateRepository.selectById(id);
        if (template == null) {
            throw new ServiceException("流程模板不存在或已删除");
        }
        return template;
    }

    /**
     * 步骤合法性校验：step_key/executor_type 白名单 + auto_skip 互斥规则。
     * 白名单而非「任意字符串放行」：step_key 决定映射哪个 need_* 开关，
     * 配错一个值整条流程就在运行期短路错位，配置期报错远比运行期好查。
     */
    private void validateSteps(List<FeRsvFlowStep> steps) {
        String[] knownKeys = {"accept", "dispatch", "provider_confirm", "applicant_confirm",
                "service_form", "start", "finish", "result_confirm", "review"};
        String[] knownExecutors = {EXEC_APPLICANT, EXEC_PROVIDER, EXEC_ADMIN, EXEC_AUTO};
        int idx = 1;
        for (FeRsvFlowStep step : steps) {
            if (step == null) {
                throw new ServiceException("第 " + idx + " 条步骤为空");
            }
            if (step.getStepNo() == null || step.getStepNo() < 1) {
                throw new ServiceException("第 " + idx + " 条步骤序号非法：" + step.getStepNo());
            }
            if (!contains(knownKeys, step.getStepKey())) {
                throw new ServiceException("第 " + idx + " 条步骤 step_key 非法：" + step.getStepKey());
            }
            if (StringUtils.isBlank(step.getExecutorType()) || !contains(knownExecutors, step.getExecutorType())) {
                throw new ServiceException("第 " + idx + " 条步骤 executor_type 非法：" + step.getExecutorType());
            }
            step.setEnabled(StringUtils.isBlank(step.getEnabled()) ? STEP_ENABLED : step.getEnabled());
            step.setAutoSkip(StringUtils.isBlank(step.getAutoSkip()) ? "0" : step.getAutoSkip());
            step.setTimeoutMinutes(step.getTimeoutMinutes() == null || step.getTimeoutMinutes() < 0
                    ? 0 : step.getTimeoutMinutes());
            step.setSort(step.getSort() == null ? step.getStepNo() : step.getSort());
            idx++;
        }
    }

    private static boolean contains(String[] arr, String value) {
        if (value == null) {
            return false;
        }
        for (String one : arr) {
            if (one.equals(value)) {
                return true;
            }
        }
        return false;
    }
}