package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.application.support.PmActivityRecorder;
import org.flowengine.pm.application.support.PmNoticeSender;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.pm.application.support.PmRuleEngine;
import org.flowengine.pm.domain.model.entity.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.mockito.Mock;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.Map;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockStatic;

/**
 * PM 应用服务单测公共底座（纯 Mockito，不连库不启 Spring）。
 * <p>
 * 登录上下文统一桩：userId=1 / userIdStr="1" / nickName="管理员" / tenantId="000000"；
 * 权限检查器默认放行（require/requireWritable/requireView 为 void mock 天然放行，
 * hasPerm=true / roleOf="owner" / isSuperAdmin=false）；
 * PmConfigs 是静态工具，测试直接喂真实合法 JSON。
 */
@Tag("dev")
abstract class PmApplicationTestSupport {

    /**
     * 20261127-chenweihua：MP lambda 列名靠 TableInfo 缓存，纯单测没有启动扫描过程，
     * 服务内 LambdaQueryWrapper 会抛 MybatisPlusException——逐实体灌一次缓存。
     */
    @BeforeAll
    static void initLambdaCache() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        Class<?>[] entities = {
                PmProgram.class, PmProjectType.class, PmProject.class, PmMember.class, PmStakeholder.class,
                PmStage.class, PmMilestone.class, PmTask.class, PmTaskUser.class, PmTaskDep.class,
                PmIteration.class, PmBaseline.class, PmBaselineItem.class, PmWorklog.class, PmRate.class,
                PmRisk.class, PmIssue.class, PmChange.class, PmBudgetItem.class, PmCostRecord.class,
                PmDocDir.class, PmDocument.class, PmDocVersion.class, PmComment.class, PmAttachment.class,
                PmActivity.class, PmNotification.class, PmRule.class, PmDailySnapshot.class, PmCapacity.class,
                PmLeave.class, PmCalendar.class, PmViewConfig.class, PmTag.class, PmRecycle.class
        };
        for (Class<?> e : entities) {
            TableInfoHelper.initTableInfo(assistant, e);
        }
    }

    protected static final Long PROJECT_ID = 100L;

    /** 最小合法配置：workflow + roles 必备（PmConfigs.parse 门禁） */
    protected static final String BASE_CONFIG_JSON =
            "{\"workflow\":{\"task\":{\"statuses\":[{\"key\":\"todo\",\"name\":\"待办\",\"category\":\"todo\",\"sort\":1}],\"transitions\":[]}},"
                    + "\"roles\":[{\"code\":\"owner\",\"name\":\"负责人\",\"perms\":[\"*\"]}]}";

    @Mock
    protected PmPermissionChecker permission;
    @Mock
    protected PmActivityRecorder activityRecorder;
    @Mock
    protected PmNoticeSender noticeSender;
    @Mock
    protected PmRuleEngine ruleEngine;

    protected MockedStatic<LoginHelper> loginHelper;

    @BeforeEach
    void setUpCommon() {
        loginHelper = mockStatic(LoginHelper.class);
        loginHelper.when(LoginHelper::getUserId).thenReturn(1L);
        loginHelper.when(LoginHelper::getUserIdStr).thenReturn("1");
        loginHelper.when(LoginHelper::getNickName).thenReturn("管理员");
        loginHelper.when(LoginHelper::getTenantId).thenReturn("000000");
        lenient().when(permission.hasPerm(anyLong(), anyString())).thenReturn(true);
        lenient().when(permission.roleOf(anyLong())).thenReturn("owner");
        lenient().when(permission.isSuperAdmin()).thenReturn(false);
        // newDiffs 是实例方法，mock 默认返回 null 会让 addIfChanged NPE，必须给真实列表
        lenient().when(activityRecorder.newDiffs()).thenAnswer(inv -> new ArrayList<Map<String, Object>>());
    }

    @AfterEach
    void tearDownCommon() {
        loginHelper.close();
    }

    /** 在最小配置上追加一段顶层配置字段 */
    protected static String configWith(String extraJsonFragment) {
        return BASE_CONFIG_JSON.substring(0, BASE_CONFIG_JSON.length() - 1) + "," + extraJsonFragment + "}";
    }

    /** 库中项目：id=100，负责人=1，带合法配置 */
    protected static PmProject project(String status) {
        PmProject p = new PmProject();
        p.setId(PROJECT_ID);
        p.setName("示例项目");
        p.setStatus(status);
        p.setManagerId(1L);
        p.setManagerName("管理员");
        p.setVisibility("private");
        p.setConfigJson(BASE_CONFIG_JSON);
        p.setVersion(0);
        return p;
    }
}