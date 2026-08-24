package org.flowengine.system.domain.bo;

import lombok.Data;
import java.io.Serializable;

/**
 * 部门查询对象（flowengine-domain BO）
 *
 * @author 陈伟华
 */
@Data
public class SysDeptBo implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long deptId;

    private Long parentId;

    private String deptName;

    private String status;

    private String deptCategory;
}
