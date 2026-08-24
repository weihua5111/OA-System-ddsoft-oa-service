package org.flowengine.application.oa.contract.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 合同成员DTO
 *
 * @author 陈伟华
 */
public class ContractMemberDTO implements Serializable {

    private static final long serialVersionUID = 1L;
    private String id;
    private String userId;
    private String userName;
    private String userImage;
    private Integer type;

    public ContractMemberDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    public String getUserImage() { return userImage; }
    public void setUserImage(String userImage) { this.userImage = userImage; }

    public Integer getType() { return type; }
    public void setType(Integer type) { this.type = type; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ContractMemberDTO that = (ContractMemberDTO) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() { return Objects.hash(id); }

    @Override
    public String toString() { return "ContractMemberDTO{id='" + id + "', userName='" + userName + "'}"; }
}
