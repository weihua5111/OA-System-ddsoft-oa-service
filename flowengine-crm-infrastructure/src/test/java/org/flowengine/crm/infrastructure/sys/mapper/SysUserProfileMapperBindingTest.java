package org.flowengine.crm.infrastructure.sys.mapper;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisMapperAnnotationBuilder;
import com.baomidou.mybatisplus.core.metadata.TableInfo;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.session.Configuration;
import org.flowengine.crm.infrastructure.sys.persistence.SysUserProfilePO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link SysUserProfileMapper} 绑定与列集回归守卫。
 *
 * <p>该 Mapper 无自定义方法（纯 BaseMapper，CRM 域零裸 SQL 约束），绑定测试口径为：
 * ① 泛型实体必须是 SysUserProfilePO；② 经 MP 注入器解析后
 * selectById/selectList/selectOne 等 MappedStatement 均已注册；
 * ③ 生成的 SQL 取 sys_user 且列集与 PO 一致
 * （user_id/nick_name/dept_id/entry_date/create_time/del_flag）。
 */
@DisplayName("SysUserProfileMapper 绑定存在且列名正确")
@Tag("dev")
@Tag("local")
class SysUserProfileMapperBindingTest {

    private static final String NS =
            "org.flowengine.crm.infrastructure.sys.mapper.SysUserProfileMapper.";

    private static Configuration configuration;

    @BeforeAll
    static void parseMapper() {
        MybatisConfiguration mybatisConfiguration = new MybatisConfiguration();
        mybatisConfiguration.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.setGlobalConfig(mybatisConfiguration, GlobalConfigUtils.defaults());
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(mybatisConfiguration, "");
        assistant.setCurrentNamespace(SysUserProfilePO.class.getName());
        TableInfoHelper.initTableInfo(assistant, SysUserProfilePO.class);
        new MybatisMapperAnnotationBuilder(mybatisConfiguration, SysUserProfileMapper.class).parse();
        configuration = mybatisConfiguration;
    }

    @Test
    @DisplayName("泛型绑定：BaseMapper 的实体类型是 SysUserProfilePO，且无自定义方法（零裸 SQL 口径）")
    void 泛型绑定与零自定义方法() {
        java.lang.reflect.ParameterizedType baseMapper =
                (java.lang.reflect.ParameterizedType) SysUserProfileMapper.class.getGenericInterfaces()[0];
        assertThat(baseMapper.getRawType()).isEqualTo(com.baomidou.mybatisplus.core.mapper.BaseMapper.class);
        assertThat(baseMapper.getActualTypeArguments()[0]).isEqualTo(SysUserProfilePO.class);
        assertThat(SysUserProfileMapper.class.getDeclaredMethods()).isEmpty();
        assertThat(SysUserProfileMapper.class.isAnnotationPresent(org.apache.ibatis.annotations.Mapper.class)).isTrue();
    }

    @Test
    @DisplayName("TableInfo：表名 sys_user，主键 user_id（INPUT），非主键列集五列")
    void tableInfo列集() {
        TableInfo tableInfo = TableInfoHelper.getTableInfo(SysUserProfilePO.class);
        assertThat(tableInfo.getTableName()).isEqualTo("sys_user");
        assertThat(tableInfo.getKeyColumn()).isEqualTo("user_id");
        assertThat(tableInfo.getKeyProperty()).isEqualTo("userId");
        assertThat(tableInfo.getFieldList()).extracting("column")
                .containsExactlyInAnyOrder("nick_name", "dept_id", "entry_date", "create_time", "del_flag");
    }

    @Test
    @DisplayName("selectById 绑定存在：取 sys_user 全 PO 列，按 user_id 过滤")
    void selectById绑定与列名() {
        assertThat(configuration.hasStatement(NS + "selectById")).isTrue();
        MappedStatement ms = configuration.getMappedStatement(NS + "selectById");
        String sql = ms.getBoundSql(Map.of("userId", 1001L)).getSql();
        assertThat(sql).contains("FROM sys_user");
        assertThat(sql).contains("user_id", "nick_name", "dept_id", "entry_date", "create_time", "del_flag");
        assertThat(sql).contains("WHERE user_id=?");
    }

    @Test
    @DisplayName("selectList / selectCount / selectMaps 绑定存在：条件构造器入口可用")
    void selectList与selectOne绑定() {
        assertThat(configuration.hasStatement(NS + "selectList")).isTrue();
        assertThat(configuration.hasStatement(NS + "selectCount")).isTrue();
        assertThat(configuration.hasStatement(NS + "selectMaps")).isTrue();
        // selectOne / selectPage 在 MP 3.5.18 是 BaseMapper 的 default 方法（委托 selectList），无独立 statement
        assertThat(configuration.hasStatement(NS + "selectOne")).isFalse();
    }
}