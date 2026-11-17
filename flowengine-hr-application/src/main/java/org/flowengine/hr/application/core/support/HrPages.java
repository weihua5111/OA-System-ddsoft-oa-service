package org.flowengine.hr.application.core.support;

/**
 * 人事域分页参数收敛工具（照 partner 各服务 MAX_PAGE_SIZE 口径抽公共）。
 * 20261117-chenweihua：pageSize 上限 500 与前端 hrList 的 500 截断告警同口径；
 * 非法页码/页长回退默认值，杜绝负数/超大页长打穿数据库。
 */
public final class HrPages {

    /** 单页上限（前端 reloadHrData 触顶 500 告警同口径） */
    public static final int MAX_PAGE_SIZE = 500;
    /** 默认页长 */
    public static final int DEFAULT_PAGE_SIZE = 10;

    private HrPages() {
    }

    /** 页码收敛：小于等于 0 回退第 1 页 */
    public static int num(int pageNum) {
        return pageNum <= 0 ? 1 : pageNum;
    }

    /** 页长收敛：小于等于 0 回退默认 10，上限 500 */
    public static int size(int pageSize) {
        return pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
    }
}