package org.flowengine.im.domain.model.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * M4（ADR-0006）im I1 批锁定测试：9 个带表映射注解的领域类剥离 MyBatis-Plus 注解后
 * 域层纯净且字段契约逐字不变，另锁 ImTopLeftCornerRepository 端口去 IPage/Page 泄漏。
 *
 * <p>剥离前提与 form F1 不同：im 九个实体的 Mapper 泛型当年直接挂实体（注解是活的），
 * 本批同步把 Mapper 重挂到 infrastructure 侧逐字承接的 PO 并经全字段转换器出入，
 * 由 ImM4PoTableInfoParityTest / ImM4PoConverterRoundTripEquivalenceTest 锁 SQL 与转换等价。
 *
 * <p>本测试锁三件事：① 九个类与字段上不再出现任何 {@code com.baomidou} 注解；
 * ② 声明字段名集合与剥离前逐字一致（差分必须为 0，Jackson 序列化契约键因此不变）；
 * ③ ImTopLeftCornerRepository 端口签名不再出现 {@code com.baomidou} 类型，
 *    分页口径改 {@code org.flowengine.domain.model.common.PageResult}（全仓唯一权威）。
 */
@Tag("dev")
class ImDomainPurityTest {

    private static List<Class<?>> targets() {
        return List.of(
                ImGroup.class, ImGroupInvite.class, ImGroupMember.class,
                org.flowengine.im.domain.model.entity.ImGroupAnnouncement.class,
                org.flowengine.im.domain.model.entity.ImGroupAnnouncementRead.class,
                org.flowengine.im.domain.model.entity.ImMessageAuditLog.class,
                org.flowengine.im.domain.model.entity.ImMessageReport.class,
                org.flowengine.im.domain.model.entity.ImSensitiveWord.class,
                org.flowengine.im.domain.model.entity.ImUserBlacklist.class);
    }

    private static List<String> declaredFieldNames(Class<?> clazz) {
        return Arrays.stream(clazz.getDeclaredFields())
                .filter(f -> !f.isSynthetic() && !java.lang.reflect.Modifier.isStatic(f.getModifiers()))
                .map(Field::getName)
                .collect(Collectors.toList());
    }

    @Test
    void 九个领域类类与字段上均无MyBatisPlus注解() {
        for (Class<?> clazz : targets()) {
            assertNoBaomidouAnnotations(clazz, clazz.getDeclaredAnnotations());
            for (Field f : clazz.getDeclaredFields()) {
                assertNoBaomidouAnnotations(clazz, f.getDeclaredAnnotations());
            }
        }
    }

    @Test
    void 领域包内不再出现任何MyBatisPlus类引用() {
        for (Class<?> clazz : targets()) {
            for (Method m : clazz.getDeclaredMethods()) {
                assertTrue(!m.getReturnType().getName().startsWith("com.baomidou"),
                        clazz.getSimpleName() + " 返回值残留 MP 类型: " + m.getReturnType().getName());
                for (Class<?> p : m.getParameterTypes()) {
                    assertTrue(!p.getName().startsWith("com.baomidou"),
                            clazz.getSimpleName() + " 入参残留 MP 类型: " + p.getName());
                }
            }
        }
    }

    @Test
    void ImTopLeftCornerRepository端口签名无MP泄漏且分页走PageResult() {
        for (Method m : org.flowengine.im.domain.repository.ImTopLeftCornerRepository.class.getDeclaredMethods()) {
            assertTrue(!m.getReturnType().getName().startsWith("com.baomidou"),
                    "端口返回值残留 MP 类型: " + m.getReturnType().getName());
            for (Class<?> p : m.getParameterTypes()) {
                assertTrue(!p.getName().startsWith("com.baomidou"),
                        "端口入参残留 MP 类型: " + p.getName());
            }
        }
    }

    @Test
    void ImGroup聚合根字段集与剥离前差分等于零() {
        assertEquals(List.of(
                "groupId", "groupName", "groupAvatar", "groupNum", "createUser",
                "createUserName", "createUserAvatar", "createTime", "groupStatus",
                "appListJson", "apps", "folderId", "folderName", "allMuted", "start",
                "tenantId", "deleted", "delFlag", "members"),
                declaredFieldNames(ImGroup.class));
    }

    @Test
    void ImGroupInvite聚合根字段集与剥离前差分等于零() {
        assertEquals(List.of(
                "id", "groupId", "token", "inviterId", "inviterName", "expireTime",
                "maxUses", "usedCount", "createTime", "tenantId"),
                declaredFieldNames(ImGroupInvite.class));
    }

    @Test
    void ImGroupMember聚合根字段集与剥离前差分等于零() {
        assertEquals(List.of(
                "id", "groupId", "userId", "userName", "avatar", "nickname", "deptId",
                "deptName", "role", "joinType", "joinTime", "lastSpeakTime", "speakCount",
                "muteEndTime", "isInGroup", "isRead", "lastReadMessageId", "unreadCount",
                "extData", "delFlag", "createTime", "tenantId"),
                declaredFieldNames(ImGroupMember.class));
    }

    @Test
    void ImGroupAnnouncement实体字段集与剥离前差分等于零() {
        assertEquals(List.of(
                "id", "groupId", "content", "publisherId", "publisherName", "publishTime",
                "deleted"),
                declaredFieldNames(org.flowengine.im.domain.model.entity.ImGroupAnnouncement.class));
    }

    @Test
    void ImGroupAnnouncementRead实体字段集与剥离前差分等于零() {
        assertEquals(List.of(
                "id", "announcementId", "groupId", "userId", "readTime", "tenantId"),
                declaredFieldNames(org.flowengine.im.domain.model.entity.ImGroupAnnouncementRead.class));
    }

    @Test
    void ImMessageAuditLog实体字段集与剥离前差分等于零() {
        assertEquals(List.of(
                "id", "operation", "msgId", "clientMsgId", "sessionId", "fromUserId",
                "fromUsername", "toUserId", "toUsername", "content", "contentType",
                "chatType", "operationTime", "ipAddress", "userAgent", "status",
                "errorMessage", "extraData"),
                declaredFieldNames(org.flowengine.im.domain.model.entity.ImMessageAuditLog.class));
    }

    @Test
    void ImMessageReport实体字段集与剥离前差分等于零() {
        assertEquals(List.of(
                "id", "msgId", "sessionId", "reporterId", "targetUserId", "reason",
                "description", "status", "createTime", "tenantId"),
                declaredFieldNames(org.flowengine.im.domain.model.entity.ImMessageReport.class));
    }

    @Test
    void ImSensitiveWord实体字段集与剥离前差分等于零() {
        assertEquals(List.of(
                "id", "category", "word", "isRegex", "status", "createdBy", "createdTime",
                "updatedBy", "updatedTime", "remark"),
                declaredFieldNames(org.flowengine.im.domain.model.entity.ImSensitiveWord.class));
    }

    @Test
    void ImUserBlacklist实体字段集与剥离前差分等于零() {
        assertEquals(List.of(
                "id", "userId", "blockedUserId", "createTime", "tenantId"),
                declaredFieldNames(org.flowengine.im.domain.model.entity.ImUserBlacklist.class));
    }

    private static void assertNoBaomidouAnnotations(Class<?> owner, Annotation[] annotations) {
        for (Annotation a : annotations) {
            assertTrue(!a.annotationType().getName().startsWith("com.baomidou"),
                    owner.getSimpleName() + " 上残留禁用注解: " + a.annotationType().getName());
        }
    }
}
