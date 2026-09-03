package org.flowengine.web.service.dto;

import lombok.Data;

/**
 * 系统信息 DTO
 *
 * @author 陈伟华 Team
 */
@Data
public class SystemInfoDTO {
    /** 系统名称 */
    private String systemName;
    /** 系统版本 */
    private String version;
    /** Java版本 */
    private String javaVersion;
    /** 操作系统名称 */
    private String osName;
    /** 操作系统架构 */
    private String osArch;
    /** 操作系统版本 */
    private String osVersion;
    /** 服务器信息 */
    private String serverInfo;
    /** 运行时间 */
    private String uptime;
    /** 已使用内存 */
    private Long memoryUsed;
    /** 总内存 */
    private Long memoryTotal;
    /** 磁盘总空间 */
    private Long diskTotal;
    /** 已使用磁盘空间 */
    private Long diskUsed;
}
