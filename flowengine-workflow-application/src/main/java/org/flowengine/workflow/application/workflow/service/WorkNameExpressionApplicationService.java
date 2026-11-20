package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.SaveResult;
import org.flowengine.workflow.domain.model.definition.WorkNameConfig;
import org.flowengine.workflow.domain.repository.WorkNameConfigRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

/**
 * 工作名称表达式配置（前端兼容）应用服务。
 * <p>
 * 业务域：
 * <ul>
 *   <li>把"前端最简 DTO"（{@code definitionId / autoBeginNumber / autoNumberLength / workNameExpression}）
 *       适配到持久化对象 {@link WorkNameConfig}，字段一一对应（{@code definitionId ↔ proc_id}）；</li>
 *   <li>负责 upsert 事务 + 同事务内反查校验，并把结果以 {@link SaveResult} 形式回给 Controller。</li>
 * </ul>
 * <p>
 * 契约（与 {@link NumberConfigApplicationService} 一致）：
 * <ul>
 *   <li>本 Service {@code @Transactional(rollbackFor = Exception.class)}，UPSERT 异常触发回滚；</li>
 *   <li>upsert 后必须同事务内 selectByProcId 校验关键字段值，校验通过才返回 {@code saved=true}；</li>
 *   <li>校验失败抛 {@link IllegalStateException}，由 Controller 映射为 {@code R.fail} 并保留回滚状态。</li>
 * </ul>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class WorkNameExpressionApplicationService {

    private final WorkNameConfigRepository workNameConfigRepository;

    /**
     * 简化的命令对象，与前端 WorkNameExpressionDTO 同形（含 5 个字段）。
     * <ul>
     *   <li>{@code definitionId}：流程定义ID，对应表字段 proc_id；</li>
     *   <li>{@code autoBeginNumber}：自动编号计数器起始值（默认 1）；</li>
     *   <li>{@code autoNumberLength}：自动编号显示长度（默认 0，按实际位数显示）；</li>
     *   <li>{@code workNameExpression}：工作名称表达式文本（如 {@code 成建委发[{Y}]{N}号}）；</li>
     *   <li>{@code maxNumber}：当前最大编号（自动编号递增用，初始保存时通常为 0）。</li>
     * </ul>
     */
    public static class WorkNameExpressionCommand {
        private String definitionId;
        private Integer autoBeginNumber;
        private Integer autoNumberLength;
        private String workNameExpression;
        private Integer maxNumber;

        public String getDefinitionId() { return definitionId; }
        public void setDefinitionId(String definitionId) { this.definitionId = definitionId; }

        public Integer getAutoBeginNumber() { return autoBeginNumber; }
        public void setAutoBeginNumber(Integer autoBeginNumber) { this.autoBeginNumber = autoBeginNumber; }

        public Integer getAutoNumberLength() { return autoNumberLength; }
        public void setAutoNumberLength(Integer autoNumberLength) { this.autoNumberLength = autoNumberLength; }

        public String getWorkNameExpression() { return workNameExpression; }
        public void setWorkNameExpression(String workNameExpression) { this.workNameExpression = workNameExpression; }

        public Integer getMaxNumber() { return maxNumber; }
        public void setMaxNumber(Integer maxNumber) { this.maxNumber = maxNumber; }
    }

    /**
     * 查询工作名称表达式配置（兼容前端 DTO 模型）。
     * <p>
     * 缺省值策略（与前端 WorkNameExpressionModal 初始化逻辑对齐）：
     * <ul>
     *   <li>{@code autoBeginNumber}：无记录时返回 1；</li>
     *   <li>{@code autoNumberLength}：无记录时返回 0（按实际编号位数显示）；</li>
     *   <li>{@code workNameExpression}：无记录时返回空串；</li>
     *   <li>{@code maxNumber}：无记录时返回 0。</li>
     * </ul>
     *
     * @param definitionId 流程定义ID
     * @return 命令对象（含默认值）
     */
    public WorkNameExpressionCommand getByDefinitionId(String definitionId) {
        log.info("查询工作名称表达式: definitionId={}", definitionId);
        // 入参校验：definitionId 必填，避免后续 SQL 报空指针或返回全表
        if (definitionId == null || definitionId.isBlank()) {
            throw new IllegalArgumentException("definitionId 不能为空");
        }

        WorkNameConfig config = workNameConfigRepository.selectByProcId(definitionId);
        WorkNameExpressionCommand cmd = new WorkNameExpressionCommand();
        cmd.setDefinitionId(definitionId);

        if (config == null) {
            // 无配置记录：填充前端模态框打开时的默认值，方便用户从 0 开始配置
            cmd.setAutoBeginNumber(1);
            cmd.setAutoNumberLength(0);
            cmd.setMaxNumber(0);
            cmd.setWorkNameExpression("");
            return cmd;
        }

        cmd.setAutoBeginNumber(config.getAutoBeginNumber() == null ? 1 : config.getAutoBeginNumber());
        cmd.setAutoNumberLength(config.getAutoNumberLength() == null ? 0 : config.getAutoNumberLength());
        cmd.setWorkNameExpression(config.getWorkNameExpression() == null ? "" : config.getWorkNameExpression());
        cmd.setMaxNumber(config.getMaxNumber() == null ? 0 : config.getMaxNumber());
        return cmd;
    }

    /**
     * 保存工作名称表达式配置（事务 + 同事务内反查校验）。
     * <ul>
     *   <li>入口校验 definitionId 必填；</li>
     *   <li>缺失字段按前端默认值（1 / 0 / "" / 0）兜底，避免数据库列非空约束失败；</li>
     *   <li>调用 mapper.upsertWorkNameConfig 单 SQL 写入或更新；</li>
     *   <li>同一事务内 selectByProcId 反查关键字段，校验通过才返回 saved=true。</li>
     * </ul>
     *
     * @param cmd 前端 VO 同形输入
     * @return {@link SaveResult}（saved=true 表示真正持久化并通过校验）
     */
    public SaveResult save(WorkNameExpressionCommand cmd) {
        log.info("保存工作名称表达式: definitionId={}", cmd == null ? null : cmd.getDefinitionId());

        if (cmd == null || cmd.getDefinitionId() == null || cmd.getDefinitionId().isBlank()) {
            throw new IllegalArgumentException("definitionId 不能为空");
        }

        // 字段缺失兜底：与前端默认值保持一致，DB 任意字段非空约束不报错
        Integer autoBeginNumber = cmd.getAutoBeginNumber() == null ? 1 : cmd.getAutoBeginNumber();
        Integer autoNumberLength = cmd.getAutoNumberLength() == null ? 0 : cmd.getAutoNumberLength();
        String workNameExpression = cmd.getWorkNameExpression() == null ? "" : cmd.getWorkNameExpression();
        // 20261121-chenweihua：前端弹窗不传 maxNumber，原先默认 0 会在 upsert 时把计数器清零，
        // 导致 {N} 自动编号每次保存配置后从头计数产生重号；为 null 时保留库中当前值。
        Integer maxNumber = cmd.getMaxNumber();
        if (maxNumber == null) {
            WorkNameConfig existing = workNameConfigRepository.selectByProcId(cmd.getDefinitionId());
            maxNumber = existing != null && existing.getMaxNumber() != null ? existing.getMaxNumber() : 0;
        }

        int rows = workNameConfigRepository.upsertWorkNameConfig(
                cmd.getDefinitionId(),
                autoBeginNumber,
                autoNumberLength,
                workNameExpression,
                maxNumber
        );

        // upsert 总是返回 1（INSERT 时 1、UPDATE 时 1）；异常情况（0）几乎不可能但保留防御
        if (rows <= 0) {
            throw new IllegalStateException("保存工作名称配置失败(影响行数=" + rows + "): definitionId=" + cmd.getDefinitionId());
        }

        // 同事务内反查：proc_id 必须一致，且四个业务字段值必须等于本次提交值
        WorkNameConfig verified = workNameConfigRepository.selectByProcId(cmd.getDefinitionId());
        if (verified == null) {
            throw new IllegalStateException("工作名称配置持久化校验失败(未查到): definitionId=" + cmd.getDefinitionId());
        }
        if (!cmd.getDefinitionId().equals(verified.getProcId())
                || !Objects.equals(autoBeginNumber, verified.getAutoBeginNumber())
                || !Objects.equals(autoNumberLength, verified.getAutoNumberLength())
                || !Objects.equals(workNameExpression, verified.getWorkNameExpression())
                || !Objects.equals(maxNumber, verified.getMaxNumber())) {
            throw new IllegalStateException("工作名称配置字段值校验失败: definitionId=" + cmd.getDefinitionId()
                    + ", expected={begin:" + autoBeginNumber + ", len:" + autoNumberLength
                    + ", expr:" + workNameExpression + ", max:" + maxNumber
                    + "}, verified={begin:" + verified.getAutoBeginNumber()
                    + ", len:" + verified.getAutoNumberLength()
                    + ", expr:" + verified.getWorkNameExpression()
                    + ", max:" + verified.getMaxNumber() + "}");
        }

        log.info("保存工作名称配置完成: definitionId={}, id={}", cmd.getDefinitionId(), verified.getId());
        return SaveResult.ok(String.valueOf(verified.getId()));
    }
}