package org.flowengine.domain.app.port;

import java.util.List;
import java.util.Map;

/**
 * 应用管理（/app-admin）AI 原生执行层领域端口（APP-ADMIN）。
 *
 * <p>传统 REST（{@code AppController} /sys/form/app/* 与 {@code AppAdminClassifyController}
 * /sys/appAdminClassify/*）与 Action Gateway 扩展 {@code AppAdminActionExtension} 共用本端口：
 * 读写全部委派既有确定性应用服务（{@code AppService} / {@code AppAdminClassifyService}），
 * 不复制查询/写入逻辑，不直写 Mapper/Repository。
 *
 * <p>写操作（COMMAND）在同一事务写 {@code ai_outbox_event}；权限与租户由 Policy + 领域服务
 * fail-closed 校验。端口只依赖 JDK 类型，避免 admin-api 与 form-api 互相依赖。
 */
public interface AppAdminActionPort {

    // ==================== 应用目录（fe_app，全局应用目录） ====================

    /** 查询应用列表（QUERY，L0）：对应 POST /sys/form/app/list。 */
    Map<String, Object> listApps(String appName, String appGroup, Integer appShowStatus, String order);

    /** 分页查询应用（QUERY，L0）：对应 GET /sys/form/app/page。 */
    Map<String, Object> pageApps(String appName, String appGroup, Integer appShowStatus,
                                 String appType, String appIndustry, Integer pageNo, Integer pageSize,
                                 String order);

    /** 查询应用详情（QUERY，L0）：对应 GET /sys/form/app/get。 */
    Map<String, Object> getApp(String id);

    /** 按 ID 列表查询应用（QUERY，L0）：对应 POST /sys/form/app/findByIds。 */
    Map<String, Object> findAppsByIds(List<String> ids);

    /** 新建或更新应用（COMMAND，L2）：对应 POST /sys/form/app/save；id 为空新建，否则更新。 */
    Map<String, Object> saveApp(Map<String, Object> data, String requestKey, boolean dryRun);

    /** 删除应用（COMMAND，L4，逻辑删除）：对应 POST /sys/form/app/del。 */
    Map<String, Object> deleteApps(List<String> ids, String requestKey, boolean dryRun);

    /** 更新应用显示状态（上架/下架，COMMAND，L2）：作用于 fe_app.app_show_status。 */
    Map<String, Object> updateAppStatus(String id, Integer appShowStatus, String requestKey, boolean dryRun);

    // ==================== 应用分类（sys_app_admin_classify） ====================

    /** 分类平铺列表（QUERY，L0）：对应 GET /sys/appAdminClassify/list。 */
    Map<String, Object> listClassifies();

    /** 分类树形列表（QUERY，L0）：对应 POST /sys/appAdminClassify/getTree。 */
    Map<String, Object> getClassifyTree();

    /** 分类详情（QUERY，L0）：对应 GET /sys/appAdminClassify/get。 */
    Map<String, Object> getClassify(Long id);

    /** 按 ID 列表查询分类（QUERY，L0）：对应 GET /sys/appAdminClassify/getListByIds。 */
    Map<String, Object> listClassifiesByIds(List<Long> ids);

    /** 新增或更新分类（COMMAND，L2）：对应 POST /sys/appAdminClassify/save。 */
    Map<String, Object> saveClassify(Map<String, Object> data, String requestKey, boolean dryRun);

    /** 删除单个分类（COMMAND，L4，存在子分类时拒绝）：对应 POST /sys/appAdminClassify/del。 */
    Map<String, Object> deleteClassify(Long id, String requestKey, boolean dryRun);

    /** 批量删除分类（COMMAND，L4，存在子分类时拒绝）：对应 POST /sys/appAdminClassify/delBatch。 */
    Map<String, Object> deleteClassifies(List<Long> ids, String requestKey, boolean dryRun);
}
