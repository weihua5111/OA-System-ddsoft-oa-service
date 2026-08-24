package org.flowengine.application.oa.milestone.dto;

import lombok.Data;
import java.io.Serializable;

/**
 * 里程碑详情文件DTO
 */
@Data
public class MilestoneDetailFileDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private String fileName;
    private String filePath;
}
