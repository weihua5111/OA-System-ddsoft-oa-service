package org.flowengine.common.mybatis.helper;

import cn.hutool.core.convert.Convert;
import com.baomidou.dynamic.datasource.DynamicRoutingDataSource;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SpringUtils;
import org.flowengine.common.mybatis.enums.DataBaseType;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * 数据库助手
 *
 * @author 陈伟华
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class DataBaseHelper {

    private static final DynamicRoutingDataSource DS = SpringUtils.getBean(DynamicRoutingDataSource.class);

    /**
     * 获取当前数据源对应的数据库类型
     * <p>
     * 通过 DynamicRoutingDataSource 获取当前线程绑定的数据源，
     * 然后从数据源获取数据库连接，利用连接的元数据获取数据库产品名称，
     * 最后调用 DataBaseType.find 方法将数据库名称转换为对应的枚举类型
     *
     * @return 当前数据库对应的 DataBaseType 枚举，找不到时默认返回 MY_SQL
     * @throws ServiceException 当获取数据库连接或元数据出现异常时抛出业务异常
     */
    public static DataBaseType getDataBaseType() {
        DataSource dataSource = DS.determineDataSource();
        try (Connection conn = dataSource.getConnection()) {
            DatabaseMetaData metaData = conn.getMetaData();
            String databaseProductName = metaData.getDatabaseProductName();
            return DataBaseType.find(databaseProductName);
        } catch (SQLException e) {
            throw new RuntimeException("获取数据库类型失败", e);
        }
    }

    /**
     * 根据当前数据库类型，生成兼容的 FIND_IN_SET 语句片段
     * <p>
     * 用于判断指定值是否存在于逗号分隔的字符串列中，SQL写法根据不同数据库方言自动切换：
     * - Oracle 使用 instr 函数
     * - PostgreSQL 使用 strpos 函数
     * - SQL Server 使用 charindex 函数
     * - 其他默认使用 MySQL 的 find_in_set 函数
     *
     * @param var1 要查找的值（支持任意类型，内部会转换成字符串）
     * @param var2 存储逗号分隔值的数据库列名
     * @return 适用于当前数据库的 SQL 条件字符串，通常用于 where 或 apply 中拼接
     * @deprecated 本方法把查找值以 {@code %s} 裸拼进 SQL 文本，无参数绑定，存在潜在注入面；
     * 请改用 {@link #findInSetTemplate(String)} 配合 {@code Wrapper.apply(template, value)}
     * 预编译绑定查找值。全仓调用点已迁移，保留仅为兼容外部依赖。
     */
    @Deprecated
    public static String findInSet(Object var1, String var2) {
        String var = Convert.toStr(var1);
        return switch (getDataBaseType()) {
            // instr(',0,100,101,' , ',100,') <> 0
            case ORACLE -> "instr(','||%s||',' , ',%s,') <> 0".formatted(var2, var);
            // (select strpos(',0,100,101,' , ',100,')) <> 0
            case POSTGRE_SQL -> "(select strpos(','||%s||',' , ',%s,')) <> 0".formatted(var2, var);
            // charindex(',100,' , ',0,100,101,') <> 0
            case SQL_SERVER -> "charindex(',%s,' , ','+%s+',') <> 0".formatted(var, var2);
            // find_in_set(100 , '0,100,101')
            default -> "find_in_set('%s' , %s) <> 0".formatted(var, var2);
        };
    }

    /**
     * 生成带 MyBatis-Plus {@code {0}} 占位绑定的 FIND_IN_SET 条件模板（推荐使用）
     * <p>
     * 与 {@link #findInSet(Object, String)} 不同，本方法不把查找值拼进 SQL 文本，
     * 而是返回含 {@code {0}} 占位符的方言模板，由 {@code Wrapper.apply(template, value)}
     * 以预编译参数绑定查找值，杜绝文本拼接注入。
     * 列名 {@code column} 为标识符，必须由调用方以硬编码字面量传入，禁止用户输入。
     *
     * @param column 存储逗号分隔值的数据库列名（硬编码标识符）
     * @return 含 {@code {0}} 占位符的 SQL 条件模板，配合 {@code apply(template, value)} 使用
     */
    public static String findInSetTemplate(String column) {
        return switch (getDataBaseType()) {
            // instr(',0,100,101,' , ',100,') <> 0，{0} 以绑定参数拼接，不进字面量
            case ORACLE -> "instr(','||%s||',' , ','||{0}||',') <> 0".formatted(column);
            /*
             * 20261114-chenweihua：PostgreSQL 分支不能再写 strpos(...||{0}||...)。
             * MyBatis-Plus 租户插件（TenantLineInnerInterceptor）会用 jsqlparser 重新解析最终 SQL，
             * 实测 jsqlparser 5.2 对下面两种写法都直接 ParseException：
             *   (select strpos(','||ancestors||',' , ','||?||',')) <> 0   —— "select" 处解析失败
             *   strpos(','||ancestors||',' , ','||?||',') <> 0            —— "(" 处解析失败
             * 报错表现为 MybatisPlusException: Failed to process, Error SQL，最终接口 500。
             * 改成等价的 LIKE + concat()：判断 ancestors 中是否存在逗号包裹的 {0}，
             * 该写法 jsqlparser 可正常解析（已实测），PG 语义与 strpos 版本一致。
             */
            case POSTGRE_SQL -> "(','||%s||',') LIKE concat('%%,',{0},',%%')".formatted(column);
            // charindex(',100,' , ',0,100,101,') <> 0
            case SQL_SERVER -> "charindex(','+{0}+',' , ','+%s+',') <> 0".formatted(column);
            // find_in_set(100 , '0,100,101')，{0} 由预编译绑定
            default -> "find_in_set({0} , %s) <> 0".formatted(column);
        };
    }

    /**
     * 获取当前加载的数据库名
     */
    public static List<String> getDataSourceNameList() {
        return new ArrayList<>(DS.getDataSources().keySet());
    }
}
