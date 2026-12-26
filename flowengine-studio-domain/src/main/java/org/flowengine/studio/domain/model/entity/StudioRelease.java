package org.flowengine.studio.domain.model.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * Studio 发布/导出记录（审计与回退载体）。
 * <p>
 * 发布与导出都把项目页面快照固化到本表；回退以发布快照为准，
 * 每次回退也新增一条发布记录，保证操作历史可追溯。
 */
@Data
@Accessors(chain = true)
public class StudioRelease {

    /** 主键ID */
    private Long id;
    /** 所属项目ID */
    private Long projectId;
    /** 类型：PUBLISH / EXPORT */
    private String kind;
    /** 发布/导出标签 */
    private String releaseLabel;
    /** 页面快照 JSON（pages 数组） */
    private String snapshotJson;
    /** 页面数量 */
    private Integer pageCount;
    /** 状态：ACTIVE / SUPERSEDED / EXPORTED */
    private String status;
    /** 发布内容摘要（SHA-256 前 16 位），用于审计比对 */
    private String contentDigest;
    /** 乐观锁版本号 */
    private Integer version;
    /** 创建人ID */
    private String createdBy;
    /** 创建时间 */
    private LocalDateTime createTime;
    /** 更新时间 */
    private LocalDateTime updateTime;
}