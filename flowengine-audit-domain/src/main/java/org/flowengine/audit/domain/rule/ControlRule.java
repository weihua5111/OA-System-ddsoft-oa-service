package org.flowengine.audit.domain.rule;

import org.flowengine.audit.domain.model.entity.Control;
import org.flowengine.audit.domain.model.enums.ControlStatus;
import org.flowengine.audit.domain.model.enums.Effectiveness;
import org.flowengine.common.core.exception.ServiceException;

import java.util.Set;

/**
 * 控制库校验规则：控制类型/方式/频率取值域、自动控制必须指明承载系统、关键控制禁止删除。
 */
public final class ControlRule {

    private static final Set<String> TYPES = Set.of("PREVENT", "DETECT", "CORRECT");

    private static final Set<String> MODES = Set.of("MANUAL", "AUTO", "HYBRID");

    private static final Set<String> FREQUENCIES = Set.of("EACH", "DAILY", "WEEKLY", "MONTHLY", "QUARTERLY", "YEARLY", "ADHOC");

    private ControlRule() {
    }

    public static void validate(Control control) {
        if (control == null) {
            throw new ServiceException("AUD-CTL-404 控制不存在", 404);
        }
        if (isBlank(control.getName())) {
            throw new ServiceException("AUD-CTL-400 控制名称不能为空", 400);
        }
        if (isBlank(control.getObjective())) {
            throw new ServiceException("AUD-CTL-400 控制目标不能为空", 400);
        }
        if (!TYPES.contains(control.getControlType())) {
            throw new ServiceException("AUD-CTL-400 控制类型仅支持 PREVENT/DETECT/CORRECT", 400);
        }
        if (!MODES.contains(control.getControlMode())) {
            throw new ServiceException("AUD-CTL-400 控制方式仅支持 MANUAL/AUTO/HYBRID", 400);
        }
        if (!FREQUENCIES.contains(control.getFrequency())) {
            throw new ServiceException("AUD-CTL-400 控制频率仅支持 EACH/DAILY/WEEKLY/MONTHLY/QUARTERLY/YEARLY/ADHOC", 400);
        }
        if (!Effectiveness.isValid(control.getDesignEffectiveness())) {
            throw new ServiceException("AUD-CTL-400 设计有效性取值非法", 400);
        }
        if (!Effectiveness.isValid(control.getOperatingEffectiveness())) {
            throw new ServiceException("AUD-CTL-400 运行有效性取值非法", 400);
        }
        if ("AUTO".equals(control.getControlMode()) && isBlank(control.getSystemName())) {
            throw new ServiceException("AUD-CTL-422 自动控制必须填写承载系统", 422);
        }
        if (control.getIsKey() == null || (control.getIsKey() != 0 && control.getIsKey() != 1)) {
            throw new ServiceException("AUD-CTL-400 关键控制标识只能为 0 或 1", 400);
        }
    }

    public static void assertDeletable(Control control) {
        if (control.getIsKey() != null && control.getIsKey() == 1) {
            throw new ServiceException("AUD-CTL-409 关键控制不可删除，请改为置失效（INVALID）", 409);
        }
    }

    public static void assertStatus(String status) {
        if (ControlStatus.fromCode(status) == null) {
            throw new ServiceException("AUD-CTL-400 控制状态仅支持 ACTIVE/INACTIVE/INVALID", 400);
        }
    }

    public static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}