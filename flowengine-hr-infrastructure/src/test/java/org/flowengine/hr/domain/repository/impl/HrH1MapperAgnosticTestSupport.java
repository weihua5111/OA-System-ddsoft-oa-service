package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;

import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.Collection;
import java.util.concurrent.atomic.AtomicReference;

import static org.mockito.Mockito.RETURNS_DEFAULTS;
import static org.mockito.Mockito.mock;

/**
 * H1 批（M4 hr 非考勤独立实体 MP 注解剥离）行为锁定测试的类型无关工具箱。
 *
 * <p><b>为什么要类型无关</b>：这批测试必须在「剥离前（Mapper 泛型=域实体）」与
 * 「剥离后（Mapper 泛型=PO）」两个世界原样编译、原样通过，才能证明仓储行为等价。
 * 因此测试不直接 new 记录对象，而是反射解析 Mapper 的 {@code BaseMapper<T>} 实参 T，
 * 按 T 造记录、按字段名读写；断言全部落在渲染后的 SQL 片段与参数值上（列名两世界逐字一致）。
 */
final class HrH1MapperAgnosticTestSupport {

    private HrH1MapperAgnosticTestSupport() {
    }

    /** 解析 Mapper 的 BaseMapper&lt;T&gt; 记录类型（剥离前=域实体，剥离后=PO）。 */
    static Class<?> recordType(Class<?> mapperInterface) {
        for (Type t : mapperInterface.getGenericInterfaces()) {
            if (t instanceof ParameterizedType pt
                    && "com.baomidou.mybatisplus.core.mapper.BaseMapper".equals(
                    ((Class<?>) pt.getRawType()).getName())) {
                return (Class<?>) pt.getActualTypeArguments()[0];
            }
        }
        throw new IllegalStateException("Mapper 未直接继承 BaseMapper<T>：" + mapperInterface);
    }

    /** 给 Mapper 当前记录类型灌 TableInfo（lambda 列名缓存坑，照 HrCandidateRepositoryImplTest 先例）。 */
    static void initTableInfo(Class<?> mapperInterface) {
        Class<?> type = recordType(mapperInterface);
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.setGlobalConfig(configuration, GlobalConfigUtils.defaults());
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace(type.getName());
        TableInfoHelper.initTableInfo(assistant, type);
    }

    /** 按 Mapper 记录类型造一条记录，fieldNameValuePairs 为「字段名, 值」交替序列。 */
    static Object newRecord(Class<?> mapperInterface, Object... fieldNameValuePairs) {
        try {
            Object record = recordType(mapperInterface).getDeclaredConstructor().newInstance();
            for (int i = 0; i < fieldNameValuePairs.length; i += 2) {
                set(record, (String) fieldNameValuePairs[i], fieldNameValuePairs[i + 1]);
            }
            return record;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * 造 Mapper mock：insert 由默认应答承接（记录入参并回填主键 99，模拟 ASSIGN_ID 雪花回填）。
     * 不用 {@code when(mapper.insert(any()))}：MP 3.5.18 的 insert(T)/insert(Collection&lt;T&gt;)
     * 重载会让 any() 产生编译期歧义，而写死具体类型又会破坏「剥离后原样复跑」的类型无关性。
     */
    static <M> M recordingMapper(Class<M> mapperType, AtomicReference<Object> inserted) {
        return mock(mapperType, inv -> {
            if ("insert".equals(inv.getMethod().getName())
                    && inv.getArguments().length == 1
                    && !(inv.getArgument(0) instanceof Collection)) {
                Object record = inv.getArgument(0);
                inserted.set(record);
                set(record, "id", 99L);
                return 1;
            }
            return RETURNS_DEFAULTS.answer(inv);
        });
    }

    static Object get(Object target, String fieldName) {
        try {
            Field f = target.getClass().getDeclaredField(fieldName);
            f.setAccessible(true);
            return f.get(target);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static void set(Object target, String fieldName, Object value) {
        try {
            Field f = target.getClass().getDeclaredField(fieldName);
            f.setAccessible(true);
            f.set(target, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}