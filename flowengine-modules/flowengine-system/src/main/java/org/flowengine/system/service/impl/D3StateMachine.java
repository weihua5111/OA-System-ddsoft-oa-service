package org.flowengine.system.service.impl;

import org.flowengine.common.core.exception.ServiceException;

import java.util.Map;
import java.util.Set;

/** 状态机守卫：仅允许显式声明的状态迁移，杜绝任意跳态。 */
public final class D3StateMachine {

    private D3StateMachine() {
    }

    public static void assertTransition(Map<String, Set<String>> transitions, String from, String to) {
        if (from == null || to == null) {
            throw new ServiceException("[D3_STATE_MISMATCH] 状态不能为空");
        }
        Set<String> allowed = transitions.get(from);
        if (allowed == null || !allowed.contains(to)) {
            throw new ServiceException("[D3_STATE_MISMATCH] 非法状态迁移: " + from + " -> " + to);
        }
    }
}
