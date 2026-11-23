package org.flowengine.common.core.demo;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 演示模式判定的行为基线：读不误杀、写不漏拦、白名单按表名生效。
 *
 * 20261123-chenweihua：这些用例就是「删掉守卫会复现什么」的反删验证——
 * 关掉开关必须完全放行，打开开关必须拦住每一条业务表写入。
 */
// 20261123-chenweihua：根 pom 的 surefire 用 <groups>${profiles.active}</groups> 过滤用例，
// 而不带 -P 时激活的是 dev profile（activeByDefault），groups 实为 dev。
// 只打 local 标签会让本类被过滤掉、显示「Tests run: 0」，故同时打 dev 与 local。
@Tag("dev")
@Tag("local")
class DemoModeGuardTest {

    private static final String ALLOW =
            "sys_logininfor,sys_oper_log,sys_menu_access_log,sys_slow_log,sys_slow_page";

    private DemoModeGuard guard(boolean enabled, boolean logOnly) {
        return new DemoModeGuard(enabled, logOnly, "演示环境只读", ALLOW);
    }

    @Test
    void 关闭时任何写语句都放行() {
        DemoModeGuard guard = guard(false, false);
        assertThatCode(() -> guard.checkWrite("INSERT INTO fe_frm_1 (a) VALUES (1)", "mapper#insert"))
                .doesNotThrowAnyException();
    }

    @Test
    void 打开后业务表写入被拦并返回403() {
        DemoModeGuard guard = guard(true, false);
        assertThatThrownBy(() -> guard.checkWrite("INSERT INTO fe_frm_1 (a) VALUES (1)", "mapper#insert"))
                .isInstanceOf(ServiceException.class)
                .satisfies(e -> assertThat(((ServiceException) e).getCode()).isEqualTo(403));
    }

    @Test
    void 白名单表仍可写_否则登录与监控会失败() {
        DemoModeGuard guard = guard(true, false);
        assertThatCode(() -> guard.checkWrite("INSERT INTO sys_logininfor (user_name) VALUES (?)", "mapper#insert"))
                .doesNotThrowAnyException();
        assertThatCode(() -> guard.checkWrite("delete from SYS_SLOW_PAGE where create_time < ?", "jdbc"))
                .doesNotThrowAnyException();
    }

    @Test
    void 读语句不被解析也不被拦() {
        DemoModeGuard guard = guard(true, false);
        assertThatCode(() -> guard.checkWrite("SELECT * FROM fe_frm_1 WHERE tenant_id = ?", "mapper#select"))
                .doesNotThrowAnyException();
    }

    @Test
    void 带schema与引号的表名按最后一段判定() {
        DemoModeGuard guard = guard(true, false);
        assertThatCode(() -> guard.checkWrite("UPDATE \"public\".\"sys_logininfor\" SET ipaddr = ?", "mapper#update"))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> guard.checkWrite("UPDATE \"public\".\"fe_frm_1\" SET a = ?", "mapper#update"))
                .isInstanceOf(ServiceException.class);
    }

    @Test
    void DDL一律拦_即使目标表在白名单里() {
        DemoModeGuard guard = guard(true, false);
        assertThatThrownBy(() -> guard.checkWrite("CREATE TABLE IF NOT EXISTS sys_slow_log_bak (id int)", "jdbc"))
                .isInstanceOf(ServiceException.class);
        assertThatThrownBy(() -> guard.checkWrite("ALTER TABLE fe_frm_1 ADD COLUMN b int", "jdbc"))
                .isInstanceOf(ServiceException.class);
    }

    @Test
    void 解析不出表名的写语句按fail_closed拦() {
        DemoModeGuard guard = guard(true, false);
        assertThatThrownBy(() -> guard.checkWrite("UPDATE (SELECT id FROM fe_frm_1) SET a = 1", "jdbc"))
                .isInstanceOf(ServiceException.class);
    }

    @Test
    void 只告警模式不抛异常() {
        DemoModeGuard guard = guard(true, true);
        assertThatCode(() -> guard.checkWrite("INSERT INTO fe_frm_1 (a) VALUES (1)", "mapper#insert"))
                .doesNotThrowAnyException();
    }

    @Test
    void 通配白名单按前缀匹配() {
        DemoModeGuard guard = new DemoModeGuard(true, false, "演示环境只读", "sys_slow_*");
        assertThatCode(() -> guard.checkWrite("INSERT INTO sys_slow_log (sql) VALUES (?)", "jdbc"))
                .doesNotThrowAnyException();
        assertThatCode(() -> guard.checkWrite("INSERT INTO sys_slow_page (page) VALUES (?)", "jdbc"))
                .doesNotThrowAnyException();
        // 前缀白名单只放同前缀的表，业务表照旧拦
        assertThatThrownBy(() -> guard.checkWrite("INSERT INTO fe_frm_1 (a) VALUES (1)", "jdbc"))
                .isInstanceOf(ServiceException.class);
    }
}
