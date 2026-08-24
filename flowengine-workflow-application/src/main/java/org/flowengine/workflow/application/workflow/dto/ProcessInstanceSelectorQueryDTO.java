package org.flowengine.workflow.application.workflow.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 流程实例选择器查询DTO
 * 用于实例选择器的查询条件
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProcessInstanceSelectorQueryDTO {
    private String procId;
    private String instId;
    private String starter;
    private Integer status;
    private String keyword;
    private Integer pageNum;
    private Integer pageSize;

    /**
     * 默认分页
     */
    public void initDefault() {
        if (pageNum == null || pageNum < 1) pageNum = 1;
        if (pageSize == null || pageSize < 1) pageSize = 20;
        if (pageSize > 100) pageSize = 100; // 最大100条
    }

    /**
     * 创建查询DTO
     */
    public static ProcessInstanceSelectorQueryDTO of(String procId, String keyword, Integer pageNum, Integer pageSize) {
        return new ProcessInstanceSelectorQueryDTO(procId, null, null, null, keyword, pageNum, pageSize);
    }
}