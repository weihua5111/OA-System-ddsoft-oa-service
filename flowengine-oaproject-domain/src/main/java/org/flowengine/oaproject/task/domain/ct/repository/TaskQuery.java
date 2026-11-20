package org.flowengine.oaproject.task.domain.ct.repository;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20261116-chenweihua：任务查询对象（ct 重构 T0-05，多视图同源的唯一查询契约）
 * 列表/看板/甘特/日历共用；分页强制上限由仓储实施。
 */
@Data
public class TaskQuery {

    /** 分页上限（规范 §3.1：禁全量查询） */
    public static final int MAX_PAGE_SIZE = 200;

    private String keyword;
    private List<String> statusCodes;
    private List<Integer> priorities;
    private Long ownerId;
    private Long creatorId;
    private Long setId;
    private Long projectId;
    private Long parentId;
    /** 根层过滤：parent_id IS NULL（分层加载用） */
    private Boolean rootOnly;
    private String typeCode;
    private List<Long> tagIds;
    private Boolean overdueOnly;
    private Boolean blockedOnly;
    private LocalDateTime dueFrom;
    private LocalDateTime dueTo;
    private LocalDateTime createdFrom;
    private LocalDateTime createdTo;
    /** 我的任务：负责人或成员身份 */
    private Long involvedUserId;
    private int pageNum = 1;
    private int pageSize = 20;
    /** 排序字段（白名单校验在仓储） */
    private String orderBy = "create_time";
    private boolean orderAsc = false;

    public int normalizedPageSize() {
        return Math.min(Math.max(pageSize, 1), MAX_PAGE_SIZE);
    }

    public int normalizedPageNum() {
        return Math.max(pageNum, 1);
    }
}