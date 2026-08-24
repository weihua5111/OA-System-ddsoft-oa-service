package org.flowengine.domain.cqrs.query.role;

import lombok.Data;
import org.flowengine.domain.readmodel.role.RoleReadModel;

import java.util.ArrayList;
import java.util.List;

/**
 * 角色查询结果
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Data
public class RoleQueryResult {

    private List<RoleReadModel> records = new ArrayList<>();
    private long total;
    private int pageNum;
    private int pageSize;
    private String errorMessage;
    private boolean success = true;

    public static RoleQueryResult of(List<RoleReadModel> list) {
        RoleQueryResult result = new RoleQueryResult();
        if (list != null) {
            result.records = new ArrayList<>(list);
            result.total = list.size();
        }
        return result;
    }

    public static RoleQueryResult of(RoleReadModel record) {
        RoleQueryResult result = new RoleQueryResult();
        if (record != null) {
            result.records = List.of(record);
            result.total = 1;
        }
        return result;
    }

    public static RoleQueryResult ofPage(List<RoleReadModel> list, long total, int pageNum, int pageSize) {
        RoleQueryResult result = new RoleQueryResult();
        if (list != null) {
            result.records = new ArrayList<>(list);
        }
        result.total = total;
        result.pageNum = pageNum;
        result.pageSize = pageSize;
        return result;
    }

    public static RoleQueryResult fail(String message) {
        RoleQueryResult result = new RoleQueryResult();
        result.success = false;
        result.errorMessage = message;
        result.records = new ArrayList<>();
        result.total = 0;
        return result;
    }
}
