package org.flowengine.domain.cqrs.query.user;

import lombok.Data;
import org.flowengine.domain.readmodel.user.UserReadModel;

import java.util.ArrayList;
import java.util.List;

/**
 * 用户查询结果
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
@Data
public class UserQueryResult {

    private List<UserReadModel> records = new ArrayList<>();
    private long total;
    private int pageNum;
    private int pageSize;
    private String errorMessage;
    private boolean success = true;

    public static UserQueryResult of(List<UserReadModel> list) {
        UserQueryResult result = new UserQueryResult();
        if (list != null) {
            result.records = new ArrayList<>(list);
            result.total = list.size();
        }
        return result;
    }

    public static UserQueryResult of(UserReadModel record) {
        UserQueryResult result = new UserQueryResult();
        if (record != null) {
            result.records = List.of(record);
            result.total = 1;
        }
        return result;
    }

    public static UserQueryResult ofPage(List<UserReadModel> list, long total, int pageNum, int pageSize) {
        UserQueryResult result = new UserQueryResult();
        if (list != null) {
            result.records = new ArrayList<>(list);
        }
        result.total = total;
        result.pageNum = pageNum;
        result.pageSize = pageSize;
        return result;
    }

    public static UserQueryResult fail(String message) {
        UserQueryResult result = new UserQueryResult();
        result.success = false;
        result.errorMessage = message;
        result.records = new ArrayList<>();
        result.total = 0;
        return result;
    }
}
