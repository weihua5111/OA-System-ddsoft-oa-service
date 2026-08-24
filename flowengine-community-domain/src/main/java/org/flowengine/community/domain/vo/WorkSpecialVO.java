package org.flowengine.community.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 办事专题视图对象（Domain层使用）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class WorkSpecialVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private String name;
    private String columnId;
    private String columnName;
    private String type;
    private String typeName;
    private String logo;
    private String image;
    private String defaultApp;
    private String applicationId;
    private String classification;
    private String backgroundType;
    private String gradient;
    private String showRight;
    private String menuId;
    private String style;
    private String roleButton;
    private String userList;
    private String deptList;
    private String roleList;
    private String createBy;
    private String createName;
    private String createTime;
    private String updateBy;
    private String updateTime;
    private String router;
}
