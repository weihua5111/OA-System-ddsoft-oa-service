package org.flowengine.crm.infrastructure.repository.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import org.flowengine.crm.infrastructure.repository.impl.CrmiRepoTestSupport;
import org.flowengine.crm.infrastructure.sys.persistence.SysUserProfilePO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link CrmSortSupport} 排序白名单行为锁定（BP-02）。
 *
 * <p>钉死：白名单内字段按方向排序 + 主键升序兜底；
 * 白名单外 / null / 空白一律回落「默认列倒序 + 主键升序」而不抛错；
 * desc 判定大小写不敏感，其它方向值一律按 asc。
 */
@DisplayName("CrmSortSupport 排序白名单契约")
@Tag("dev")
@Tag("local")
class CrmSortSupportTest {

    private static final Map<String, SFunction<SysUserProfilePO, ?>> WHITELIST =
            Map.of("nickName", SysUserProfilePO::getNickName);

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(SysUserProfilePO.class);
    }

    private static String applyAndSql(String orderBy, String direction) {
        LambdaQueryWrapper<SysUserProfilePO> wrapper = new LambdaQueryWrapper<>();
        CrmSortSupport.apply(wrapper, orderBy, direction, WHITELIST,
                SysUserProfilePO::getUserId, SysUserProfilePO::getCreateTime);
        return wrapper.getSqlSegment();
    }

    @Test
    @DisplayName("白名单内字段 + desc：按该列倒序，主键升序兜底翻页稳定")
    void 白名单内desc排序() {
        String sql = applyAndSql("nickName", "desc");
        assertThat(sql).contains("ORDER BY").contains("nick_name DESC").contains("user_id ASC");
        assertThat(sql).doesNotContain("create_time");
    }

    @Test
    @DisplayName("desc 判定大小写不敏感：DESC / Desc 都按倒序")
    void desc大小写不敏感() {
        assertThat(applyAndSql("nickName", "DESC")).contains("nick_name DESC");
        assertThat(applyAndSql("nickName", "Desc")).contains("nick_name DESC");
    }

    @Test
    @DisplayName("方向为 asc / null / 其它值：一律按升序处理")
    void 非desc一律升序() {
        assertThat(applyAndSql("nickName", "asc")).contains("nick_name ASC");
        assertThat(applyAndSql("nickName", null)).contains("nick_name ASC");
        assertThat(applyAndSql("nickName", "whatever")).contains("nick_name ASC");
    }

    @Test
    @DisplayName("orderBy 为 null / 空白：回落默认列倒序 + 主键升序，不抛错")
    void 空排序回落默认() {
        assertThat(applyAndSql(null, "desc")).contains("create_time DESC").contains("user_id ASC");
        assertThat(applyAndSql("  ", "desc")).contains("create_time DESC").contains("user_id ASC");
    }

    @Test
    @DisplayName("白名单外字段：忽略并回落默认排序（不抛错、不进 SQL，防注入）")
    void 白名单外回落默认() {
        String sql = applyAndSql("dropTable; --", "desc");
        assertThat(sql).contains("create_time DESC").contains("user_id ASC");
        assertThat(sql).doesNotContain("dropTable");
    }
}