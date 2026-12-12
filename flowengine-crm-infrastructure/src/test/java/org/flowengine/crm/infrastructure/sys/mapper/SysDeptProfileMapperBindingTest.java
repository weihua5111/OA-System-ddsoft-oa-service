package org.flowengine.crm.infrastructure.sys.mapper;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisMapperAnnotationBuilder;
import com.baomidou.mybatisplus.core.metadata.TableInfo;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.session.Configuration;
import org.flowengine.crm.infrastructure.sys.persistence.SysDeptProfilePO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link SysDeptProfileMapper} 绑定与列集回归守卫。
 *
 * <p>该 Mapper 无自定义方法（纯 BaseMapper），绑定测试口径为：
 * ① 泛型实体必须是 SysDeptProfilePO；② 经 MP 注入器解析后
 * selectById/selectList/selectOne 等 MappedStatement 均已注册；
 * ③ 生成的 SQL 取 sys_dept 且列集与 PO 一致（dept_id/dept_name/leader/del_flag），
 * 防止有人改 PO 列名或表名后宿主表对不上。
 */
@DisplayName("SysDeptProfileMapper 绑定存在且列名正确")
@Tag("dev")
@Tag("local")
class SysDeptProfileMapperBindingTest {

    private static final String NS =
            "org.flowengine.crm.infrastructure.sys.mapper.SysDeptProfileMapper.";

    private static Configuration configuration;

    @BeforeAll
    static void parseMapper() {
        MybatisConfiguration mybatisConfiguration = new MybatisConfiguration();
        mybatisConfiguration.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.setGlobalConfig(mybatisConfiguration, GlobalConfigUtils.defaults());
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(mybatisConfiguration, "");
        assistant.setCurrentNamespace(SysDeptProfilePO.class.getName());
        TableInfoHelper.initTableInfo(assistant, SysDeptProfilePO.class);
        new MybatisMapperAnnotationBuilder(mybatisConfiguration, SysDeptProfileMapper.class).parse();
        configuration = mybatisConfiguration;
    }

    @Test
    @DisplayName("泛型绑定：BaseMapper 的实体类型是 SysDeptProfilePO，且无自定义方法（零裸 SQL 口径）")
    void 泛型绑定与零自定义方法() {
        ParameterizedType baseMapper = (ParameterizedType) SysDeptProfileMapper.class.getGenericInterfaces()[0];
        assertThat(baseMapper.getRawType()).isEqualTo(com.baomidou.mybatisplus.core.mapper.BaseMapper.class);
        assertThat(baseMapper.getActualTypeArguments()[0]).isEqualTo(SysDeptProfilePO.class);
        assertThat(SysDeptProfileMapper.class.getDeclaredMethods()).isEmpty();
        assertThat(SysDeptProfileMapper.class.isAnnotationPresent(org.apache.ibatis.annotations.Mapper.class)).isTrue();
    }

    @Test
    @DisplayName("TableInfo：表名 sys_dept，主键 dept_id（INPUT），非主键列集 dept_name/leader/del_flag")
    void tableInfo列集() {
        TableInfo tableInfo = TableInfoHelper.getTableInfo(SysDeptProfilePO.class);
        assertThat(tableInfo.getTableName()).isEqualTo("sys_dept");
        assertThat(tableInfo.getKeyColumn()).isEqualTo("dept_id");
        assertThat(tableInfo.getKeyProperty()).isEqualTo("deptId");
        assertThat(tableInfo.getFieldList()).extracting("column")
                .containsExactlyInAnyOrder("dept_name", "leader", "del_flag");
    }

    @Test
    @DisplayName("selectById 绑定存在：取 sys_dept 全 PO 列，按 dept_id 过滤")
    void selectById绑定与列名() {
        assertThat(configuration.hasStatement(NS + "selectById")).isTrue();
        MappedStatement ms = configuration.getMappedStatement(NS + "selectById");
        String sql = ms.getBoundSql(Map.of("deptId", 10L)).getSql();
        assertThat(sql).contains("FROM sys_dept");
        assertThat(sql).contains("dept_id", "dept_name", "leader", "del_flag");
        assertThat(sql).contains("WHERE dept_id=?");
    }

    @Test
    @DisplayName("selectList / selectCount / selectMaps 绑定存在：条件构造器入口可用（仓储零裸 SQL 的前提）")
    void selectList与selectOne绑定() {
        assertThat(configuration.hasStatement(NS + "selectList")).isTrue();
        assertThat(configuration.hasStatement(NS + "selectCount")).isTrue();
        assertThat(configuration.hasStatement(NS + "selectMaps")).isTrue();
        // selectOne / selectPage 在 MP 3.5.18 是 BaseMapper 的 default 方法（委托 selectList），无独立 statement
        assertThat(configuration.hasStatement(NS + "selectOne")).isFalse();
    }
}