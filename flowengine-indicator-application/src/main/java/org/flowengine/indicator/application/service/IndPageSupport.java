package org.flowengine.indicator.application.service;

import org.flowengine.indicator.domain.model.IndPage;
import org.flowengine.indicator.domain.model.IndQuery;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.PropertyAccessorFactory;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * 20261115-chenweihua
 * 治理/运营台账读端点的通用排序＋分页（移植演示层 sorted/paged）。
 * B3 各表数据量小（几十～几百行），仓储按过滤条件取回全量后在内存排序切片，
 * 与演示层「先过滤→排序→分页」口径完全一致，不做 SQL 分页。
 */
final class IndPageSupport {

    private IndPageSupport() {
    }

    /**
     * 按字段排序（移植演示层 sorted）：双数字用减法，其余转字符串按 zh-CN 比较；
     * 稳定排序，字段缺失保持原序；未传 sort 时原样返回。未知字段按空串处理。
     */
    static <T> List<T> sortByField(List<T> list, String key, boolean desc) {
        if (key == null || key.isBlank()) {
            return list;
        }
        Collator collator = Collator.getInstance(Locale.CHINA);
        int dir = desc ? -1 : 1;
        List<T> sorted = new ArrayList<>(list);
        Comparator<T> comparator = (a, b) -> {
            Object av = readProperty(a, key);
            Object bv = readProperty(b, key);
            if (av instanceof Number an && bv instanceof Number bn) {
                return Double.compare(an.doubleValue(), bn.doubleValue()) * dir;
            }
            String as = av != null ? String.valueOf(av) : "";
            String bs = bv != null ? String.valueOf(bv) : "";
            return collator.compare(as, bs) * dir;
        };
        sorted.sort(comparator);
        return sorted;
    }

    /** 分页切片（移植演示层 paged）：不传 page/pageSize 返回全量；total 恒为过滤后总数 */
    static <T> IndPage<T> page(List<T> list, IndQuery query) {
        if (query.getPage() == null || query.getPageSize() == null
            || query.getPage() <= 0 || query.getPageSize() <= 0) {
            return IndPage.of(list, list.size());
        }
        int start = (query.getPage() - 1) * query.getPageSize();
        int end = Math.min(start + query.getPageSize(), list.size());
        List<T> slice = start < list.size() ? list.subList(start, end) : List.of();
        return IndPage.of(slice, list.size());
    }

    private static Object readProperty(Object bean, String key) {
        try {
            BeanWrapper wrapper = PropertyAccessorFactory.forBeanPropertyAccess(bean);
            return wrapper.isReadableProperty(key) ? wrapper.getPropertyValue(key) : null;
        } catch (RuntimeException e) {
            return null;
        }
    }
}