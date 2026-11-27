package org.flowengine.wiki.domain.entity;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 企业百科目录节点（空间内的多级树）。
 * 20261127-chenweihua：parentId=0 表示一级目录；树形结构不落物化路径，
 * 由应用层按 spaceId 一次取全量后内存组树（单空间目录量级为百级，无需递归 SQL）。
 */
@Data
public class WikiCategory implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long spaceId;

    /** 父目录 id，0 = 一级目录 */
    private Long parentId;

    private String name;

    private Integer sort;

    private String tenantId;

    private String delFlag;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
