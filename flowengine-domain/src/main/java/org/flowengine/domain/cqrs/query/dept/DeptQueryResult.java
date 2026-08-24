package org.flowengine.domain.cqrs.query.dept;

import lombok.Data;
import org.flowengine.domain.readmodel.dept.DeptReadModel;

import java.util.ArrayList;
import java.util.List;

/**
 * 部门查询结果
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Data
public class DeptQueryResult {

    private List<DeptReadModel> records = new ArrayList<>();
    private long total;
    private int pageNum;
    private int pageSize;
    private String errorMessage;
    private boolean success = true;

    public static DeptQueryResult of(List<DeptReadModel> list) {
        DeptQueryResult result = new DeptQueryResult();
        if (list != null) {
            result.records = new ArrayList<>(list);
            result.total = list.size();
        }
        return result;
    }

    public static DeptQueryResult of(DeptReadModel record) {
        DeptQueryResult result = new DeptQueryResult();
        if (record != null) {
            result.records = List.of(record);
            result.total = 1;
        }
        return result;
    }

    public static DeptQueryResult ofPage(List<DeptReadModel> list, long total, int pageNum, int pageSize) {
        DeptQueryResult result = new DeptQueryResult();
        if (list != null) {
            result.records = new ArrayList<>(list);
        }
        result.total = total;
        result.pageNum = pageNum;
        result.pageSize = pageSize;
        return result;
    }

    public static DeptQueryResult fail(String message) {
        DeptQueryResult result = new DeptQueryResult();
        result.success = false;
        result.errorMessage = message;
        result.records = new ArrayList<>();
        result.total = 0;
        return result;
    }
}
