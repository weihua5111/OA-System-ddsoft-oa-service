package org.flowengine.web.service;

import java.util.Map;

/**
 * 帮文库 AI 原生执行层领域端口：配置读取/保存与文档检索的单一业务语义入口。
 *
 * <p>本端口只做「参数归一化 + 委派既有确定性应用服务（SystemConfigApplicationService /
 * FeFileQueryService）」；不直写业务表、不复制权限规则、不吞异常。
 * 写操作在网关之外直调时同样 fail-closed（缺权限/缺幂等键即显式拒绝）。
 */
public interface HelpDocsActionPort {

    /** 帮文库首页配置（QUERY）：对应经典 GET /config/findHelpDocs。 */
    Map<String, Object> getConfig();

    /** 帮文库文档检索（QUERY）：支持按文件夹递归、关键词/类型全局搜索与根目录列表。 */
    Map<String, Object> listDocs(Long folderId, String keyword, String fileType,
                                 Integer pageNo, Integer pageSize, Integer limit);

    /** 保存帮文库首页配置（COMMAND，L2）：整份覆盖写 sys_personal_config 的 help_docs_config。 */
    Map<String, Object> saveConfig(Map<String, Object> config, String requestKey);
}
