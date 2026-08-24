package org.flowengine.system.domain.vo;

import lombok.Data;
import java.io.Serializable;

@Data
public class SysUserExportVo implements Serializable {
    private String userName;
    private String nickName;
    private String deptName;
    private String phonenumber;
    private String sex;
    private String status;
}
