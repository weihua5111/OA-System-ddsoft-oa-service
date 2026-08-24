package org.flowengine.application.oa.contract.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 合同抄送人DTO
 *
 * @author 陈伟华
 */
public class ContractCCPersonDTO implements Serializable {

    private static final long serialVersionUID = 1L;
    private String id;
    private String userId;
    private String userName;
    private String userImage;

    public ContractCCPersonDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    public String getUserImage() { return userImage; }
    public void setUserImage(String userImage) { this.userImage = userImage; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ContractCCPersonDTO that = (ContractCCPersonDTO) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() { return Objects.hash(id); }

    @Override
    public String toString() { return "ContractCCPersonDTO{id='" + id + "', userName='" + userName + "'}"; }
}
