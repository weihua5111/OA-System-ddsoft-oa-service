package org.flowengine.filemanager.application.filemanager.service.office.quire;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 编辑密码/令牌/解锁限流单测（B 线 T0-13 验收）。
 *
 * <p>令牌与密码都直接决定「谁能改文档」，这几条断言是安全回归线：
 * 盐随机、错密码不过、令牌不能跨文件/跨用户、失败 5 次必须被挡住。</p>
 */
@Tag("local")
class OaQuireEditTokenServiceTest {

    private final OaQuireEditTokenService service = new OaQuireEditTokenService("unit-test-secret");

    @Test
    void 密码哈希可校验且错密码拒绝() {
        OaQuireEditTokenService.PasswordHash hash = service.hashPassword("abc123");
        assertThat(service.verifyPassword("abc123", hash.hash(), hash.salt(), hash.iterations())).isTrue();
        assertThat(service.verifyPassword("abc124", hash.hash(), hash.salt(), hash.iterations())).isFalse();
        // 同一密码两次哈希必须不同（随机盐）
        assertThat(service.hashPassword("abc123").hash()).isNotEqualTo(hash.hash());
    }

    @Test
    void 令牌绑定文件与用户且不可篡改() {
        OaQuireEditTokenService.Token token = service.issue(1001L, "9");
        assertThat(service.verify(token.editToken(), 1001L, "9")).isTrue();
        assertThat(service.verify(token.editToken(), 1002L, "9")).as("跨文件不可用").isFalse();
        assertThat(service.verify(token.editToken(), 1001L, "10")).as("跨用户不可用").isFalse();
        assertThat(service.verify(token.editToken() + "x", 1001L, "9")).as("篡改不可用").isFalse();
        assertThat(service.verify(null, 1001L, "9")).isFalse();
        assertThat(token.expiresIn()).isEqualTo(1800);
    }

    @Test
    void 失败五次后限流_成功后清零() {
        Long fileId = 2001L;
        String userId = "7";
        for (int i = 0; i < 5; i++) {
            assertThatCode(() -> service.assertUnlockAllowed(fileId, userId)).doesNotThrowAnyException();
            service.recordUnlockFailure(fileId, userId);
        }
        assertThatThrownBy(() -> service.assertUnlockAllowed(fileId, userId))
                .isInstanceOf(ServiceException.class)
                .satisfies(e -> assertThat(((ServiceException) e).getCode()).isEqualTo(429));

        service.clearUnlockFailures(fileId, userId);
        assertThatCode(() -> service.assertUnlockAllowed(fileId, userId)).doesNotThrowAnyException();
    }
}
