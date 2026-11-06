package org.flowengine.okr.infrastructure.support;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * 让 MyBatis-Plus 的 Lambda 条件包装器在<b>不启动 Spring、不连库</b>的前提下能渲染出 SQL 文本。
 *
 * <p>20261106-chenweihua：网关用 {@code LambdaQueryWrapper} 构造查询条件，列名是运行期由
 * lambda 反查 {@code TableInfo} 缓存得到的；单测里没有 Mapper 注册过程，缓存是空的，
 * 直接调 {@code getSqlSegment()} 会抛「can not find TableInfo」。
 * 而「这条查询到底带了哪些条件」正是网关测试要断言的东西——比如外域表必须带
 * {@code del_flag} 过滤、分页必须有上限。不初始化就断言不了，只能退化成
 * 「mock 被调用了一次」这种什么都没守住的断言。
 *
 * <p>这里只做最小注册：一个空的 MyBatis 配置 + 全局默认配置 + 目标实体类的 TableInfo。
 */
public final class OkrWrapperSqlTester {

    private static final MybatisConfiguration CONFIGURATION = initConfiguration();

    private OkrWrapperSqlTester() {
    }

    private static MybatisConfiguration initConfiguration() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        GlobalConfig globalConfig = GlobalConfigUtils.defaults();
        GlobalConfigUtils.setGlobalConfig(configuration, globalConfig);
        return configuration;
    }

    /**
     * 注册实体的表信息（幂等，重复调用返回已有缓存）。
     *
     * @param entityType 带 {@code @TableName} 的 PO 类
     */
    public static void register(Class<?> entityType) {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(CONFIGURATION, "");
        assistant.setCurrentNamespace(entityType.getName());
        TableInfoHelper.initTableInfo(assistant, entityType);
    }
}
