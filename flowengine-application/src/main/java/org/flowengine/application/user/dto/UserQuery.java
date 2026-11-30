package org.flowengine.application.user.dto;

import lombok.Data;

/**
 * 新增：用户查询请求 DTO
 *
 */
@Data
public class UserQuery {

    private Long userId;
    private String userName;
    private String nickName;
    private String status;
    private String phonenumber;
    private Long deptId;
    private Integer pageNum = 1;
    private Integer pageSize = 10;
}
