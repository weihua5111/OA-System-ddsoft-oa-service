package org.flowengine.audit.domain.rule;

import org.flowengine.audit.domain.model.entity.Control;
import org.flowengine.audit.domain.model.enums.Effectiveness;
import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("local")
class ControlRuleTest {

    private Control valid() {
        Control c = new Control();
        c.setName("付款审批控制");
        c.setObjective("确保付款经授权审批");
        c.setControlType("PREVENT");
        c.setControlMode("MANUAL");
        c.setFrequency("EACH");
        c.setDesignEffectiveness(Effectiveness.EFFECTIVE.getCode());
        c.setOperatingEffectiveness(Effectiveness.PARTIAL.getCode());
        c.setIsKey(1);
        return c;
    }

    @Test
    void validControlPasses() {
        assertDoesNotThrow(() -> ControlRule.validate(valid()));
    }

    @Test
    void autoControlRequiresSystem() {
        Control c = valid();
        c.setControlMode("AUTO");
        ServiceException e = assertThrows(ServiceException.class, () -> ControlRule.validate(c));
        assertEquals(422, e.getCode());
    }

    @Test
    void invalidEnumsRejectedWith400() {
        Control c = valid();
        c.setControlType("UNKNOWN");
        assertEquals(400, assertThrows(ServiceException.class, () -> ControlRule.validate(c)).getCode());
        Control d = valid();
        d.setFrequency("HOURLY");
        assertEquals(400, assertThrows(ServiceException.class, () -> ControlRule.validate(d)).getCode());
    }

    @Test
    void keyControlCannotBeDeleted() {
        ServiceException e = assertThrows(ServiceException.class, () -> ControlRule.assertDeletable(valid()));
        assertEquals(409, e.getCode());
        Control normal = valid();
        normal.setIsKey(0);
        assertDoesNotThrow(() -> ControlRule.assertDeletable(normal));
    }
}