package org.flowengine.common.system.domain.bo;

import lombok.Data;
import java.io.Serializable;

@Data
public class SysPostBo implements Serializable {
    private Long postId;
    private String postCode;
    private String postName;
    private Integer postSort;
    private String status;
}
