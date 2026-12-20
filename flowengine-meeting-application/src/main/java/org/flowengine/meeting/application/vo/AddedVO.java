package org.flowengine.meeting.application.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 批量添加的实增数包装。与前端 {added:int} 契约逐字对齐，避免只返回裸数字导致前端 .added 取不到。
 */
@Data
@AllArgsConstructor
public class AddedVO {

    private int added;
}
