package org.flowengine.pm.infrastructure.repository;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;

/**
 * PM 仓储契约测试共用底座：初始化 MyBatis-Plus TableInfo（口径照 CrmiRepoTestSupport）。
 *
 * <p>LambdaQueryWrapper 的列名解析依赖 TableInfo 缓存，
 * 纯 Mockito 单测不起 Spring 上下文，必须在 @BeforeAll 里手工初始化，
 * 否则 getSqlSegment() 拿不到列名。
 */
public final class PmRepoTestSupport {

    private PmRepoTestSupport() {
    }

    /** 为一批 PO 初始化 TableInfo（列名按驼峰转下划线 + @TableField 显式映射） */
    public static void initTableInfo(Class<?>... poClasses) {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.setGlobalConfig(configuration, GlobalConfigUtils.defaults());
        for (Class<?> poClass : poClasses) {
            // MapperBuilderAssistant 的 namespace 一经使用不可更换，每个 PO 单独建一个
            MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
            assistant.setCurrentNamespace(poClass.getName());
            TableInfoHelper.initTableInfo(assistant, poClass);
        }
    }
}