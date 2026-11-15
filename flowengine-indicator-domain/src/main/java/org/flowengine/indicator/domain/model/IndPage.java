package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 20261115-chenweihua
 * 分页外壳（契约 Paged<T> = {list, total}）。前端请求层对 {code,msg,data:{total,list}}
 * 会自动解包取内层 data，故 total 必须与 list 同级。
 */
@Data
@Schema(description = "分页结果")
public class IndPage<T> {

    private long total;

    private List<T> list;

    public static <T> IndPage<T> of(List<T> list, long total) {
        IndPage<T> page = new IndPage<>();
        page.setList(list);
        page.setTotal(total);
        return page;
    }
}