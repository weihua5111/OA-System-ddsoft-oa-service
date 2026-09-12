package org.flowengine.infrastructure.im.config;

import java.util.function.Predicate;

/**
 * ACK 参与方归属：发件人 / 收件人 / 群成员可确认；陌生人拒绝。
 */
public final class ImAckParticipantGuard {

    private ImAckParticipantGuard() {
    }

    /**
     * @param actorUserId   当前操作者
     * @param fromUserId    消息发件人
     * @param toUserId      单聊收件人或群场景下的 to
     * @param type          friend / group / groupchat
     * @param groupId       群 ID（可空，回退 toUserId）
     * @param isGroupMember 群成员判定（仅 group 时调用）
     */
    public static boolean isAllowed(String actorUserId,
                                    String fromUserId,
                                    String toUserId,
                                    String type,
                                    String groupId,
                                    Predicate<String> isGroupMember) {
        if (actorUserId == null || actorUserId.isBlank()) {
            return false;
        }
        if (fromUserId != null && actorUserId.equals(fromUserId)) {
            return true;
        }
        if (toUserId != null && actorUserId.equals(toUserId)) {
            return true;
        }
        boolean isGroup = "group".equals(type) || "groupchat".equals(type);
        String gid = groupId != null && !groupId.isBlank() ? groupId : toUserId;
        if (isGroup && gid != null && isGroupMember != null && isGroupMember.test(gid)) {
            return true;
        }
        return false;
    }

    /**
     * 登录用户与声称 userId 一致性：不一致返回 null。
     */
    public static String resolveActorOrNull(String loginUserId, String claimedUserId) {
        if (loginUserId == null || loginUserId.isBlank()) {
            return null;
        }
        if (claimedUserId != null && !claimedUserId.isBlank() && !loginUserId.equals(claimedUserId)) {
            return null;
        }
        return loginUserId;
    }
}
