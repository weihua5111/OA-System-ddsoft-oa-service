package org.flowengine.workflow.application.workflow.service;

import cn.dev33.satoken.stp.StpUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.SaveResult;
import org.flowengine.workflow.infrastructure.workflow.mapper.SerialNumberMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.SerialNumberPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 流程编号配置（前端兼容）应用服务。
 * <p>
 * 业务域：把"前端最简 VO"（autoBeginNumber / autoNumberLength）适配到后端 {@link SerialNumberPO}
 * （startValue / sequenceLength），并承担原本写在 {@code NumberConfigCompatController} 里的事务 / 反查校验。
 * <p>
 * 事务 + 同事务内反查校验契约：
 * <ul>
 *   <li>UPSERT 流程：先 selectByDefinitionId（限定 del_flag=0 的活跃记录），存在则更新，不存在则插入；</li>
 *   <li>insert/update 后必须在同一事务内 selectById 校验 definitionId / startValue / sequenceLength 字段值；</li>
 *   <li>校验失败抛 {@link IllegalStateException} 触发整体回滚，由 Controller 映射为 R.fail。</li>
 * </ul>
 *
 * @author flowengine
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NumberConfigApplicationService {

    private final SerialNumberMapper serialNumberMapper;

    /**
     * 简化的 DTO：与前端的 {@code NumberConfigVO} 同形（自动适配）。
     */
    public static class NumberConfigCommand {
        private String definitionId;
        private Long autoBeginNumber;
        private Integer autoNumberLength;

        public String getDefinitionId() { return definitionId; }
        public void setDefinitionId(String definitionId) { this.definitionId = definitionId; }

        public Long getAutoBeginNumber() { return autoBeginNumber; }
        public void setAutoBeginNumber(Long autoBeginNumber) { this.autoBeginNumber = autoBeginNumber; }

        public Integer getAutoNumberLength() { return autoNumberLength; }
        public void setAutoNumberLength(Integer autoNumberLength) { this.autoNumberLength = autoNumberLength; }
    }

    /**
     * 当前用户 ID（来自 Sa-Token 上下文）。
     */
    private Long currentUserId() {
        try {
            String id = StpUtil.getLoginIdAsString();
            return id == null || id.isBlank() ? null : Long.parseLong(id);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 查询流程编号配置（兼容前端 VO 模型）。
     */
    public NumberConfigCommand getByDefinitionId(String definitionId) {
        if (definitionId == null || definitionId.isBlank()) {
            throw new IllegalArgumentException("definitionId 不能为空");
        }
        SerialNumberPO po = serialNumberMapper.selectByDefinitionId(definitionId);
        NumberConfigCommand cmd = new NumberConfigCommand();
        cmd.setDefinitionId(definitionId);
        cmd.setAutoBeginNumber(po == null || po.getStartValue() == null ? 1L : po.getStartValue());
        cmd.setAutoNumberLength(po == null || po.getSequenceLength() == null ? 0 : po.getSequenceLength());
        return cmd;
    }

    /**
     * 保存流程编号配置（事务 + 同事务内反查校验）。
     *
     * @param cmd 前端 VO 同形输入
     * @return 通用保存结果
     */
    @Transactional(rollbackFor = Exception.class)
    public SaveResult save(NumberConfigCommand cmd) {
        if (cmd == null || cmd.getDefinitionId() == null || cmd.getDefinitionId().isBlank()) {
            throw new IllegalArgumentException("definitionId 不能为空");
        }

        Long startValue = cmd.getAutoBeginNumber() == null ? 1L : cmd.getAutoBeginNumber();
        Integer seqLen = cmd.getAutoNumberLength() == null ? 0 : cmd.getAutoNumberLength();

        SerialNumberPO po = serialNumberMapper.selectByDefinitionId(cmd.getDefinitionId());
        Long userId = currentUserId();
        LocalDateTime now = LocalDateTime.now();

        Long persistedId;
        boolean isNew = po == null;
        if (isNew) {
            po = new SerialNumberPO();
            po.setDefinitionId(cmd.getDefinitionId());
            po.setStartValue(startValue);
            po.setSequenceLength(seqLen);
            po.setIsEnabled(Boolean.TRUE);
            po.setDelFlag(0);
            po.setCreateBy(userId);
            po.setCreateTime(now);
            po.setUpdateBy(userId);
            po.setUpdateTime(now);
            int rows = serialNumberMapper.insert(po);
            if (rows <= 0 || po.getId() == null) {
                throw new IllegalStateException("新增流程编号配置失败(影响行数=0): definitionId=" + cmd.getDefinitionId());
            }
            persistedId = po.getId();
            log.info("新增流程编号配置(应用服务): definitionId={}, id={}", cmd.getDefinitionId(), persistedId);
        } else {
            po.setStartValue(startValue);
            po.setSequenceLength(seqLen);
            po.setIsEnabled(Boolean.TRUE);
            po.setUpdateBy(userId);
            po.setUpdateTime(now);
            int rows = serialNumberMapper.updateById(po);
            if (rows <= 0) {
                throw new IllegalStateException("更新流程编号配置失败(影响行数=0): definitionId=" + cmd.getDefinitionId()
                        + ", id=" + po.getId());
            }
            persistedId = po.getId();
            log.info("更新流程编号配置(应用服务): definitionId={}, id={}", cmd.getDefinitionId(), persistedId);
        }

        // 同事务内反查：definitionId / startValue / sequenceLength 必须一致。
        SerialNumberPO verified = serialNumberMapper.selectById(persistedId);
        if (verified == null || verified.getId() == null
                || !cmd.getDefinitionId().equals(verified.getDefinitionId())) {
            throw new IllegalStateException("流程编号配置持久化校验失败: definitionId=" + cmd.getDefinitionId()
                    + ", id=" + persistedId + ", verified=" + verified);
        }
        if (!Objects.equals(startValue, verified.getStartValue())
                || !Objects.equals(seqLen, verified.getSequenceLength())) {
            throw new IllegalStateException("流程编号配置字段值校验失败: definitionId=" + cmd.getDefinitionId()
                    + ", expected={startValue:" + startValue + ", seqLen:" + seqLen
                    + "}, verified={startValue:" + verified.getStartValue()
                    + ", seqLen:" + verified.getSequenceLength() + "}");
        }
        return SaveResult.ok(String.valueOf(persistedId));
    }
}
