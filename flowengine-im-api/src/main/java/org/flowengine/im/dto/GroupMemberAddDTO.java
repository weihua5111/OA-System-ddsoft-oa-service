package org.flowengine.im.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * Group Member Add DTO
 *
 * @author 陈伟华
 */
@Data
public class GroupMemberAddDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** User IDs */
    @NotEmpty(message = "User IDs cannot be empty")
    private List<Long> userIds;
}
