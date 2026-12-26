package org.flowengine.audit.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.ControlCmd;
import org.flowengine.audit.application.support.AuditCodeGenerator;
import org.flowengine.audit.application.support.AuditOpLogger;
import org.flowengine.audit.domain.model.entity.Control;
import org.flowengine.audit.domain.model.enums.ControlStatus;
import org.flowengine.audit.domain.model.enums.Effectiveness;
import org.flowengine.audit.domain.model.query.ControlQuery;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.repository.ControlRepository;
import org.flowengine.audit.domain.repository.RcmRepository;
import org.flowengine.audit.domain.rule.ControlRule;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 控制库应用服务：建档、修订、启停/失效、删除保护（关键控制与已被 RCM 引用的控制不可删）。
 */
@Service
@RequiredArgsConstructor
public class ControlAppService {

    private final ControlRepository controlRepository;

    private final RcmRepository rcmRepository;

    private final AuditCodeGenerator codeGenerator;

    private final AuditOpLogger opLogger;

    public PageData<Control> page(ControlQuery query) {
        return controlRepository.page(query == null ? new ControlQuery() : query);
    }

    public Control detail(String id) {
        Control control = controlRepository.findById(id);
        if (control == null) {
            throw new ServiceException("AUD-CTL-404 控制不存在", 404);
        }
        return control;
    }

    public List<Control> options() {
        return controlRepository.listOptions();
    }

    @Transactional
    public Control create(ControlCmd cmd, String operator) {
        if (cmd == null) {
            throw new ServiceException("AUD-CTL-400 控制入参不能为空", 400);
        }
        Control control = new Control();
        control.setId(newId());
        apply(control, cmd);
        String code = hasText(cmd.code()) ? cmd.code().trim() : codeGenerator.nextControl();
        if (controlRepository.findByCode(code) != null) {
            throw new ServiceException("AUD-CTL-409 控编码已存在：" + code, 409);
        }
        control.setCode(code);
        control.setStatus(ControlStatus.ACTIVE.getCode());
        ControlRule.validate(control);
        LocalDateTime now = LocalDateTime.now();
        control.setCreatedBy(operator);
        control.setCreatedAt(now);
        control.setUpdatedBy(operator);
        control.setUpdatedAt(now);
        control.setVersion(1);
        controlRepository.insert(control);
        opLogger.log("CONTROL", "CREATE", control.getId(), code, "新增控制：" + control.getName(), null, operator);
        return control;
    }

    @Transactional
    public void update(String id, ControlCmd cmd, String operator) {
        Control control = load(id);
        if (cmd == null) {
            throw new ServiceException("AUD-CTL-400 控制入参不能为空", 400);
        }
        Map<String, Object> before = snapshot(control);
        apply(control, cmd);
        ControlRule.validate(control);
        control.setUpdatedBy(operator);
        control.setUpdatedAt(LocalDateTime.now());
        controlRepository.update(control);
        opLogger.log("CONTROL", "UPDATE", id, control.getCode(), "修改控制：" + control.getName(),
                Map.of("before", before, "after", snapshot(control)), operator);
    }

    @Transactional
    public void changeStatus(String id, String status, String operator) {
        ControlRule.assertStatus(status);
        Control control = load(id);
        String from = control.getStatus();
        if (status.equals(from)) {
            return;
        }
        control.setStatus(status);
        control.setUpdatedBy(operator);
        control.setUpdatedAt(LocalDateTime.now());
        controlRepository.update(control);
        opLogger.log("CONTROL", "STATUS", id, control.getCode(),
                "控制状态 " + from + " -> " + status + "（" + control.getName() + "）",
                Map.of("from", from, "to", status), operator);
    }

    @Transactional
    public void delete(String id, String operator) {
        Control control = load(id);
        ControlRule.assertDeletable(control);
        if (rcmRepository.countItemsByControl(id) > 0) {
            throw new ServiceException("AUD-CTL-409 控制已被 RCM 控制矩阵引用，不可删除", 409);
        }
        controlRepository.softDelete(id);
        opLogger.log("CONTROL", "DELETE", id, control.getCode(), "删除控制：" + control.getName(), snapshot(control), operator);
    }

    private void apply(Control control, ControlCmd cmd) {
        control.setName(trim(cmd.name()));
        control.setObjective(trim(cmd.objective()));
        control.setDescription(cmd.description());
        control.setControlType(cmd.controlType());
        control.setControlMode(cmd.controlMode());
        control.setFrequency(cmd.frequency());
        control.setOwnerId(cmd.ownerId());
        control.setOwnerName(trim(cmd.ownerName()));
        control.setOrgName(cmd.orgName());
        control.setSystemName(trim(cmd.systemName()));
        control.setIsKey(cmd.isKey() == null ? 0 : cmd.isKey());
        control.setDesignEffectiveness(hasText(cmd.designEffectiveness()) ? cmd.designEffectiveness() : Effectiveness.NONE.getCode());
        control.setOperatingEffectiveness(hasText(cmd.operatingEffectiveness()) ? cmd.operatingEffectiveness() : Effectiveness.NONE.getCode());
        control.setRemark(cmd.remark());
    }

    private Control load(String id) {
        Control control = controlRepository.findById(id);
        if (control == null) {
            throw new ServiceException("AUD-CTL-404 控制不存在", 404);
        }
        return control;
    }

    private static Map<String, Object> snapshot(Control control) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("name", control.getName());
        map.put("controlType", control.getControlType());
        map.put("controlMode", control.getControlMode());
        map.put("frequency", control.getFrequency());
        map.put("isKey", control.getIsKey());
        map.put("status", control.getStatus());
        map.put("operatingEffectiveness", control.getOperatingEffectiveness());
        return map;
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }

    private static String newId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}