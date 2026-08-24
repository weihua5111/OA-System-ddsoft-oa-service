package org.flowengine.common.mybatis.helper;

import cn.hutool.core.convert.Convert;
import com.baomidou.dynamic.datasource.DynamicRoutingDataSource;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.core.utils.SpringUtils;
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
 * @since JDK 25
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class DataBaseHelper {

    /**
     * 延迟获取 DataSource Bean，避免静态初始化时 Spring 上下文未就绪
     */
    private static DynamicRoutingDataSource getDataSource() {
        return SpringUtils.getBean(DynamicRoutingDataSource.class);
    }

    /**
     * 获取当前数据源对应的数据库类型
     */
    public static DataBaseType getDataBaseType() {
        DynamicRoutingDataSource ds = getDataSource();
        DataSource dataSource = ds.determineDataSource();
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
     */
    public static String findInSet(Object var1, String var2) {
        String var = Convert.toStr(var1);
        return switch (getDataBaseType()) {
            case ORACLE -> "instr(','||%s||',' , ',%s,') <> 0".formatted(var2, var);
            case POSTGRE_SQL -> "(select strpos(','||%s||',' , ',%s,')) <> 0".formatted(var2, var);
            case SQL_SERVER -> "charindex(',%s,' , ','+%s+',') <> 0".formatted(var, var2);
            default -> "find_in_set('%s' , %s) <> 0".formatted(var, var2);
        };
    }

    /**
     * 获取当前加载的数据库名
     */
    public static List<String> getDataSourceNameList() {
        return new ArrayList<>(getDataSource().getDataSources().keySet());
    }
}
