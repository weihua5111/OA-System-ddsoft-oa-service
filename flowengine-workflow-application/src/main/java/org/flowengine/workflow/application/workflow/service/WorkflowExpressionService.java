package org.flowengine.workflow.application.workflow.service;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.StrUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.dto.SaveResult;
import org.flowengine.workflow.domain.model.definition.WorkNameExpression;
import org.flowengine.workflow.domain.model.user.UserResolveContext;
import org.flowengine.workflow.domain.repository.FormDesignRepository;
import org.flowengine.workflow.domain.repository.WorkflowExpressionRepository;
import org.flowengine.workflow.application.expression.dto.ExpressionTemplateDTO;
import org.flowengine.workflow.application.expression.dto.ExpressionVariableDTO;
import org.flowengine.workflow.application.workflow.dto.PreviewExpressionDTO;
import org.flowengine.workflow.application.workflow.dto.WorkNameExpressionDTO;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * 工作名称表达式服务
 */
@Service
@RequiredArgsConstructor
public class WorkflowExpressionService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(WorkflowExpressionService.class);

    private final WorkflowExpressionRepository expressionRepository;

    /** 失效策略（P2-1 整改）：缓存键为 `'procId:' + procId`，写操作均带 procId，按 procId 精确失效。 */
    private static final String CACHE_NAME = "workflow:expression";

    /**
     * 根据流程ID获取表达式
     */
    @Cacheable(value = CACHE_NAME, key = "'procId:' + #procId")
    public WorkNameExpressionDTO getByProcId(String procId) {
        WorkNameExpression po = expressionRepository.findByProcId(procId);
        return convertToDTO(po);
    }

    /**
     * 保存工作名称表达式（单条）
     * <p>
     * 走事务 + 同事务内反查校验：insert 后立即 selectById 校验 expressionText/expressionName 字段一致；
     * 校验失败抛 {@link IllegalStateException} 触发回滚，由 Controller 映射为 R.fail，
     * 让前端能严格依据 saved 标志判断"数据真存到数据库了"。
     *
     * @param dto 工作名称表达式
     * @return 通用保存结果（saved/expected/actual/id）
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, key = "'procId:' + #dto.procId")
    public SaveResult saveWorkNameExpression(WorkNameExpressionDTO dto) {
        log.info("保存工作名称表达式: procId={}, expressionText={}", dto.getProcId(), dto.getExpressionText());

        if (dto == null || dto.getProcId() == null || dto.getProcId().isBlank()) {
            throw new IllegalArgumentException("procId 不能为空");
        }

        if (Boolean.TRUE.equals(dto.getIsDefault())) {
            expressionRepository.clearDefaultByProcId(dto.getProcId());
        }

        WorkNameExpression expression = new WorkNameExpression();
        expression.setProcId(dto.getProcId());
        expression.setExpressionText(dto.getExpressionText());
        expression.setExpressionName(dto.getExpressionName());
        expression.setIsDefault(dto.getIsDefault() != null ? dto.getIsDefault() : false);
        expression.setCreateUser(dto.getCreateUser());
        expression.setCreateTime(LocalDateTime.now());
        expression.setUpdateTime(LocalDateTime.now());

        int rows = expressionRepository.insert(expression);
        if (rows <= 0 || expression.getId() == null) {
            log.error("保存工作名称表达式失败(影响行数=0): procId={}", dto.getProcId());
            throw new IllegalStateException("保存工作名称表达式失败: 影响行数=0");
        }
        // 同事务内反查校验：procId / expressionText / expressionName 全部必须一致，避免字段被 DB 截断或默认值覆盖。
        WorkNameExpression verified = expressionRepository.findById(expression.getId());
        if (verified == null || !dto.getProcId().equals(verified.getProcId())
                || !equalsStr(dto.getExpressionText(), verified.getExpressionText())
                || !equalsStr(dto.getExpressionName(), verified.getExpressionName())) {
            throw new IllegalStateException("工作名称表达式持久化校验失败: procId=" + dto.getProcId()
                    + ", id=" + expression.getId() + ", verified=" + verified);
        }
        return SaveResult.ok(String.valueOf(expression.getId()));
    }

    private static boolean equalsStr(String a, String b) {
        return a == null ? b == null : a.equals(b);
    }

    /**
     * 获取变量列表
     */
    public List<ExpressionVariableDTO> getVariables(String procId) {
        List<ExpressionVariableDTO> variables = new ArrayList<>();

        variables.add(createVariable("userName", "当前用户名称", "张三"));
        variables.add(createVariable("deptName", "当前用户部门", "技术部"));
        variables.add(createVariable("procName", "流程名称", "请假申请"));
        variables.add(createVariable("date", "当前日期", "2026-04-03"));
        variables.add(createVariable("time", "当前时间", "14:30:25"));
        variables.add(createVariable("sn", "流水号", "LQ202604030001"));
        variables.add(createVariable("year", "年份", "2026"));
        variables.add(createVariable("month", "月份", "04"));
        variables.add(createVariable("day", "日期", "03"));
        variables.add(createVariable("hour", "小时", "14"));

        return variables;
    }

    /**
     * 获取模板列表
     */
    public List<ExpressionTemplateDTO> getTemplates() {
        List<ExpressionTemplateDTO> templates = new ArrayList<>();

        templates.add(createTemplate("标准格式", "${procName}-${userName}-${date}", "标准的流程标题格式"));
        templates.add(createTemplate("带部门", "${procName}(${deptName})-${userName}-${date}", "包含部门信息的格式"));
        templates.add(createTemplate("带时间", "${procName}-${userName}-${date} ${time}", "包含具体时间的格式"));
        templates.add(createTemplate("带流水号", "${procName}-${sn}", "包含流水号的格式"));
        templates.add(createTemplate("详细格式", "[${procName}]${userName}于${date}提交", "详细描述格式"));

        return templates;
    }

    /**
     * 预览表达式
     */
    public String preview(PreviewExpressionDTO dto) {
        if (dto.getExpressionText() == null || dto.getVariables() == null) {
            return "";
        }

        String result = dto.getExpressionText();

        for (Map.Entry<String, String> entry : dto.getVariables().entrySet()) {
            String placeholder = "${" + entry.getKey() + "}";
            result = result.replace(placeholder, entry.getValue() != null ? entry.getValue() : "");
        }

        result = result.replace("${date}", DateUtil.format(new Date(), "yyyy-MM-dd"));
        result = result.replace("${time}", DateUtil.format(new Date(), "HH:mm:ss"));
        result = result.replace("${year}", DateUtil.format(new Date(), "yyyy"));
        result = result.replace("${month}", DateUtil.format(new Date(), "MM"));
        result = result.replace("${day}", DateUtil.format(new Date(), "dd"));
        result = result.replace("${hour}", DateUtil.format(new Date(), "HH"));

        return result;
    }

    private WorkNameExpressionDTO convertToDTO(WorkNameExpression po) {
        if (po == null) {
            return null;
        }
        WorkNameExpressionDTO dto = new WorkNameExpressionDTO();
        dto.setId(po.getId());
        dto.setProcId(po.getProcId());
        dto.setExpressionText(po.getExpressionText());
        dto.setExpressionName(po.getExpressionName());
        dto.setIsDefault(po.getIsDefault());
        dto.setCreateUser(po.getCreateUser());
        return dto;
    }

    private ExpressionVariableDTO createVariable(String name, String description, String example) {
        ExpressionVariableDTO dto = new ExpressionVariableDTO();
        dto.setName(name);
        dto.setDescription(description);
        dto.setExample(example);
        return dto;
    }

    private ExpressionTemplateDTO createTemplate(String name, String content, String description) {
        ExpressionTemplateDTO dto = new ExpressionTemplateDTO();
        dto.setName(name);
        dto.setContent(content);
        dto.setDescription(description);
        return dto;
    }
}
