package org.flowengine.meeting.domain.service;

import org.flowengine.common.core.exception.ServiceException;

/**
 * 会议任务状态机。前端 changeTaskStatus 允许任意跳转，后端按矩阵收窄。
 */
public final class TaskStateMachine {

    public static final String TODO = "todo";
    public static final String DOING = "doing";
    public static final String DONE = "done";
    public static final String BLOCKED = "blocked";
    public static final String CANCELLED = "cancelled";

    private TaskStateMachine() {
    }

    public static void requireTransition(String from, String to) {
        if (from.equals(to)) {
            return;
        }
        boolean ok = switch (from) {
            case TODO -> isOneOf(to, DOING, DONE, BLOCKED, CANCELLED);
            case DOING -> isOneOf(to, DONE, BLOCKED, CANCELLED);
            case BLOCKED -> isOneOf(to, TODO, DOING, CANCELLED);
            case DONE, CANCELLED -> false;
            default -> false;
        };
        if (!ok) {
            throw new ServiceException("任务状态不允许从 " + from + " 变更为 " + to);
        }
    }

    private static boolean isOneOf(String value, String... candidates) {
        for (String candidate : candidates) {
            if (value.equals(candidate)) {
                return true;
            }
        }
        return false;
    }
}
