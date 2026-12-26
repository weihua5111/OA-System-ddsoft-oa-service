package org.flowengine.web.service;

import java.util.Map;

/**
 * 文件管理 / 个人日历只读 Action 领域端口（20261226-chenweihua）：
 * 由 {@link FileCalendarReadActionExtension} 经 Action Gateway 调用，
 * 底层只委派既有领域查询服务（FeFileQueryService / FeFileAuthShareService / OaCalendarAppService），
 * 不复制可见范围与权限口径，不直写表。
 */
public interface FileCalendarReadActionPort {

    /** 查询当前用户可见的文件（本人创建 / 公开 / 显式授权），返回 {count, items}。 */
    Map<String, Object> listFiles(String keyword, Integer limit);

    /** 查看单个可见文件的元数据，沿用经典详情接口的读权限校验并剔除物理路径，返回详情 Map。 */
    Map<String, Object> getFileDetail(Long id);

    /** 按时间窗口查询当前用户日程（含协同人日程与重复展开），返回 {count, items}。 */
    Map<String, Object> listCalendarEvents(String startDate, String endDate, Integer limit);
}
