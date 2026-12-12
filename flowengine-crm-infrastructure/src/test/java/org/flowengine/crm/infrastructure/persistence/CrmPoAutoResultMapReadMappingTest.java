package org.flowengine.crm.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfo;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.mapping.ResultMap;
import org.apache.ibatis.mapping.ResultMapping;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;
import org.flowengine.crm.infrastructure.persistence.CrmPoStructureExpectations.PoSpec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * #14 autoResultMap=true 读映射生效锁定（用户裁决 fix/b3-crm-conv）。
 *
 * <p>old→new：全部 43 个 CRM PO 原未开启 @TableName(autoResultMap=true)，jsonb 列声明的
 * {@code typeHandler = JsonbTypeHandler.class} 只作用于写参数（INSERT/UPDATE 的 setString→jsonb），
 * 查询结果映射不走该 handler（读 jsonb 与写不对称）。现全部开启 autoResultMap=true。
 *
 * <p>本测试用 MyBatis-Plus 元数据 API（不连库、不起 Spring）核实开启后的读映射行为：
 * <ul>
 *   <li>TableInfoHelper.initTableInfo 会为每个 PO 自动构建并注册 ResultMap（getResultMap() 非空）；</li>
 *   <li>逐 jsonb 字段（@TableField(typeHandler=JsonbTypeHandler.class)）：自动 ResultMap 中对应
 *       property 的 ResultMapping.getTypeHandler() 必须是 JsonbTypeHandler 实例 —— 即查询结果
 *       映射确实走声明的 handler，读写对称。</li>
 * </ul>
 * 口径与 CrmiRepoTestSupport / SysDeptProfileMapperBindingTest 的 TableInfo 手工初始化先例一致。
 */
@DisplayName("CRM 43 PO autoResultMap 读映射 typeHandler 生效锁定")
@Tag("dev")
@Tag("local")
class CrmPoAutoResultMapReadMappingTest {

    static Stream<PoSpec> specs() {
        return CrmPoStructureExpectations.all();
    }

    private static Class<?> poClass(PoSpec spec) {
        try {
            return Class.forName("org.flowengine.crm.infrastructure.persistence." + spec.className());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("specs")
    @DisplayName("autoResultMap=true：自动生成 ResultMap，jsonb 列读映射走 JsonbTypeHandler")
    void autoResultMap读映射生效(PoSpec spec) {
        Class<?> po = poClass(spec);
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.setGlobalConfig(configuration, GlobalConfigUtils.defaults());
        // MapperBuilderAssistant 的 namespace 一经使用不可更换，每个 PO 单独建一个
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace(po.getName());
        TableInfo tableInfo = TableInfoHelper.initTableInfo(assistant, po);

        // autoResultMap=true → 自动构建并注册 ResultMap（false 时 getResultMap() 为 null）
        assertThat(tableInfo.getResultMap()).as("%s autoResultMap=true 应生成 ResultMap", spec).isNotNull();
        ResultMap resultMap = configuration.getResultMap(tableInfo.getResultMap());
        assertThat(resultMap).as("%s ResultMap 应注册到 Configuration", spec).isNotNull();

        // 逐 jsonb 字段：读映射 ResultMapping 的 typeHandler 必须是 JsonbTypeHandler（读写对称）
        for (Field f : po.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers()) || f.isSynthetic()) {
                continue;
            }
            TableField tf = f.getAnnotation(TableField.class);
            if (tf == null || tf.typeHandler() != JsonbTypeHandler.class) {
                continue;
            }
            ResultMapping mapping = resultMap.getResultMappings().stream()
                    .filter(rm -> f.getName().equals(rm.getProperty()))
                    .findFirst().orElse(null);
            assertThat(mapping).as("%s.%s 应有读映射 ResultMapping", spec, f.getName()).isNotNull();
            assertThat(mapping.getTypeHandler())
                    .as("%s.%s 读映射 typeHandler 应为 JsonbTypeHandler", spec, f.getName())
                    .isInstanceOf(JsonbTypeHandler.class);
        }
    }
}