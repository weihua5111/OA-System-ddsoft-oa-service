package org.flowengine.filemanager.config;

import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.cache.CacheKey;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.executor.statement.StatementHandler;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.plugin.*;
import org.apache.ibatis.session.ResultHandler;
import org.apache.ibatis.session.RowBounds;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.sql.Statement;
import java.util.Properties;

/**
 * 文件管理模块 MyBatis 性能监控拦截器
 * <p>
 * 功能：
 * - 拦截SQL执行，记录性能数据
 * - 检测慢查询
 * - 统计SQL执行频率
 * <p>
 * 配置开关：flowengine.filemanager.performance-analysis.enabled（默认true）
 *
 * @author 陈伟华
 * @note 20260910-新增：MyBatis性能监控拦截器
 */
@Slf4j
@Component
@Intercepts({
    @Signature(type = Executor.class, method = "update", args = {MappedStatement.class, Object.class}),
    @Signature(type = Executor.class, method = "query", args = {MappedStatement.class, Object.class, RowBounds.class, ResultHandler.class}),
    @Signature(type = Executor.class, method = "query", args = {MappedStatement.class, Object.class, RowBounds.class, ResultHandler.class, CacheKey.class, BoundSql.class})
})
@ConditionalOnProperty(prefix = "flowengine.filemanager.performance-analysis", name = "enabled", havingValue = "true", matchIfMissing = false)
public class FilemanagerMybatisPerformanceInterceptor implements Interceptor {

    @Autowired(required = false)
    private FilemanagerPerformanceAnalysisConfig.FilemanagerPerformanceMonitor performanceMonitor;

    @Override
    public Object intercept(Invocation invocation) throws Throwable {
        if (performanceMonitor == null) {
            return invocation.proceed();
        }

        long startTime = System.currentTimeMillis();
        Object result = null;
        int rowCount = 0;
        String sql = "";

        try {
            // 获取SQL语句
            MappedStatement mappedStatement = (MappedStatement) invocation.getArgs()[0];
            Object parameter = invocation.getArgs()[1];
            
            BoundSql boundSql = mappedStatement.getBoundSql(parameter);
            sql = boundSql.getSql();

            // 执行SQL
            result = invocation.proceed();

            // 获取影响行数
            if (result instanceof Integer) {
                rowCount = (Integer) result;
            } else if (result instanceof java.util.List) {
                rowCount = ((java.util.List<?>) result).size();
            }

            return result;

        } finally {
            long executionTime = System.currentTimeMillis() - startTime;
            
            // 记录性能数据
            try {
                performanceMonitor.recordSqlExecution(sql, executionTime, rowCount);
            } catch (Exception e) {
                log.error("[Filemanager] 记录SQL性能数据失败", e);
            }
        }
    }

    @Override
    public Object plugin(Object target) {
        return Plugin.wrap(target, this);
    }

    @Override
    public void setProperties(Properties properties) {
        // 可以从配置文件读取属性
    }
}