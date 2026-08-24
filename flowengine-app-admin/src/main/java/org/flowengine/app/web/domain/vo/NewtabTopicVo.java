package org.flowengine.app.web.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.io.Serializable;
import java.util.Date;
import java.util.List;

/**
 * 新标签页专题视图对象
 */
@Data
@Schema(description = "新标签页专题视图对象")
public class NewtabTopicVo implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String name;
    private String cover;
    private String description;
    private Integer sort;
    private List<Long> effectiveUser;
    private List<Long> effectiveDept;
    private List<Long> effectiveRole;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date updateTime;

    private Long createUser;
    private String createUserName;
    private String remark;
}
