package org.flowengine.meeting.domain.service;

import org.flowengine.common.core.exception.ServiceException;

/**
 * 会议状态机。非法跃迁在此拒绝，领域层手写 if，不引状态机框架。
 * 口径对齐前端 store.changeStatus；completed→ongoing 补录前端无入口，不实现。
 */
public final class MeetingStateMachine {

    public static final String DRAFT = "draft";
    public static final String PUBLISHED = "published";
    public static final String ONGOING = "ongoing";
    public static final String COMPLETED = "completed";
    public static final String ARCHIVED = "archived";
    public static final String CANCELLED = "cancelled";

    private MeetingStateMachine() {
    }

    /** 校验流转合法性，非法直接抛 ServiceException；restore 是 archived→completed 的唯一逆向入口。 */
    public static void requireTransition(String from, String to) {
        boolean ok = switch (from) {
            case DRAFT -> to.equals(PUBLISHED) || to.equals(CANCELLED);
            case PUBLISHED -> to.equals(ONGOING) || to.equals(CANCELLED);
            case ONGOING -> to.equals(COMPLETED) || to.equals(CANCELLED);
            case COMPLETED -> to.equals(ARCHIVED);
            case ARCHIVED -> to.equals(COMPLETED); // 仅 restore 端点调用，应用层把关 action
            case CANCELLED -> false;
            default -> false;
        };
        if (!ok) {
            throw new ServiceException("会议状态不允许从 " + from + " 变更为 " + to);
        }
    }

    /** 归档/取消会议只读：除 restore 外的写操作统一由应用层调用此守卫拦截。 */
    public static void requireWritable(String status) {
        if (ARCHIVED.equals(status)) {
            throw new ServiceException("会议已归档，仅可查看，不能再操作");
        }
        if (CANCELLED.equals(status)) {
            throw new ServiceException("会议已取消，不能再操作");
        }
    }

    /** 签到门槛：草稿/取消/归档拒签。 */
    public static void requireSigninOpen(String status) {
        switch (status) {
            case DRAFT -> throw new ServiceException("会议尚未发布，暂不能签到");
            case CANCELLED -> throw new ServiceException("会议已取消，无法签到");
            case ARCHIVED -> throw new ServiceException("会议已归档，签到已关闭");
            default -> {
            }
        }
    }
}
